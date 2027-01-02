"""Install the accepted curves and apply spear-only continuation rules."""
import json
import sys
from pathlib import Path

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parents[1]))
from install import ASSETS, DATA, WEAPONS, install, write

install(here)
path = DATA / 'graph/spear/main.json'
main = json.loads(path.read_text())
# The short butt can pass under a distant enemy. Carry the turn into
# the lunge only on a fresh tap, even if the butt found no chin.
del main['nodes']['follow_3']['links'][0]['if']
# Keep a fresh target standing for the lunge. The opening four contacts
# share the light stagger budget, including a doubled opening interception.
for node in ("main", "follow_1", "follow_2", "follow_3"):
    blow = main["nodes"][node]["blows"][0]
    blow["stagger"] = blow["knock_points"] = 6
main["nodes"]["follow_3"]["links"].insert(0, dict(on="light", direction="back", to="back"))
write(path, main)


# The graph distance is measured from the centre of the player to the near face.
for path in (DATA/'graph/spear').glob('*.json'):
    graph = json.loads(path.read_text())
    for name, node in graph['nodes'].items():
        # Let the point and butt run through contact. Freezing the drawing
        # here would fight the push from an incoming strike during the turn.
        for blow in node["blows"]:
            blow["hit_stop"] = 0
        if name != 'back':
            node['distance'] = 1.9
    write(path, graph)

style = DATA/'moveset/spear.json'
target = WEAPONS/'data/slop_weapons/slop_combat/moveset/spear.json'
write(target, dict(json.loads(style.read_text()), two_handed=True))
style.unlink()
binding = DATA/'weapon/spear.json'
write(WEAPONS/'data/slop_weapons/slop_combat/weapon/spear.json',
      dict(json.loads(binding.read_text()), moveset='slop_weapons:spear'))
binding.unlink()
write(WEAPONS/'assets/slop_weapons/models/item/spear.json', {
    'parent':'slop_weapons:item/held_weapon',
    'textures':{'layer0':'slop_weapons:item/spear'}})

# A tap on butt contact must be buffered before the weapon turns back to guard.
write(ASSETS/'windows/spear/main.json', {'follow_3':dict(lead=0, buffer=2, late=10)})
