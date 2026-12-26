"""Puts what the tower saw in this run and in earlier ones into one file, so no picture is looked at twice.

    python store.py <folder with store.npz and features-*.npz>
"""
import glob
import os
import sys

import numpy as np

folder = sys.argv[1]
store = os.path.join(folder, 'store.npz')
new = sorted(glob.glob(os.path.join(folder, 'features-*.npz')))
parts = [np.load(path) for path in ([store] if os.path.exists(store) else []) + new]
names, seen = np.concatenate([part['names'] for part in parts]), np.concatenate([part['seen'] for part in parts])
_, first = np.unique(names, return_index=True)
for part in parts:
    part.close()
np.savez(store, names=names[first], seen=seen[first])
for path in new:
    os.remove(path)
os.link(store, os.path.join(folder, 'features-store.npz'))
print(f'{len(first)} pictures are known')
