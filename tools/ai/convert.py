"""Makes one file of the tower and what was learned, in the form a phone understands, and compares both.

    python convert.py <folder with heads.npz, listing.json, held.npz> <areas.npz> <folder for the result>
"""
import concurrent.futures
import glob
import hashlib
import json
import os
import sys
import time

import numpy as np
import torch
from PIL import Image
from torch import nn

import tower
import vocabulary
from areas import NOTHING
from features import COCO, OPEN_IMAGES, load
from train import kept, shown, telling

FILE = 'recognition.tflite'


class Recognizer(nn.Module):
    """A picture in, percentages out: for things, for groups, and for each of the 14 x 14 squares."""

    def __init__(self, heads):
        super().__init__()
        self.tower = tower.build((int(heads['tap']),))
        for name in ('things', 'groups'):
            layer = nn.Linear(tower.EMBEDDING, heads[name].shape[0])
            layer.weight.data = torch.from_numpy(heads[name]).float()
            layer.bias.data = torch.from_numpy(heads[name + '_start']).float()
            setattr(self, name, layer)
        self.near = nn.Linear(tower.WIDTH, heads['area_near'].shape[0], bias=False)
        self.near.weight.data = torch.from_numpy(heads['area_near']).float()
        self.wide = nn.Linear(tower.EMBEDDING, heads['area_wide'].shape[0], bias=False)
        self.wide.weight.data = torch.from_numpy(heads['area_wide']).float()
        self.register_buffer('spot', torch.from_numpy(heads['area_spot']).float()[None])
        self.register_buffer('middle', torch.from_numpy(heads['middle']).float()[None])

    def forward(self, picture):
        embedding, (squares,) = self.tower(picture)
        areas = self.near(squares) + self.wide(embedding)[:, None] + self.spot
        # Seen from the average picture, directions tell far better whether two pictures show the same.
        own = embedding - self.middle
        return (self.things(embedding).sigmoid(), self.groups(embedding).sigmoid(), areas.softmax(-1),
                own / own.pow(2).sum(-1, keepdim=True).sqrt())


class OnPhone:
    """The finished file, run by the same runtime as in the app."""

    def __init__(self, path, threads=4):
        from ai_edge_litert.interpreter import Interpreter
        self.interpreter = Interpreter(model_path=path, num_threads=threads)
        self.interpreter.allocate_tensors()
        self.enter = self.interpreter.get_input_details()[0]
        self.leave = sorted(self.interpreter.get_output_details(), key=lambda detail: detail['name'])
        self.seconds = []

    def __call__(self, picture):
        start = time.time()
        self.interpreter.set_tensor(self.enter['index'], picture[None].astype(np.float32))
        self.interpreter.invoke()
        self.seconds.append(time.time() - start)
        found = {tuple(detail['shape'][1:]): self.interpreter.get_tensor(detail['index'])[0] for detail in self.leave}
        return found


def pictures(urls):
    with concurrent.futures.ThreadPoolExecutor(32) as pool:
        return list(pool.map(load, urls))


