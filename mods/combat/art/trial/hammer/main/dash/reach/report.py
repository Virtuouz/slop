"""Generate the review tables from measured head clearance, including shaft saves."""
from pathlib import Path


def cell(row):
    def blow(hit, margin, side, *_):
        if hit == 'H':
            return 'H'
        return ('S/' if hit else '') + side + (f'{margin:.3f}' if margin >= .0005 else '<.001')
    return ' · '.join(blow(*r) for r in row)


def write(out, table, bands):
    text = [Path(__file__).with_name('README.md').read_text(), '## Stationary reach by blow', '',
            '| Blow | Near | Far | Stop |', '|---|---:|---:|---:|']
    for name, (lo, hi) in zip(('Sweep', 'Cross', 'Slam'), bands):
        text.append(f'| {name} | {lo:.3f} | {hi:.3f} | {lo+.1:.3f} |')
    for rule, title in [('D', 'Recommended'), ('base', 'Current clearance'), ('A', 'A · Head stop'),
                        ('B', 'B · Head stop with haft'), ('C', 'C · Head stop with limited retreat')]:
        text.extend(['', '## '+title])
        for mode in ('still', 'push', 'walk'):
            text.extend(['', '### '+dict(still='Stationary', push='Knockback', walk='Approaching')[mode], '',
                         '| Start | None | Forward | Back | Left | Right | Left → right → forward |',
                         '|---:|---|---|---|---|---|---|'])
            for dist, case in table.items():
                entries = [cell(row) for row in case[rule][mode].values()]
                text.append(f'| {dist:.1f} | '+ ' | '.join(entries)+' |')
    (out/'README.md').write_text('\n'.join(text)+'\n')
