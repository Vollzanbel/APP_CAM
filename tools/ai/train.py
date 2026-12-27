"""Teaches the recognition: from what people said about the pictures to words with honest percentages.

Every word is one direction in the space of the image tower. It starts as the direction of its caption and then
moves towards the pictures in which people confirmed the thing, the further the more pictures there are. After
that the percentages are set so that "80 %" is right in about 80 of 100 cases. Pictures that were held back
measure the result.

    python train.py <folder with pictures.npz, words.npz, features-*.npz and squares-*.npz> <folder for the result>
"""
import collections
import glob
import json
import os
import sys
import time

import numpy as np
import torch
from torch.nn import functional as F

import tower
import vocabulary
from pictures import draw

SHARP = 40.0        # how much the score changes with the direction
FOLDS = 4
STEPS = 700
BATCH = 4096
FEW = 8             # with fewer confirmed pictures a thing keeps the direction of its caption
DOUBT = 0.3         # how much "nobody said that it is there" counts as "it is not there"
FLOOR = 150         # a rare thing counts as if at least so many of the pool showed it
NARROW = 0.75       # a narrower word takes the place of a broader one when it is at least so nearly as sure
TELLING = 0.25      # what a word gains for being rare: "Kastel" says more about a picture than "Pohon"
ALONE = 0.1         # how sure a word may be when its kind of subject is not in the picture at all,
FOLLOWS = 2.3       # and how much surer with every bit of that kind
STRENGTHS = (20, 60, 200, 600)
STARTED = time.time()


def say(text):
    print(f'[{time.time() - STARTED:5.0f} s] {text}', flush=True)


class Data:
    """The pictures, what the tower saw in them, and what people said about them."""

    def __init__(self, folder):
        pictures = np.load(os.path.join(folder, 'pictures.npz'))
        assert str(pictures['fingerprint']) == vocabulary.fingerprint(False), 'the pictures were chosen for another list'
        self.groups, self.things = vocabulary.load()
        names = pictures['names']
        place = {name: i for i, name in enumerate(names)}
        seen = np.zeros((len(names), tower.EMBEDDING), np.float32)
        ok = np.zeros(len(names), bool)
        for path in sorted(glob.glob(os.path.join(folder, 'features-*.npz'))):
            share = np.load(path)
            rows = np.array([place.get(name, -1) for name in share['names']], np.int64)
            seen[rows[rows >= 0]] = share['seen'][rows >= 0]
            ok[rows[rows >= 0]] = True
        wide = len(self.things)
        truth = np.zeros((len(names), wide + len(self.groups)), np.int8)
        for key, value, shift in (('no', -1, 0), ('yes', 1, 0), ('group_no', -1, wide), ('group_yes', 1, wide)):
            truth[pictures[key][:, 0], pictures[key][:, 1] + shift] = value
        self.names, self.seen, self.truth = names[ok], seen[ok], truth[ok]
        self.natural, self.held = pictures['natural'][ok], pictures['held'][ok]
        self.fold = np.array([int(draw(name, 'fold') * FOLDS) for name in self.names])
        total = pictures['total']
        self.confirmed = np.concatenate([total[0, :wide], total[2, :len(self.groups)]])
        self.rejected = np.concatenate([total[1, :wide], total[3, :len(self.groups)]])
        self.middle = self.seen[self.natural & ~self.held].mean(0)
        self.seen = torch.from_numpy(self.seen - self.middle)
        self.pool = 167000 / max(self.natural.sum(), 1) if len(self.names) > 5000 else 1.0
        say(f'{len(self.names)} of {len(names)} pictures, {self.held.sum()} held back, {self.natural.sum()} taken blindly')


def weights(truth, doubtful=None):
    """How much each statement counts. "Nobody said so" counts little, and not at all where the thing may be."""
    yes, no = truth > 0, truth < 0
    unknown = ~(yes | no)
    if doubtful is not None:
        unknown &= ~doubtful
    share = np.minimum(1, 5 * np.maximum(yes.sum(0), 40) / np.maximum(unknown.sum(0), 1))
    return torch.from_numpy(yes | no).float() + torch.from_numpy(unknown).float() * torch.from_numpy(share).float()


