"""The part of the recognition that looks at a picture: the image tower of Perception Encoder (Meta, Apache-2.0).

It is written here once more with plain steps, because a converter for phones cannot follow the original: the
turning of the queries and keys (RoPE) becomes a multiplication with fixed numbers, and queries, keys and values
get matrices of their own. The result is the same, which build() proves before anybody uses it.
"""
import time

import timm
import torch
from torch import nn
from torch.nn import functional as F

MODEL = 'vit_pe_core_base_patch16_224.fb'
SIZE = 224
GRID = 14
WIDTH = 768
EMBEDDING = 1024
TAPS = (9, 10, 11)     # after which of the 12 blocks the squares may be read


def _linear(weight, bias):
    layer = nn.Linear(weight.shape[1], weight.shape[0], bias=bias is not None)
    with torch.no_grad():
        layer.weight.copy_(weight)
        if bias is not None:
            layer.bias.copy_(bias)
    return layer


def _queries_keys_values(attention):
    if getattr(attention, 'qkv', None) is not None:
        weights = attention.qkv.weight.chunk(3)
        biases = attention.qkv.bias.chunk(3) if attention.qkv.bias is not None else (None,) * 3
        return list(zip(weights, biases))
    return [(layer.weight, layer.bias) for layer in (attention.q_proj, attention.k_proj, attention.v_proj)]


class Attention(nn.Module):
    def __init__(self, source, cos, sin):
        super().__init__()
        self.heads = source.num_heads
        self.prefix = source.num_prefix_tokens
        (query, query_bias), (key, key_bias), value = _queries_keys_values(source)
        size = query.shape[0] // self.heads
        # The original turns neighbours (0 with 1, 2 with 3 ...). With the even ones first the same turn
        # exchanges two halves, which needs no picking of single numbers.
        order = torch.cat([torch.cat([torch.arange(0, size, 2), torch.arange(1, size, 2)]) + head * size
                           for head in range(self.heads)])
        self.query = _linear(query[order], None if query_bias is None else query_bias[order])
        self.key = _linear(key[order], None if key_bias is None else key_bias[order])
        self.value = _linear(*value)
        self.out = source.proj
        self.register_buffer('cos', cos)
        self.register_buffer('sin', sin)

    def turn(self, x):
        front, back = x[:, :, :self.prefix], x[:, :, self.prefix:]
        first, second = back.chunk(2, -1)
        return torch.cat([front, back * self.cos + torch.cat([-second, first], -1) * self.sin], 2)

    def forward(self, x):
        batch, tokens, width = x.shape
        query, key, value = (layer(x).reshape(batch, tokens, self.heads, -1).transpose(1, 2)
                             for layer in (self.query, self.key, self.value))
        x = F.scaled_dot_product_attention(self.turn(query), self.turn(key), value)
        return self.out(x.transpose(1, 2).reshape(batch, tokens, width))


class Block(nn.Module):
    def __init__(self, source, cos, sin):
        super().__init__()
        assert getattr(source, 'gamma_1', None) is None, 'this tower should not scale its steps'
        self.norm1, self.norm2 = source.norm1, source.norm2
        self.attention = Attention(source.attn, cos, sin)
        self.enter, self.act, self.leave = source.mlp.fc1, source.mlp.act, source.mlp.fc2

    def forward(self, x):
        x = x + self.attention(self.norm1(x))
        return x + self.leave(self.act(self.enter(self.norm2(x))))


class Pool(nn.Module):
    """Sums up all squares: how much each of them counts depends on what it shows."""

    def __init__(self, source):
        super().__init__()
        self.heads = source.num_heads
        size = source.head_dim
        inner = self.heads * size
        kv, bias = source.kv.weight, source.kv.bias
        self.key = _linear(kv[:inner], None if bias is None else bias[:inner])
        self.value = _linear(kv[inner:], None if bias is None else bias[inner:])
        with torch.no_grad():
            query = source.q(source.latent).reshape(1, 1, self.heads, size).transpose(1, 2)
            self.register_buffer('query', source.q_norm(query) * size ** -0.5)
        self.k_norm = source.k_norm
        self.proj, self.norm, self.mlp = source.proj, source.norm, source.mlp

    def forward(self, x):
        batch, tokens, _ = x.shape
        key, value = (layer(x).reshape(batch, tokens, self.heads, -1).transpose(1, 2) for layer in (self.key, self.value))
        weight = (self.k_norm(key) * self.query).sum(-1, keepdim=True).softmax(2)
        x = self.proj((weight * value).sum(2).reshape(batch, 1, -1))
        return (x + self.mlp(self.norm(x)))[:, 0]


class Tower(nn.Module):
    def __init__(self, source, taps=TAPS):
        super().__init__()
        self.taps = tuple(taps)
        self.patch = source.patch_embed.proj
        self.register_buffer('front', source.cls_token.detach().clone())
        self.register_buffer('position', source.pos_embed.detach().clone())
        self.norm_pre, self.norm, self.head = source.norm_pre, source.norm, source.head
        sin, cos = source.rope.get_embed().detach().chunk(2, -1)
        sin, cos = (torch.cat([part[..., ::2]] * 2, -1).reshape(1, 1, GRID * GRID, -1) for part in (sin, cos))
        self.blocks = nn.ModuleList(Block(block, cos, sin) for block in source.blocks)
        self.pool = Pool(source.attn_pool)

    def forward(self, picture):
        """picture: [n, 224, 224, 3] with 0 to 255. Returns what it shows as a direction, and the squares."""
        x = self.patch(picture.permute(0, 3, 1, 2) / 127.5 - 1).flatten(2).transpose(1, 2)
        x = torch.cat([self.front.expand(x.shape[0], -1, -1), x], 1) + self.position
        x = self.norm_pre(x)
        seen = []
        for number, block in enumerate(self.blocks, 1):
            x = block(x)
            if number in self.taps:
                seen.append(x[:, self.front.shape[1]:])
        embedding = self.head(self.pool(self.norm(x)))
        return embedding / embedding.norm(dim=-1, keepdim=True), seen


def original():
    for attempt in range(4):
        try:
            return timm.create_model(MODEL, pretrained=True).eval()
        except Exception as problem:  # the hub answers with many kinds of trouble when it is busy
            print(f'the tower could not be fetched: {problem}', flush=True)
            time.sleep(30 * (attempt + 1))
    return timm.create_model(MODEL, pretrained=True).eval()


def build(taps=TAPS):
    source = original()
    tower = Tower(source, taps).eval()
    torch.manual_seed(1)
    picture = torch.rand(2, SIZE, SIZE, 3) * 255
    with torch.inference_mode():
        wanted = F.normalize(source(picture.permute(0, 3, 1, 2) / 127.5 - 1), dim=-1)
        got = tower(picture)[0]
    error = (wanted - got).abs().max().item()
    print(f'tower: {sum(p.numel() for p in tower.parameters()) / 1e6:.1f} million numbers, off by {error:.1e}')
    assert error < 1e-4, 'the rewritten tower does not see the same as the original'
    return tower.requires_grad_(False)
