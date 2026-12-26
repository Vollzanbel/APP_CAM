"""Marks in pictures of COCO what each square shows: sky, water, a wall, a person ...

People outlined 172 kinds of things and surfaces in these pictures (COCO-Stuff). The recognition looks at a
picture as 14 x 14 squares, so each square gets the name that covers most of it.

    python areas.py <folder for downloads> <areas.npz> [--small]
"""
import argparse
import io
import os
import zipfile

import numpy as np
from PIL import Image

import files
import vocabulary
from pictures import draw

MAPS = 'http://calvin.inf.ed.ac.uk/wp-content/uploads/data/cocostuffdataset/stuffthingmaps_trainval2017.zip'
NAMES = 'https://raw.githubusercontent.com/nightrome/cocostuff/master/labels.txt'
GRID = 14
LEARN, CHECK = 12000, 1200
CLEAR = 0.6         # share of a square that one area must cover
NOTHING = 255


def squares(marks, area_of):
    """The area of each square, or NOTHING where the picture is mixed or unknown."""
    areas = area_of[marks]
    best = np.zeros((GRID, GRID), np.float32)
    result = np.full((GRID, GRID), NOTHING, np.uint8)
    for area in np.unique(areas):
        if area == NOTHING:
            continue
        cover = Image.fromarray(((areas == area) * 255).astype(np.uint8)).resize((GRID, GRID), Image.BOX)
        cover = np.asarray(cover, np.float32) / 255
        result[cover > best] = area
        best = np.maximum(best, cover)
    result[best < CLEAR] = NOTHING
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('folder')
    parser.add_argument('target')
    parser.add_argument('--small', action='store_true')
    options = parser.parse_args()
    areas = vocabulary.load_areas()
    place = {name: a for a, area in enumerate(areas) for name in area.labels}
    area_of = np.full(256, NOTHING, np.uint8)
    known = set()
    for line in files.read(NAMES).decode().splitlines():
        number, _, name = line.partition(': ')
        if name in place:
            area_of[int(number) - 1] = place[name]
            known.add(name)
    assert known == set(place), f'COCO-Stuff does not know {set(place) - known}'

    archive = zipfile.ZipFile(files.keep(MAPS, os.path.join(options.folder, 'stuffthingmaps.zip')))
    members = [name for name in archive.namelist() if name.endswith('.png')]
    result = {}
    for part, number in (('train2017', LEARN), ('val2017', CHECK)):
        chosen = sorted((name for name in members if name.startswith(part)), key=draw)[:20 if options.small else number]
        grids = [squares(np.asarray(Image.open(io.BytesIO(archive.read(name)))), area_of) for name in chosen]
        result[part] = np.array([name[:-4] for name in chosen]), np.stack(grids)
    names = np.concatenate([result['train2017'][0], result['val2017'][0]])
    grids = np.concatenate([result['train2017'][1], result['val2017'][1]])
    np.savez_compressed(options.target, names=names, squares=grids)
    count = np.bincount(grids[grids != NOTHING], minlength=len(areas))
    print(f'{len(names)} pictures, {np.mean(grids != NOTHING):.0%} of the squares are clear')
    print(', '.join(f'{area.word} {n / count.sum():.1%}' for area, n in zip(areas, count)))


if __name__ == '__main__':
    main()
