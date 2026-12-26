"""Chooses the pictures the recognition learns from, and collects what people said about them.

Open Images V7 holds the answers of people to questions such as "is there a cat in this picture?" for millions of
freely licensed pictures. Common things are learned from its validation and test parts; things that are rare
there get more pictures from its large training part. A share of the pictures is held back: the training never
sees them, so they show how good the recognition really is.

    python pictures.py <folder for downloads> <pictures.npz> [--small]
"""
import argparse
import collections
import csv
import hashlib
import heapq
import os

import numpy as np

import files
import vocabulary

SOURCE = 'https://storage.googleapis.com/openimages/v7/'
# Of the training part the public archive only keeps the pictures in which people also drew boxes.
HOSTED = 'https://storage.googleapis.com/openimages/2018_04/train/train-images-boxable.csv'
PER_THING = 500     # pictures of a common thing
RARE = 400          # a thing with fewer pictures than this gets more of them from the training part
NATURAL = 40000     # pictures taken blindly: what people photograph in general
STRICT = 0.05       # so rarely may "no" to a broader word meet "yes" to a narrower one
HELD = 0.15         # share of the pictures that only serve to check the result


def draw(name, salt=''):
    """A fixed number between 0 and 1 for a picture, so the choice is random but always the same."""
    return int.from_bytes(hashlib.blake2b((salt + name).encode(), digest_size=8).digest(), 'big') / 2 ** 64


def rules_of(labels, ids):
    """Each label as a list of sets of class ids; a picture needs one of every set."""
    rules = []
    for label in labels:
        names = [label] if label.lower() in ids else [part.strip() for part in label.split(' & ')]
        for name in names:
            assert name.lower() in ids, f'Open Images has no class "{name}"'
        rules.append([ids[name.lower()] for name in names])
    return rules


