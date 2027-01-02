"""BossShots inputs and film order for the complete scythe."""
import rehearse

MOVES = dict(forward=('W', 3.35), back=('S', 2.05), left=('A', 1.52), right=('D', 1.52),
             crouch=('Shift', 2.55), jump=('Space', 3.2), sprint=('Ctrl W', 3.65),
             rising=('Ctrl W Space +2', 6.25), apex=('Ctrl W Space +6', 7.4), falling=('Ctrl W Space +9', 8.2))
SIDE = 'view -6.2 -58 1.65 0 -58.55 1.65'


def script():
    rehearse.TAKES.clear()
    for prefix, camera in [('side', SIDE), ('own', 'view own')]:
        for move, (_, gap) in MOVES.items():
            view = camera
            if prefix == 'side' and gap > 5:
                view = 'view -7.5 -58 4.55 0 -58.55 4.55'
            rehearse.TAKES[prefix+'_'+move] = view, (), gap
    rehearse.TAKES.update(mix=('view own', (), 2.6), main=(SIDE, (), 2.6), mace=(SIDE, (), 2.99))
    for name in ('wall','edge','slope','walk','held','eye'):
        rehearse.TAKES[name] = ('view own' if name == 'eye' else SIDE, (), 3.2)
    rehearse.script(direction)


def direction(put, name, t):
    move = name.split('_')[-1]
    duration = 51
    if name.startswith("own_") or name == "mix":
        put(t-12, 'press key.togglePerspective 0')

    def press(at, key, length=3):
        put(t+at, f'press key.{key} {length}')

    def attack(at, key=''):
        if key:
            press(at-1, key)
        press(at, 'attack', 0)

    if name in ('wall', 'edge', 'slope', 'walk', 'held', 'eye'):
        put(t-8, 'fill -3 -60 1 3 -57 2 air')
        put(t-7, 'fill -3 -61 1 3 -61 2 polished_andesite')
        if name == 'wall':
            put(t+10, 'fill -3 -60 1 3 -58 1 polished_andesite')
        if name == 'edge':
            put(t-5, 'fill -3 -64 1 3 -61 2 air')
        if name == 'slope':
            press(5, 'jump', 1)
            put(t+13, 'fill -3 -60 1 3 -60 2 stone_slab')
        if name == 'held':
            press(7, 'forward', 51)
            attack(8)
            attack(14)
            attack(32)
        elif name == 'eye':
            attack(8, 'left')
        else:
            attack(8, '' if name == 'slope' else 'forward')
    elif name == 'mix':
        duration = 206
        for tick, key in [(6,''),(10,'left'),(18,''),(36,''),(52,''),(74,'back'),(88,''),
                          (103,'right'),(118,''),(135,'sneak'),(152,''),(183,'left')]:
            attack(tick, key)
    elif name in ('main','mace'):
        for tick in ([6,9,24] if name == 'main' else [6,21]):
            attack(tick)
        duration = 72
    elif move in ('sprint','rising','apex','falling'):
        press(2,'forward',17)
        press(2,'sprint',17)
        if move != 'sprint':
            press(8,'jump',1)
        attack(8+dict(sprint=0,rising=2,apex=6,falling=9)[move])
    elif move == 'jump':
        press(6,'jump',1)
        attack(9)
    else:
        attack(8, 'sneak' if move == 'crouch' else move)
    put(t, f'film directions/{name} {duration} clip')
    return duration


if __name__ == '__main__':
    script()
