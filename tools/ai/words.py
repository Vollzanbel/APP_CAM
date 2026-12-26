"""Turns the captions of things.txt into directions, with the text tower that belongs to the image tower.

A picture and its caption point into the same direction, so the recognition knows a thing by its caption before it
has learned from a single picture of it.

    python words.py <words.npz>
"""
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


def main():
    groups, things = vocabulary.load()
    model = open_clip.create_model(MODEL).eval()
    tokens = open_clip.get_tokenizer(MODEL)
    captions = [(k, frame.format(caption)) for k, thing in enumerate(things) for caption in thing.captions for frame in FRAMES]
    total = np.zeros((len(things), tower.EMBEDDING), np.float64)
    with torch.inference_mode():
        for start in range(0, len(captions), 128):
            part = captions[start:start + 128]
            directions = model.encode_text(tokens([text for _, text in part]), normalize=True).double().numpy()
            np.add.at(total, [k for k, _ in part], directions)
        # Both towers must belong together: the same picture gives the same direction.
        torch.manual_seed(1)
        picture = torch.rand(1, tower.SIZE, tower.SIZE, 3) * 255
        one = tower.build()(picture)[0]
        two = model.encode_image(picture.permute(0, 3, 1, 2) / 127.5 - 1, normalize=True)
    fit = float((one * two).sum())
    print(f'{len(captions)} captions; the towers agree to {fit:.5f}')
    assert fit > 0.999, 'the text tower belongs to another image tower'
    total /= np.linalg.norm(total, axis=1, keepdims=True)
    of_group = np.array([[thing.group for thing in things].count(group.id) for group in groups])
    assert of_group.min() > 0
    middle = np.stack([np.mean([total[k] for k, thing in enumerate(things) if thing.group == group.id], 0) for group in groups])
    middle /= np.linalg.norm(middle, axis=1, keepdims=True)
    np.savez(sys.argv[1], things=total.astype(np.float32), groups=middle.astype(np.float32))


if __name__ == '__main__':
    main()