class Answers:
    """What people confirmed and rejected: for each picture the class ids."""

    def __init__(self, wanted):
        self.wanted = wanted
        self.yes = collections.defaultdict(set)
        self.no = collections.defaultdict(set)

    def add(self, name, label, confidence):
        if label in self.wanted:
            (self.yes if confidence.startswith('1') else self.no)[name].add(label)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('folder')
    parser.add_argument('target')
    parser.add_argument('--small', action='store_true', help='a handful of pictures, to try the whole way quickly')
    options = parser.parse_args()
    groups, things = vocabulary.load()
    above = vocabulary.ancestors(things)
    ids = collections.defaultdict(set)
    path = files.keep(SOURCE + 'oidv7-class-descriptions.csv', os.path.join(options.folder, 'classes.csv'))
    for label, name in csv.reader(open(path, encoding='utf-8', newline='')):
        ids[name.lower()].add(label)

    rules = [rules_of(thing.labels, ids) for thing in things]
    group_rules = [rules_of(group.labels, ids) for group in groups]
    # Only the first name can reject: nobody asked "is this a stallion?" to find out that there is no horse.
    reject = [rule[0][0] if rule and len(rule[0]) == 1 else set() for rule in rules]
    group_reject = [rule[0][0] for rule in group_rules]
    wanted = {label for rule in rules + group_rules for sides in rule for side in sides for label in side}
    single, pairs = collections.defaultdict(list), []
    for k, rule in enumerate(rules):
        for sides in rule:
            if len(sides) == 1:
                for label in sides[0]:
                    single[label].append(k)
            else:
                pairs.append((k, sides))

    def shown(labels):
        """The things that a picture with these confirmed labels shows, without their broader words."""
        found = {k for label in labels for k in single.get(label, ())}
        found.update(k for k, sides in pairs if all(labels & side for side in sides))
        return found

    answers = Answers(wanted)
    for part, folder in (('val', 'validation'), ('test', 'test')):
        name = f'oidv7-{part}-annotations-human-imagelabels.csv'
        with open(files.keep(SOURCE + name, os.path.join(options.folder, name)), encoding='utf-8') as lines:
            next(lines)
            for line in lines:
                picture, _, label, confidence = line.rstrip('\n').split(',')
                answers.add(f'{folder}/{picture}', label, confidence)
    pool = sorted(set(answers.yes) | set(answers.no), key=draw)
    print(f'{len(pool)} pictures with answers', flush=True)

    pictures_of = collections.defaultdict(list)
    for name in pool:
        for k in shown(answers.yes[name]) if name in answers.yes else ():
            pictures_of[k].append(name)
    natural = set(pool[:NATURAL])
    chosen = dict.fromkeys(pool[:NATURAL])
    for k in range(len(things)):
        chosen.update(dict.fromkeys(pictures_of[k][:PER_THING]))
    print(f'{len(chosen)} of them chosen', flush=True)

    # The rare things. The file of the training part has 57 million lines, so it is read twice instead of kept.
    missing = {k: RARE - len(pictures_of[k]) for k in range(len(things)) if rules[k] and len(pictures_of[k]) < RARE}
    if missing and not options.small:
        name = 'oidv7-train-annotations-human-imagelabels.csv'
        path = files.keep(SOURCE + name, os.path.join(options.folder, name))
        rare = collections.defaultdict(list)
        for k in missing:
            for sides in rules[k]:
                if len(sides) == 1:
                    for label in sides[0]:
                        rare[label.encode()].append(k)
        with open(files.keep(HOSTED, os.path.join(options.folder, 'hosted.csv')), 'rb') as lines:
            next(lines)
            hosted = {line[:line.index(b',')] for line in lines}
        print(f'{len(hosted)} pictures of the training part can be had', flush=True)
        # Of each thing the pictures with the smallest numbers; the largest of them comes first in its heap.
        best = collections.defaultdict(list)
        with open(path, 'rb') as lines:
            next(lines)
            for line in lines:
                cells = line.split(b',')
                if cells[2] in rare and cells[3].startswith(b'1') and cells[0] in hosted:
                    ticket = -draw(cells[0].decode()), cells[0]
                    for k in rare[cells[2]]:
                        row = best[k]
                        if len(row) < missing[k]:
                            if ticket not in row:
                                heapq.heappush(row, ticket)
                        elif ticket > row[0] and ticket not in row:
                            heapq.heappushpop(row, ticket)
        more = {picture for row in best.values() for _, picture in row}
        with open(path, 'rb') as lines:
            next(lines)
            for line in lines:
                cells = line.split(b',')
                if cells[0] in more:
                    answers.add('train/' + cells[0].decode(), cells[2].decode(), cells[3].decode())
        chosen.update(dict.fromkeys('train/' + picture.decode() for picture in more))
        print(f'{len(more)} pictures of {len(missing)} rare things added', flush=True)

    names = sorted(chosen, key=lambda name: draw(name, 'order'))
    if options.small:
        names = names[:400]

    of_group = {group.id: g for g, group in enumerate(groups)}
    group_of = [of_group[thing.group] for thing in things]

    # Who sees a backpack says "no" to "handbag", although it is a bag. So "no" to a broader word or to a group only
    # counts for what lies below it when people who confirmed that hardly ever said "no" to the broader one.
    met, met_group = collections.defaultdict(lambda: np.zeros(2, np.int64)), np.zeros((len(groups), 2), np.int64)
    for name in pool:
        yes, no = answers.yes.get(name, set()), answers.no.get(name, set())
        there = shown(yes)
        for k in there:
            for a in above[k]:
                if reject[a] & (yes | no):
                    met[a, k][0 if reject[a] & yes else 1] += 1
        for g in {group_of[k] for k in there}:
            if group_reject[g] & (yes | no):
                met_group[g][0 if group_reject[g] & yes else 1] += 1
    together = collections.defaultdict(lambda: np.zeros(2, np.int64))
    for (a, _), count in met.items():
        together[a] += count
    strict = lambda count: count.sum() >= 5 and count[1] <= STRICT * count.sum()
    below = collections.defaultdict(set)
    for k, row in enumerate(above):
        for a in row:
            if strict(met[a, k] if met[a, k].sum() >= 20 else together[a]):
                below[a].add(k)
    can_miss = [strict(count) for count in met_group]
    loose = collections.defaultdict(list)
    for k, row in enumerate(above):
        for a in row:
            if k not in below[a]:
                loose[a].append(things[k].word)
    print('"no" says nothing about what lies below: ' + '; '.join(f'{things[a].word} ({len(words)}: {", ".join(words[:4])})' for a, words in loose.items()))
    print('"no" says nothing about the group: ' + ', '.join(group.name for group, sure in zip(groups, can_miss) if not sure), flush=True)

    def verdict(name):
        """What a picture shows and what it surely does not show: things and groups."""
        yes, no = answers.yes.get(name, set()), answers.no.get(name, set())
        there = shown(yes)
        for k in list(there):
            there.update(above[k])
        groups_there = {group_of[k] for k in there}
        groups_there.update(g for g, rule in enumerate(group_rules) if any(yes & sides[0] for sides in rule))
        absent = {k for k, labels in enumerate(reject) if labels & no and not labels & yes} - there
        for k in list(absent):
            absent.update(below[k])
        groups_absent = {g for g, labels in enumerate(group_reject) if can_miss[g] and labels & no and not labels & yes}
        return there, absent - there, groups_there, groups_absent - groups_there

    # How often people confirm and reject a thing in general; the choice above prefers confirmed pictures.
    total = np.zeros((4, max(len(things), len(groups))), np.int64)
    for name in pool:
        for row, members in enumerate(verdict(name)):
            for member in members:
                total[row, member] += 1
    tables = [[], [], [], []]
    for i, name in enumerate(names):
        for table, members in zip(tables, verdict(name)):
            table.extend((i, member) for member in sorted(members))
    tables = [np.array(table, np.int32).reshape(-1, 2) for table in tables]
    np.savez_compressed(
        options.target,
        names=np.array(names),
        natural=np.array([name in natural for name in names]),
        held=np.array([draw(name, 'held') < HELD for name in names]),
        yes=tables[0], no=tables[1], group_yes=tables[2], group_no=tables[3], total=total,
        fingerprint=vocabulary.fingerprint(False),
    )
    count = np.bincount(tables[0][:, 1], minlength=len(things))
    print(f'{len(names)} pictures, {len(tables[0])} confirmed and {len(tables[1])} rejected things')
    print('fewest pictures:', ', '.join(f'{things[k].word} {count[k]}' for k in np.argsort(count, kind='stable')[:60]))


if __name__ == '__main__':
    main()