def learn(seen, truth, weight, text, strength, steps=STEPS):
    """The directions and the starting points of all words. A strong [strength] keeps a word near its caption."""
    torch.manual_seed(1)
    target = torch.from_numpy(truth > 0)
    change = torch.zeros_like(text, requires_grad=True)
    start = torch.full((text.shape[0],), -4.0, requires_grad=True)
    optimiser = torch.optim.Adam([{'params': [change], 'lr': 3e-3}, {'params': [start], 'lr': 5e-2}])
    pace = torch.optim.lr_scheduler.CosineAnnealingLR(optimiser, steps)
    batch = min(BATCH, len(seen))
    for _ in range(steps):
        pick = torch.randint(len(seen), (batch,))
        score = SHARP * seen[pick] @ (text + change).T + start
        loss = F.binary_cross_entropy_with_logits(score, target[pick].float(), weight[pick], reduction='sum')
        loss = loss * len(seen) / batch + 0.5 * (strength * (change ** 2).sum(1)).sum()
        optimiser.zero_grad()
        loss.backward()
        optimiser.step()
        pace.step()
    return (text + change).detach(), start.detach()


def score_of(seen, model):
    direction, start = model
    return (SHARP * seen @ direction.T + start).numpy()


def precision(score, yes):
    """Average precision: 1 when every picture with the thing ranks before every picture without it."""
    order = np.argsort(-score, kind='stable')
    hits = yes[order]
    if not hits.any():
        return np.nan
    return float((np.cumsum(hits) / np.arange(1, len(hits) + 1))[hits].mean())


def precisions(score, truth, natural, least=10):
    """For each word against the rejected pictures, and against those plus all in which nobody mentioned it."""
    strict, wide = np.full(truth.shape[1], np.nan), np.full(truth.shape[1], np.nan)
    for k in range(truth.shape[1]):
        yes, no = truth[:, k] > 0, truth[:, k] < 0
        if yes.sum() < least:
            continue
        rest = no | (natural & (truth[:, k] == 0))
        wide[k] = precision(score[yes | rest, k], yes[yes | rest])
        if no.sum() >= least:
            strict[k] = precision(score[yes | no, k], yes[yes | no])
    return strict, wide


def importance(data, truth, natural):
    """Weights that undo the choice of the pictures: as if all pictures of the pool were there."""
    yes, no = truth > 0, truth < 0
    unknown = ~(yes | no) & natural[:, None]
    of_yes = np.maximum(data.confirmed, FLOOR) / np.maximum(yes.sum(0), 1)
    of_no = data.rejected / np.maximum(no.sum(0), 1)
    weight = yes * of_yes.astype(np.float32) + no * of_no.astype(np.float32) + unknown * np.float32(DOUBT * data.pool)
    # As certain as the number of confirmed pictures allows, not more.
    return weight.astype(np.float32) / of_yes.astype(np.float32)


def steady(score, truth, weight):
    """Straightens the percentages of every word; words with few pictures follow the others."""
    score, target, weight = torch.from_numpy(score), torch.from_numpy(truth > 0).float(), torch.from_numpy(weight)
    count = target.sum(0)
    slope, shift = torch.zeros(score.shape[1], requires_grad=True), torch.zeros(score.shape[1], requires_grad=True)
    middle = torch.zeros(2, requires_grad=True)
    optimiser = torch.optim.Adam([slope, shift, middle], lr=0.05)
    pace = torch.optim.lr_scheduler.CosineAnnealingLR(optimiser, 160)
    for _ in range(160):
        straight = score * torch.exp(slope) + shift
        loss = (F.binary_cross_entropy_with_logits(straight, target, reduction='none') * weight).sum(0)
        loss = loss[count > 0].sum() + (((slope - middle[0]) / 0.3) ** 2 + ((shift - middle[1]) / 1.5) ** 2).sum() / 2
        optimiser.zero_grad()
        loss.backward()
        optimiser.step()
        pace.step()
    return torch.exp(slope).detach(), shift.detach()


