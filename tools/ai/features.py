"""Lets the image tower look at one share of the pictures and writes down what it sees.

    python features.py todo <pictures.npz> <store.npz> <todo.npz>            which pictures nobody has looked at yet
    python features.py pictures <todo.npz> <share> <shares> <features.npz>   whole pictures of Open Images
    python features.py squares <areas.npz> <share> <shares> <squares.npz>    pictures of COCO with their squares
"""
import concurrent.futures
import io
import json
import os
import sys
import time

import numpy as np
from PIL import Image

import files

OPEN_IMAGES = 'https://open-images-dataset.s3.amazonaws.com/'
COCO = 'http://images.cocodataset.org/'
BATCH = 32
SQUARES = 16        # squares of a COCO picture that the areas are learned from
PER_MACHINE = 5500  # pictures that one machine looks at in about a quarter of an hour
MACHINES = 18


def load(url, size=224):
    """The whole picture, squeezed into a square, as the app does it too. None when it cannot be had."""
    data = files.read(url)
    if data is None:
        return None
    try:
        picture = Image.open(io.BytesIO(data))
        picture.draft('RGB', (2 * size, 2 * size))
        return np.asarray(picture.convert('RGB').resize((size, size), Image.BILINEAR), np.uint8)
    except (OSError, ValueError, Image.DecompressionBombError):
        return None


def looked(model, urls):
    """The answers of the tower for all pictures, one batch after the other, while the next ones are fetched."""
    import torch
    with concurrent.futures.ThreadPoolExecutor(48) as pool:
        numbers = iter(range(len(urls)))
        waiting = []
        start, done = time.time(), 0
        while True:
            while len(waiting) < 12 * BATCH and (number := next(numbers, None)) is not None:
                waiting.append((number, pool.submit(load, urls[number])))
            if not waiting:
                break
            batch = [(number, job.result()) for number, job in waiting[:BATCH]]
            del waiting[:BATCH]
            batch = [(number, picture) for number, picture in batch if picture is not None]
            if batch:
                pictures = torch.from_numpy(np.stack([picture for _, picture in batch])).float()
                with torch.inference_mode():
                    embedding, squares = model(pictures)
                yield [number for number, _ in batch], embedding.numpy(), [square.numpy() for square in squares]
            if done // 1000 != (done + len(batch)) // 1000:
                print(f'{done + len(batch)} of {len(urls)}, {(done + len(batch)) / (time.time() - start):.1f} a second', flush=True)
            done += len(batch)
        print(f'{done} of {len(urls)} pictures, {done / max(time.time() - start, 1):.1f} a second', flush=True)


def todo(pictures, store, target):
    names = np.load(pictures)['names']
    have = set(np.load(store)['names'].tolist()) if os.path.exists(store) else set()
    names = np.array([name for name in names if name not in have], dtype=names.dtype)
    np.savez_compressed(target, names=names)
    machines = max(1, min(MACHINES, -(-len(names) // PER_MACHINE)))
    print(f'{len(names)} pictures to look at, {len(have)} known, {machines} machines')
    if 'GITHUB_OUTPUT' in os.environ:
        with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as file:
            file.write(f'shares={json.dumps(list(range(machines)))}\nnumber={machines}\n')


def whole_pictures(source, share, shares, target):
    import tower
    names = np.load(source)['names'][share::shares]
    seen = np.zeros((len(names), tower.EMBEDDING), np.float16)
    if len(names):
        for numbers, embedding, _ in looked(tower.build(()), [f'{OPEN_IMAGES}{name}.jpg' for name in names]):
            seen[numbers] = embedding
    ok = np.abs(seen).sum(1) > 0
    np.savez(target, names=names[ok], seen=seen[ok])


def squares_of(source, share, shares, target):
    import tower
    from areas import NOTHING
    marks = np.load(source)
    names, grids = (marks[key][share::shares] for key in ('names', 'squares'))
    whole = np.zeros((len(names), tower.EMBEDDING), np.float16)
    random = np.random.default_rng(share)
    owner, place, area, parts = [], [], [], []
    for numbers, embedding, squares in looked(tower.build(), [f'{COCO}{name}.jpg' for name in names]):
        whole[numbers] = embedding
        for row, number in enumerate(numbers):
            clear = np.flatnonzero(grids[number].reshape(-1) != NOTHING)
            chosen = random.permutation(clear)[:SQUARES]
            owner.extend([number] * len(chosen))
            place.extend(chosen)
            area.extend(grids[number].reshape(-1)[chosen])
            parts.append(np.stack([square[row][chosen] for square in squares], 1).astype(np.float16))
    np.savez(target, names=names, whole=whole, owner=np.array(owner, np.int32), place=np.array(place, np.uint8),
             area=np.array(area, np.uint8), squares=np.concatenate(parts))
    print(f'{len(owner)} squares')


if __name__ == '__main__':
    task, *rest = sys.argv[1:]
    if task == 'todo':
        todo(*rest)
    else:
        {'pictures': whole_pictures, 'squares': squares_of}[task](rest[0], int(rest[1]), int(rest[2]), rest[3])
