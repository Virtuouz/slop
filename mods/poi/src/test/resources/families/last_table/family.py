"""The Last Table: laid for twelve, eleven chairs. By day a picnic, by night one warm lamp over the place without a chair."""

from poi_kit import Family

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

LEGEND = {
    # The ground: worn where chairs were pushed back, and one track from the gap.
    "g": "coarse_dirt", "r": "rooted_dirt",
    "n": "dark_oak_stairs[facing=north]", "s": "dark_oak_stairs[facing=south]", "t": "spruce_slab[type=top]",
    "P": "dark_oak_log[axis=y]", "X": "dark_oak_log[axis=x]", "Z": "dark_oak_log[axis=z]",
    # A plate at each place, and what is between them.
    # The place without a chair has the gold one, and the only candle that burns.
    "O": "light_weighted_pressure_plate[power=0]", "C": "candle[candles=3,lit=true]", "a": "air",
    "o": "heavy_weighted_pressure_plate[power=0]", "w": "white_carpet", "c": "candle[candles=3,lit=false]", "k": "cake[bites=2]",
    "j": "decorated_pot[facing=south]", "m": "melon", "u": "flower_pot",
    "l": "soul_lantern[hanging=true]", "L": "lantern[hanging=true]",
    "v": "dark_oak_leaves[persistent=true]", "h": "hanging_roots",
}
ground = ["..ggg..g.........",
          "..ggggggggggg....",
          ".gggrgggrggrggg..",
          ".ggrggggggrgggg..",
          "..gggrgggggggrg..",
          ".gggggrggggggggg.",
          "..gggggggrggrgg..",
          "....gg..gg..g....",
          ".........gg......"]
chairs = [".................",
          ".P......P......P.",
          "..ananananananaa.",
          "..ttttttttttttt..",
          "..ttttttttttttt..",
          "..ttttttttttttt..",
          "..asasasaaasasa..",
          ".P......Paa....P.",
          ".........aa.XXX.."]
places = [".................",
          ".P......P......P.",
          ".................",
          "...o.o.o.o.o.o...",
          "..wcwjwkwCwwmuw..",
          "...o.o.o.O.o.o...",
          ".................",
          ".P......P......P.",
          "................."]
posts = [".................", ".P......P......P.", *["................."] * 5, ".P......P........", "................."]
lamps = [".................", ".P......P......P.", "....h............", ".................", "...l..l..L..l....", ".................",
         ".................", ".P......P........", "................."]
beams = [".Z......Z......Z.",
         "XZXXXXXXZXXXXXXZX",
         ".Z......Z......Z.",
         ".Z......Z......Z.",
         ".ZXXXXXXZXXXXXXZ.",
         ".Z......Z........",
         ".Z......Z........",
         "XZXXXXXXZXX......",
         ".Z......Z........"]
leaves = ["vvv..............", "vvvvv............", ".vvv.............", "..v..............", *["................."] * 5]

dry = f.biomes("open_dry_land", "plains", "sunflower_plains", "meadow", "savanna", "snowy_plains")
f.scene("last_table", (LEGEND, [ground, chairs, places, posts, lamps, beams, leaves]), dry,
        spacing=48, separation=24, salt=91224411)