def blind(data, text, rows):
    """Percentages for words that only their caption describes, as far as captions can be trusted in general."""
    score = (SHARP * data.seen[rows] @ text.T).numpy()
    natural = data.natural[rows]
    usual, spread = score[natural].mean(0), score[natural].std(0)
    truth = data.truth[rows]
    known = np.flatnonzero((truth[:, :len(data.things)] > 0).sum(0) >= 60)
    if len(known) == 0:
        return torch.from_numpy(1 / spread).float(), torch.from_numpy(-4 - usual / spread).float()
    z = (score[:, known] - usual[known]) / spread[known]
    even = importance(data, truth, natural)[:, known]
    even[truth[:, known] > 0] *= np.broadcast_to(FLOOR / np.maximum(data.confirmed[known], FLOOR), z.shape)[truth[:, known] > 0]
    slope, shift = steady(z, truth[:, known], even)
    slope, shift = float(slope.mean()), float(shift.mean())
    return torch.from_numpy(slope / spread).float(), torch.from_numpy(shift - slope * usual / spread).float()


def percent(value):
    return 1 / (1 + np.exp(-np.clip(value, -30, 30)))


def telling(usual):
    """What each word gains in the order of the words, by how common the thing is in photos, from 0 to 1."""
    return TELLING * np.clip(-np.log10(np.maximum(usual, 1e-9)) / 3, 0, 1)


def kept(chance, kinds, place):
    """The chances of all words, none much surer than its whole kind of subject; the same rule as PictureReader in the app.

    [place] tells for each word which of the [kinds] it belongs to. A "Bangau" where no animal is seen is the crane
    of a harbour: Open Images and the captions often mean both with one word.
    """
    return np.minimum(chance, ALONE + FOLLOWS * kinds[..., place])


def shown(chance, above, gain, least=0.5, most=3):
    """The words the app would show for one picture, the most telling first; the same rule as PictureReader in the app."""
    clear = [k for k in np.flatnonzero(chance >= least)]
    hidden = {a for k in clear for a in above[k] if chance[k] >= NARROW * chance[a]}
    return sorted((k for k in clear if k not in hidden), key=lambda k: -chance[k] - gain[k])[:most]


def resemblance(data, rows):
    """How sure it is that a picture shows what the user has taught the app, from how much it resembles an example.

    Tried with the things of the list: two pictures of a thing are the examples, others of it and pictures of
    anything else are compared with them. One picture in ten counts as showing the thing again.
    """
    broader = {thing.broader for thing in data.things}
    seen = F.normalize(data.seen[rows], dim=1)
    truth, natural = data.truth[rows], data.natural[rows]
    random = np.random.default_rng(1)
    like, same, weight = [], [], []
    for k, thing in enumerate(data.things):
        yes = random.permutation(np.flatnonzero(truth[:, k] > 0))[:42]
        if thing.word in broader or len(yes) < 8:
            continue
        rest = random.permutation(np.flatnonzero(natural & (truth[:, k] <= 0)))[:200]
        for picked, value, share in ((yes[2:], 1.0, 0.1), (rest, 0.0, 0.9)):
            like.append((seen[picked] @ seen[yes[:2]].T).max(1).values)
            same.append(torch.full((len(picked),), value))
            weight.append(torch.full((len(picked),), share / len(picked)))
    if not like:
        return 12.0, -7.0
    like, same, weight = torch.cat(like), torch.cat(same), torch.cat(weight) / len(like) * 2
    line = torch.tensor([10.0, -6.0], requires_grad=True)
    optimiser = torch.optim.LBFGS([line], max_iter=200, line_search_fn='strong_wolfe')

    def step():
        optimiser.zero_grad()
        loss = (F.binary_cross_entropy_with_logits(line[0] * like + line[1], same, reduction='none') * weight).sum()
        loss.backward()
        return loss

    optimiser.step(step)
    return line[0].item(), line[1].item()


