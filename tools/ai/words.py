"""Turns the captions of things.txt into directions, with the text tower that belongs to the image tower.

A picture and its caption point into the same direction, so the recognition knows a thing by its caption before it
has learned from a single picture of it.

    python words.py <words.npz> [<captions.npz>]

The second file keeps the direction of every caption, so the next run only has to work out new ones.
"""
import hashlib
import os
import sys

import numpy as np
import open_clip
import torch

import tower
import vocabulary

MODEL = 'hf-hub:timm/PE-Core-B-16'
# The same caption in the words of different photographers.
FRAMES = ('{}.', 'a photo of {}.', 'a snapshot of {} taken with a phone.', 'a bad photo of {}.', 'a cropped photo of {}.',
          'a photo of {} in daily life.')
MADE = hashlib.sha256(repr((MODEL, FRAMES)).encode()).hexdigest()[:16]


def known_captions(path):
    if path is None or not os.path.exists(path):
        return {}
    kept = np.load(path)
    if str(kept['made']) != MADE:
        return {}
    return dict(zip(kept['captions'].tolist(), kept['directions']))


def main():
    path = sys.argv[2] if len(sys.argv) > 2 else None
    groups, things = vocabulary.load()
    model = open_clip.create_model(MODEL).eval()
    tokens = open_clip.get_tokenizer(MODEL)
    captions = sorted({caption for thing in things for caption in thing.captions})
    known = known_captions(path)
    new = [caption for caption in captions if caption not in known]
    with torch.inference_mode():
        for start in range(0, len(new), 24):
            part = new[start:start + 24]
            texts = [frame.format(caption) for caption in part for frame in FRAMES]
            directions = model.encode_text(tokens(texts), normalize=True).reshape(len(part), len(FRAMES), -1).mean(1).numpy()
            known.update(zip(part, directions))
        if path is not None:
            np.savez(path, made=MADE, captions=np.array(captions), directions=np.stack([known[caption] for caption in captions]))
        total = np.stack([np.sum([known[caption] for caption in thing.captions], 0) for thing in things]).astype(np.float64)
        # Both towers must belong together: the same picture gives the same direction.
        torch.manual_seed(1)
        picture = torch.rand(1, tower.SIZE, tower.SIZE, 3) * 255
        one = tower.build()(picture)[0]
        two = model.encode_image(picture.permute(0, 3, 1, 2) / 127.5 - 1, normalize=True)
    fit = float((one * two).sum())
    print(f'{len(captions)} captions, {len(new)} of them new; the towers agree to {fit:.5f}')
    assert fit > 0.999, 'the text tower belongs to another image tower'
    total /= np.linalg.norm(total, axis=1, keepdims=True)
    of_group = np.array([[thing.group for thing in things].count(group.id) for group in groups])
    assert of_group.min() > 0
    middle = np.stack([np.mean([total[k] for k, thing in enumerate(things) if thing.group == group.id], 0) for group in groups])
    middle /= np.linalg.norm(middle, axis=1, keepdims=True)
    np.savez(sys.argv[1], things=total.astype(np.float32), groups=middle.astype(np.float32))


if __name__ == '__main__':
    main()