def main():
    folder, marks, target = sys.argv[1:4]
    os.makedirs(target, exist_ok=True)
    heads = np.load(os.path.join(folder, 'heads.npz'))
    listing = json.load(open(os.path.join(folder, 'listing.json'), encoding='utf-8'))
    model = Recognizer(heads).eval().requires_grad_(False)
    example = (torch.rand(1, tower.SIZE, tower.SIZE, 3) * 255,)

    import litert_torch
    from litert_quantizer import quantizer, recipe
    plain = os.path.join(target, 'plain.tflite')
    litert_torch.convert(model, example).export(plain)
    makers = {'int8': recipe.dynamic_wi8_afp32}
    if hasattr(recipe, 'dynamic_wi4b32_afp32'):
        makers['int4'] = recipe.dynamic_wi4b32_afp32
    paths = {}
    for name, maker in makers.items():
        paths[name] = os.path.join(target, f'{name}.tflite')
        if os.path.exists(paths[name]):
            os.remove(paths[name])
        quantizer.Quantizer(plain, maker()).quantize().export_model(paths[name])

    # The same pictures, seen by the original and by each file.
    held = np.load(os.path.join(folder, 'held.npz'))
    names, truth = held['names'][:600], held['truth'][:600]
    loaded = pictures([f'{OPEN_IMAGES}{name}.jpg' for name in names])
    rows = [i for i, picture in enumerate(loaded) if picture is not None]
    above = vocabulary.ancestors(vocabulary.load()[1])
    wide = len(listing['things'])
    gain = telling(np.array([thing['usual'] for thing in listing['things']]))
    place, kinds = [thing['group'] for thing in listing['things']], len(listing['groups'])
    with torch.inference_mode():
        original = [model(torch.from_numpy(loaded[i])[None].float()) for i in rows]
    true_things = kept(*(np.stack([part[head][0].numpy() for part in original]) for head in (0, 1)), place)
    true_directions = np.stack([part[3][0].numpy() for part in original])

    def quality(chance):
        verdicts = np.array([truth[i, k] for i, row in zip(rows, chance) for k in shown(row, above, gain)])
        return (verdicts > 0).sum() / max((verdicts != 0).sum(), 1), len(verdicts) / max(len(rows), 1)

    notes = ['original: {:.1%} right, {:.2f} words a picture'.format(*quality(true_things))]
    for name, path in {'plain': plain, **paths}.items():
        phone = OnPhone(path)
        found = [phone(loaded[i]) for i in rows]
        things = kept(*(np.stack([part[(size,)] for part in found]) for size in (wide, kinds)), place)
        directions = np.stack([part[(tower.EMBEDDING,)] for part in found])
        same = np.mean([(shown(a, above, gain) or [-1])[0] == (shown(b, above, gain) or [-1])[0] for a, b in zip(things, true_things)])
        right, words = quality(things)
        notes.append(f'{name}: {os.path.getsize(path) / 1e6:.1f} MB, {np.median(phone.seconds) * 1000:.0f} ms, {right:.1%} right, '
                     f'{words:.2f} words a picture, first word the same in {same:.1%}, percentages off by '
                     f'{np.abs(things - true_things)[true_things > 0.2].mean() * 100:.1f} points, directions agree to '
                     f'{(directions * true_directions).sum(1).mean():.4f}')
        print(notes[-1], flush=True)

    # How much of the picture an area takes, against the outlines that people drew.
    marked = np.load(marks)
    check = [i for i, name in enumerate(marked['names']) if name.startswith('val2017')][:200]
    phone = OnPhone(paths['int8'])
    areas = len(listing['areas'])
    errors, agreed = [], []
    for picture, i in zip(pictures([f'{COCO}{marked["names"][i]}.jpg' for i in check]), check):
        squares = marked['squares'][i].reshape(-1)
        clear = squares != NOTHING
        if picture is None or clear.sum() < 100:
            continue
        guess = phone(picture)[(tower.GRID ** 2, areas)]
        share = guess[clear].mean(0)
        real = np.bincount(squares[clear], minlength=areas) / clear.sum()
        errors.append(np.abs(share - real)[real > 0.1].mean() if (real > 0.1).any() else 0)
        agreed.append(real[share.argmax()] >= 0.1)
    notes.append(f'areas: a share of more than 10 % is off by {np.mean(errors) * 100:.1f} points, '
                 f'the largest area is really there in {np.mean(agreed):.1%} of {len(agreed)} pictures')
    print(notes[-1])

    final = os.path.join(target, FILE)
    os.replace(paths['int8'], final)
    content = open(final, 'rb').read()
    listing['model'] = {'file': FILE, 'sha256': hashlib.sha256(content).hexdigest(), 'bytes': len(content), 'size': tower.SIZE,
                        'grid': tower.GRID, 'embedding': tower.EMBEDDING}
    listing['measured']['shares'] = round(float(np.mean(errors)), 3)
    text = json.dumps(listing, ensure_ascii=False, indent=None, separators=(', ', ': '))
    text = text.replace('"things": [{', '"things": [\n{').replace('}, {"word"', '},\n{"word"').replace('}, {"id"', '},\n{"id"')
    open(os.path.join(target, 'recognition.json'), 'w', encoding='utf-8', newline='\n').write(text + '\n')

    # What the app must see too: pictures that are part of it, with the answers of this file.
    phone = OnPhone(final)
    words = [thing['word'] for thing in listing['things']]
    samples = {}
    for path in sorted(glob.glob(os.path.join(vocabulary.HERE, '../../app/src/main/res/drawable-nodpi/sample_*.webp'))):
        picture = np.asarray(Image.open(path).convert('RGB').resize((tower.SIZE, tower.SIZE), Image.BILINEAR), np.uint8)
        found = phone(picture)
        things, squares = found[(wide,)], found[(tower.GRID ** 2, areas)]
        share = squares.mean(0)
        samples[os.path.basename(path)[:-5]] = {
            'things': {words[k]: round(float(things[k]), 3) for k in np.argsort(-things)[:8]},
            'areas': {listing['areas'][a]['word']: round(float(share[a]), 3) for a in np.argsort(-share)[:4]},
            'direction': [round(float(value), 4) for value in found[(tower.EMBEDDING,)][:64]],
        }
        print(os.path.basename(path), samples[os.path.basename(path)[:-5]]['things'], samples[os.path.basename(path)[:-5]]['areas'])
    json.dump(samples, open(os.path.join(target, 'expected.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    report = open(os.path.join(folder, 'report.md'), encoding='utf-8').read().split('\n')
    report[4:4] = [f'- {note}' for note in notes]
    open(os.path.join(target, 'report.md'), 'w', encoding='utf-8').write('\n'.join(report))
    os.remove(plain)


if __name__ == '__main__':
    main()