def learn_areas(folder, areas):
    """Where things are: from a square, its place and the whole picture to one of the areas."""
    parts = collections.defaultdict(list)
    before = 0
    for path in sorted(glob.glob(os.path.join(folder, 'squares-*.npz'))):
        share = np.load(path)
        for key in ('place', 'area', 'squares'):
            parts[key].append(share[key])
        parts['whole'].append(share['whole'][share['owner']])
        parts['check'].append(np.char.startswith(share['names'], 'val2017')[share['owner']])
        before += len(share['names'])
    place, area, squares, whole, check = (np.concatenate(parts[key]) for key in ('place', 'area', 'squares', 'whole', 'check'))
    say(f'{before} pictures with {len(area)} squares, {check.sum()} of them to check')
    place, area = torch.from_numpy(place.astype(np.int64)), torch.from_numpy(area.astype(np.int64))
    whole = torch.from_numpy(whole.astype(np.float32))
    train, test = torch.from_numpy(np.flatnonzero(~check)), torch.from_numpy(np.flatnonzero(check))
    results = []
    for tap in range(squares.shape[1]):
        square = torch.from_numpy(squares[:, tap].astype(np.float32))
        middle, spread = square[train].mean(0), square[train].std(0) + 1e-6
        square = (square - middle) / spread
        far = whole[train].mean(0)
        torch.manual_seed(1)
        near = torch.zeros(square.shape[1], len(areas), requires_grad=True)
        wide = torch.zeros(whole.shape[1], len(areas), requires_grad=True)
        spot = torch.zeros(tower.GRID ** 2, len(areas), requires_grad=True)
        optimiser = torch.optim.Adam([{'params': [near], 'lr': 2e-3}, {'params': [wide], 'lr': 2e-2}, {'params': [spot], 'lr': 2e-2}])
        pace = torch.optim.lr_scheduler.CosineAnnealingLR(optimiser, 1500)
        for _ in range(1500):
            pick = train[torch.randint(len(train), (min(4096, len(train)),))]
            score = square[pick] @ near + 10 * (whole[pick] - far) @ wide + spot[place[pick]]
            loss = F.cross_entropy(score, area[pick]) + 2e-3 * (near ** 2).sum() + 3e-4 * (wide ** 2).sum() + 1e-4 * (spot ** 2).sum()
            optimiser.zero_grad()
            loss.backward()
            optimiser.step()
            pace.step()
        with torch.no_grad():
            guess = (square[test] @ near + 10 * (whole[test] - far) @ wide + spot[place[test]]).argmax(1)
            right = (guess == area[test]).float().mean().item()
            say(f'areas read after block {tower.TAPS[tap]}: {right:.1%} of the squares right')
            table = np.zeros((len(areas), len(areas)), np.int64)
            np.add.at(table, (area[test].numpy(), guess.numpy()), 1)
            results.append((right, tower.TAPS[tap], table, {
                'area_near': (near.T / spread).numpy(), 'area_wide': (10 * wide.T).numpy(),
                'area_spot': (spot - (middle / spread) @ near - 10 * far @ wide).numpy(),
            }))
    return max(results, key=lambda result: result[0])


