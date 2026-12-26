"""Reads things.txt and areas.txt, the lists of everything the recognition of RetroCam knows."""
import dataclasses
import hashlib
import os

HERE = os.path.dirname(os.path.abspath(__file__))
THINGS = os.path.join(HERE, 'things.txt')
AREAS = os.path.join(HERE, 'areas.txt')


@dataclasses.dataclass
class Thing:
    word: str
    group: str
    broader: str | None
    captions: list[str]
    labels: list[str]


@dataclasses.dataclass
class Group:
    id: str
    name: str
    goals: dict[str, float]
    labels: list[str]


@dataclasses.dataclass
class Area:
    word: str
    group: str
    labels: list[str]


def _parts(text):
    return [part.strip() for part in text.split(';') if part.strip()]


def _lines(path):
    for number, line in enumerate(open(path, encoding='utf-8'), 1):
        line = line.strip()
        if line and not line.startswith('#'):
            yield number, line, [cell.strip() for cell in line.split('|')]


def load(path=THINGS):
    """The groups and the things in the order of the file, which is also the order in the model."""
    groups, things = [], []
    for number, line, cells in _lines(path):
        if line.startswith('@'):
            assert len(cells) == 4, f'line {number}: a group has four parts'
            goals = {goal: float(weight) for goal, weight in (pair.split('=') for pair in cells[2].split())}
            groups.append(Group(cells[0][1:], cells[1], goals, _parts(cells[3])))
        else:
            assert len(cells) == 3, f'line {number}: a thing has three parts'
            word, _, broader = (part.strip() for part in cells[0].partition(' < '))
            things.append(Thing(word, groups[-1].id, broader or None, _parts(cells[1]), _parts(cells[2])))
            assert things[-1].captions, f'line {number}: a thing needs a caption'
    words = [thing.word for thing in things]
    twice = {word for word in words if words.count(word) > 1}
    assert not twice, f'words must differ: {sorted(twice)}'
    place = {thing.word: thing for thing in things}
    for thing in things:
        seen, above = {thing.word}, thing.broader
        while above:
            assert above in place, f'{thing.word}: the broader word {above} does not exist'
            assert above not in seen, f'{thing.word}: the broader words go round in circles'
            assert place[above].group == thing.group, f'{thing.word}: {above} belongs to another group'
            seen.add(above)
            above = place[above].broader
    return groups, things


def load_areas(path=AREAS):
    areas = [Area(cells[0], cells[1], _parts(cells[2])) for _, _, cells in _lines(path)]
    names = [name for area in areas for name in area.labels]
    assert len(names) == len(set(names)), 'a name can only belong to one area'
    return areas


def ancestors(things):
    """For each thing the places of all its broader words, the nearest first."""
    place = {thing.word: i for i, thing in enumerate(things)}
    rows = []
    for thing in things:
        row, above = [], thing.broader
        while above:
            row.append(place[above])
            above = things[place[above]].broader
        rows.append(row)
    return rows


def listing(counts=None, usual=None):
    """The lists in the form in which the app reads them: with the confirmed pictures of each thing and how common it is."""
    groups, things = load()
    group_place = {group.id: g for g, group in enumerate(groups)}
    place = {thing.word: k for k, thing in enumerate(things)}
    return {
        'schemaVersion': 1,
        'words': fingerprint(),
        'groups': [{'id': group.id, 'name': group.name, 'goals': group.goals} for group in groups],
        'areas': [{'word': area.word, 'group': group_place[area.group]} for area in load_areas()],
        'things': [{'word': thing.word, 'group': group_place[thing.group], 'broader': place.get(thing.broader, -1),
                    'pictures': int(counts[k]) if counts is not None else 0,
                    'usual': round(float(usual[k]), 5) if usual is not None else 0.01} for k, thing in enumerate(things)],
    }


def fingerprint(captions=True):
    """Tells whether a model was made from these very lists. Without the captions: whether the pictures still fit."""
    text = ''.join(open(path, encoding='utf-8').read().replace('\r\n', '\n') for path in (THINGS, AREAS))
    if not captions:
        groups, things = load()
        text = repr([(group.id, group.labels) for group in groups] + [(t.word, t.group, t.broader, t.labels) for t in things])
    return hashlib.sha256(text.encode('utf-8')).hexdigest()[:16]


if __name__ == '__main__':
    groups, things = load()
    areas = load_areas()
    captions = sum(len(thing.captions) for thing in things)
    blind = sum(1 for thing in things if not thing.labels)
    print(f'{len(groups)} groups, {len(things)} things, {captions} captions, {blind} things without labelled photos')
    print(f'{len(areas)} areas, fingerprint {fingerprint()} {fingerprint(False)}')
