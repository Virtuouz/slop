"""Generate the controlled integrated-server trial or read a BossShots log."""
from pathlib import Path
import sys
import rehearse


def table(file):
    cells = {}
    for line in Path(file).read_text().splitlines():
        if 'PROBE done' in line:
            break
        if 'PROBE ' in line:
            mode, name, gap = line.split('PROBE ')[1].split()
            cell = cells[mode, name, float(gap)] = {}
        if 'TOUCH ' in line:
            key, power = line.split('TOUCH ')[1].split()
            assert key not in cell
            cell[key] = float(power)
    else:
        raise ValueError('Incomplete server study')
    assert len(cells) == 319
    assert not any(v for (m,n,d),v in cells.items() if m=='wall')
    return cells


def compare(before, after):
    import pack
    names = list(dict.fromkeys(n for _, n, _ in after))
    ranges = [i / 4 for i in range(6, 19)]
    for mode in ('still', 'walk'):
        print('###', 'Stationary' if mode == 'still' else 'Walking', 'zombie\n')
        print('| Move |' + '|'.join(f'{d:g}' for d in ranges) + '|')
        print('|---|' + '---|' * len(ranges))
        for name in names:
            nodes = ['reap', 'wheel', 'plant'] if name == 'main' else [name]
            keys = [(n+'_' if n in (*pack.VAULT, 'left', 'right') else '') + b.name + ':0'
                    for n in nodes for b in pack.PARTS[n][3]]
            lo, hi = (2.5, 4.5) if name in (*pack.VAULT, 'sprint') else (1.5, 3 if name=='back' else 3.25)
            cells = []
            for d in ranges:
                old, new = before[mode,name,d], after[mode,name,d]
                assert set(old) <= set(keys) and set(new) <= set(keys)
                if lo <= d <= hi:
                    assert len(new) == len(keys), (mode, name, d, new)
                def marks(row):
                    return ''.join('–' if k not in row else 'h' if row[k]==.5 else str(i+1)
                                   for i,k in enumerate(keys))
                cells.append(marks(old)+' / '+marks(new))
            print('| '+name+' |'+'|'.join(cells)+'|')
        print()
    print('### Additional targets at 2.5 blocks\n')
    print('| Move | Pair before | Pair after | Ravager before | Ravager after |')
    print('|---|---|---|---|---|')
    for name in names:
        def pair(data):
            return ' + '.join(str(sum(k.endswith(suffix) for k in data['pair',name,2.5]))
                              for suffix in (':0', ':1'))
        assert after['wide', name, 2.5]
        print('|',name,'|',pair(before),'|',pair(after),'|',len(before['wide',name,2.5]),
              '|',len(after['wide',name,2.5]),'|')


if __name__ == '__main__':
    if len(sys.argv) == 1:
        rehearse.TAKES.clear()
        rehearse.script(setup=lambda put, name, gap, t: put(t, "tag @a add reach_study"))
    else:
        compare(table(sys.argv[1]), table(sys.argv[2]))