def main():
    folder, target = sys.argv[1:3]
    os.makedirs(target, exist_ok=True)
    data = Data(folder)
    words = np.load(os.path.join(folder, 'words.npz'))
    text = torch.from_numpy(np.concatenate([words['things'], words['groups']]))
    above = vocabulary.ancestors(data.things)
    wide = len(data.things)
    small = len(data.names) < 5000
    steps = 60 if small else STEPS
    rows = np.flatnonzero(~data.held)
    truth, seen, natural, fold = data.truth[rows], data.seen[rows], data.natural[rows], data.fold[rows]
    count = (truth > 0).sum(0)

    # How far may a word move away from its caption? One quarter of the pictures decides.
    learned, test = np.flatnonzero(fold != 0), np.flatnonzero(fold == 0)
    weight = weights(truth[learned])
    quality = {}
    for strength in STRENGTHS[:1] if small else STRENGTHS:
        model = learn(seen[learned], truth[learned], weight, text, torch.full((len(text),), float(strength)), steps)
        quality[strength] = precisions(score_of(seen[test], model), truth[test], natural[test], 5)[1]
        say(f'strength {strength}: {np.nanmean(quality[strength]):.4f}')
    strength = torch.full((len(text),), 60.0)
    for low, high in ((0, 60), (60, 150), (150, 1 << 30)):
        members = (count >= low) & (count < high)
        best = max(quality, key=lambda s: np.nan_to_num(np.nanmean(quality[s][members]) if (~np.isnan(quality[s][members])).any() else 0))
        strength[torch.from_numpy(members)] = float(best)
        say(f'{members.sum()} words with {low} to {high} pictures: strength {best}, ' + ', '.join(
            f'{s} -> {np.nanmean(q[members]):.4f}' for s, q in quality.items() if (~np.isnan(q[members])).any()))

    # Every picture is judged by a model that has not seen it. What looks like the thing although nobody said so
    # is no longer held against it in the second round.
    doubtful = None
    for round_ in (1, 2):
        judged = np.zeros(truth.shape, np.float32)
        for part in range(FOLDS):
            learned, test = np.flatnonzero(fold != part), np.flatnonzero(fold == part)
            weight = weights(truth[learned], None if doubtful is None else doubtful[learned])
            judged[test] = score_of(seen[test], learn(seen[learned], truth[learned], weight, text, strength, steps))
        doubtful = (judged > 0) & (truth == 0)
        say(f'round {round_}: {doubtful.sum() / len(rows):.2f} words a picture that nobody had mentioned')
    slope, shift = steady(judged, truth, importance(data, truth, natural))
    direction, start = learn(seen, truth, weights(truth, doubtful), text, strength, steps)
    direction, start = SHARP * direction * slope[:, None], start * slope + shift
    few = torch.from_numpy(count < FEW)
    few[wide:] = False
    blind_slope, blind_shift = blind(data, text, rows)
    direction[few] = SHARP * text[few] * blind_slope[few][:, None]
    start[few] = blind_shift[few]
    say(f'{int(few.sum())} words know only their caption')
    own = resemblance(data, rows)

    # How common every thing is, from the pictures that were taken blindly.
    everyday = percent((seen[np.flatnonzero(natural)] @ direction[:wide].T + start[:wide]).numpy())
    for k, row in enumerate(above):
        for a in row:
            everyday[:, a] = np.maximum(everyday[:, a], everyday[:, k])
    usual = everyday.mean(0)
    gain = telling(usual)
    say('most common: ' + ', '.join(f'{data.things[k].word} {usual[k]:.0%}' for k in np.argsort(-usual)[:25]))

    # The result, on pictures that nothing above has seen.
    rows = np.flatnonzero(data.held)
    truth, natural = data.truth[rows], data.natural[rows]
    chance = percent((data.seen[rows] @ direction.T + start).numpy())
    before = precisions((data.seen[rows] @ text.T).numpy(), truth, natural)
    after = precisions(chance, truth, natural)
    names = [group.id for group in data.groups]
    chance[:, :wide] = kept(chance[:, :wide], chance[:, wide:], [names.index(thing.group) for thing in data.things])
    report = ['# What the recognition can do', '', f'{len(rows)} pictures that the training never saw.', '']
    for name, part in (('things', slice(0, wide)), ('groups', slice(wide, None))):
        report.append(f'- {name}: precision {np.nanmean(after[0][part]):.3f} (captions alone {np.nanmean(before[0][part]):.3f}), '
                      f'with everything nobody mentioned as wrong {np.nanmean(after[1][part]):.3f} ({np.nanmean(before[1][part]):.3f})')
    lines = []
    common = np.flatnonzero(natural)
    for low in (0.5, 0.6, 0.7, 0.8, 0.9):
        inside = (chance[common] >= low) & (chance[common] < (low + 0.1 if low < 0.9 else 2))
        yes, no = (inside & (truth[common] > 0)).sum(), (inside & (truth[common] < 0)).sum()
        lines.append(f'{low:.0%}: {yes / max(yes + no, 1):.0%} of {yes + no}')
    report.append('- how often people agreed when the app says this much: ' + ', '.join(lines))
    first, three, words_shown, groups_shown = [], [], 0, 0
    for i in common:
        found = shown(chance[i, :wide], above, gain)
        words_shown += bool(found)
        groups_shown += bool(found) or bool((chance[i, wide:] >= 0.5).any())
        verdicts = [truth[i, k] for k in found]
        first.extend(verdicts[:1])
        three.extend(verdicts)
    first, three = np.array(first), np.array(three)
    summary = {
        'pictures': int(len(common)),
        'first': round(float((first > 0).sum() / max((first != 0).sum(), 1)), 3),
        'three': round(float((three > 0).sum() / max((three != 0).sum(), 1)), 3),
        'named': round(words_shown / max(len(common), 1), 3),
        'grouped': round(groups_shown / max(len(common), 1), 3),
        'precision': round(float(np.nanmean(after[0][:wide])), 3),
    }
    report.append(f'- first word right in {summary["first"]:.1%} of {(first != 0).sum()} judged cases, the first three in '
                  f'{summary["three"]:.1%} of {(three != 0).sum()}; a word for {summary["named"]:.1%} of the pictures, '
                  f'at least a group for {summary["grouped"]:.1%}')
    report.append('- something the user has taught, by how much a picture resembles the example: ' + ', '.join(
        f'{like:.1f} -> {percent(own[0] * like + own[1]):.0%}' for like in (0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9)))
    areas = vocabulary.load_areas()
    right, tap, table, area_heads = learn_areas(folder, areas)
    summary['areas'] = round(right, 3)
    report.append(f'- areas: {right:.1%} of the squares right, read after block {tap}')
    report += ['', '| Area | Found | Correct | Mostly mistaken for |', '|---|---|---|---|']
    for a, area in enumerate(areas):
        wrong = table[a].copy()
        wrong[a] = 0
        report.append(f'| {area.word} | {table[a, a] / max(table[a].sum(), 1):.0%} | {table[a, a] / max(table[:, a].sum(), 1):.0%} | '
                      f'{areas[int(wrong.argmax())].word} |')
    report += ['', '| Word | Pictures | Captions alone | Learned | Judged pictures only |', '|---|---|---|---|---|']
    order = np.argsort(np.nan_to_num(after[1][:wide], nan=9))
    number = lambda value: '' if np.isnan(value) else f'{value:.2f}'
    report += [f'| {data.things[k].word} | {count[k]} | {number(before[1][k])} | {number(after[1][k])} | {number(after[0][k])} |'
               for k in order]
    open(os.path.join(target, 'report.md'), 'w', encoding='utf-8').write('\n'.join(report) + '\n')
    print('\n'.join(report[:9]))

    # Judged pictures of the check that are wrong with great confidence, to look at.
    wrong = [(chance[i, k], data.names[rows[i]], data.things[k].word) for i in common
             for k in shown(chance[i, :wide], above, gain) if truth[i, k] < 0]
    with open(os.path.join(target, 'mistakes.txt'), 'w', encoding='utf-8') as file:
        file.writelines(f'{value:.2f} {name} {word}\n' for value, name, word in sorted(wrong, reverse=True)[:400])

    direction, start = direction.numpy(), start.numpy() - (direction @ torch.from_numpy(data.middle)).numpy()
    np.savez(os.path.join(target, 'heads.npz'), things=direction[:wide], things_start=start[:wide], groups=direction[wide:],
             groups_start=start[wide:], middle=data.middle, tap=tap, **area_heads)
    listing = vocabulary.listing(count, usual) | {'measured': summary, 'own': {'slope': round(own[0], 3), 'start': round(own[1], 3)}}
    json.dump(listing, open(os.path.join(target, 'listing.json'), 'w', encoding='utf-8'), ensure_ascii=False)
    np.savez_compressed(os.path.join(target, 'held.npz'), names=data.names[data.held], truth=truth)
    say('done')


if __name__ == '__main__':
    main()
