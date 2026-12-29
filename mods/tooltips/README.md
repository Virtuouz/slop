# Slop Tooltips

Readable tooltips for Minecraft 1.21.1 with Fabric. It is for the client only, so it works on any
server, and it needs Fabric API and nothing else: no Slop core and none of the other Slop mods.

- **Wrapping.** A line wider than 45% of the window (but never under 170 pixels) breaks at spaces.
  Colors and formatting stay, and indented lines stay indented.
- **On the screen.** The tooltip and its frame stay inside the window.
- **Scrolling.** A tooltip taller than the window keeps its name at the top, and the mouse wheel
  moves through the rest. The wheel does this only while such a tooltip shows.
- **Styles.** Item tooltips get their own colors, frames and ornaments: a quiet box for ordinary
  items, and more with a large picture of the item for uncommon, rare and epic items and for
  netherite gear. Other tooltips, such as buttons', stay vanilla's.
- **Details.** Lines that a mod marks as details show while **Shift** is held, or the key you set
  under Controls. A hint appears only when something is left out. An unbound key shows everything.

It covers every tooltip vanilla draws through `GuiGraphics`: item slots in all inventory screens,
creative and recipe book, item and text hovers in chat, books and the death screen, buttons, tabs
and statistics. The description box of the advancements screen is not a tooltip and is unchanged.
Pictures in tooltips, such as a bundle's, and other mods' own parts are never cut or rewrapped.

## Settings

`config/slop_tooltips.json`, read when the game starts.

| Setting | Default | What it does |
|---|---|---|
| `wrap` | `true` | Wrap long lines |
| `wrap_width_share` | `0.45` | Widest line, as a part of the window's width |
| `wrap_min_width` | `170` | Lines may always be this wide, in GUI pixels |
| `keep_on_screen` | `true` | Keep the tooltip inside the window |
| `scroll` | `true` | Scroll tooltips that are too tall |
| `details` | `true` | Hide details until the key is held |
| `styles` | `true` | Style item tooltips |
| `animate` | `true` | Let animated frames move |

## Styles

A resource pack, or a mod, puts styles in `assets/<namespace>/tooltip_styles/<name>.json`. F3+T
reloads them. A file with the id of another replaces it; `slop_tooltips:minimal` is the one for
everything that nothing else matches. A broken file is skipped with one line in the log, and its
items look minimal.

```json
{
  "background": ["#fc0b0a0e", "#fc121015"],
  "border": ["#ff6a666e", "#ff38353c"],
  "accent": "#4fc4d8",
  "divider": "#ff6a666e",
  "item_picture": true,
  "frame": { "art": { "texture": "mypack:textures/tooltip/frame.png" } },
  "crest": { "art": { "texture": "mypack:textures/tooltip/crest.png" },
             "width": 40, "height": 13, "rise": 9 },
  "match": { "rarities": ["rare"] }
}
```

Only `background` and `border` are required. Colors are `#rrggbb` or `#aarrggbb`, top then bottom.

| Field | Meaning |
|---|---|
| `frame` | A sheet of 3 by 3 square cells: corners, edges that repeat, an unused middle. `cell` (16) is their size and `overhang` (8) how far they start outside the box. |
| `crest`, `foot` | A picture in the middle of the top or bottom edge. `rise` is how far it reaches past the box. |
| `art` | `texture`, and optionally `accent_texture`, gray and tinted with `accent`. For animation, `frames` pictures under each other, each shown `frame_ticks` (4) ticks. |
| `match` | `items`, `tags`, `rarities` (vanilla's), `mods` (namespaces) and `priority`. |

An item's style is the one a mod chose for the stack; else one naming the item, then one of its
tags, its rarity, its mod, and last `minimal`. Between equals the higher `priority` wins.

Keep ornaments out of the text: a corner cell may use its first 11 pixels from the outer edges.

## For other mods

`io.github.virtuouz.slop.tooltips.api.TooltipDetails` marks lines as details:

```java
lines.add(Component.literal("Flame Edge"));
int details = lines.size();
lines.add(Component.literal(" Burns for 3 seconds"));
TooltipDetails.markFrom(lines, details);
```

The mark is only style data, so item search and other mods still see every line. To keep Slop
Tooltips optional, put the calls in a class of their own and use it only if
`FabricLoader.getInstance().isModLoaded("slop_tooltips")`.

`client.api.TooltipStyles` is for client code: `register` adds a style from JSON, `choose` picks the
style of single stacks, `exists` tells it whether a style was loaded, and `addParts` adds drawn parts below an item's text.

### Groups

With Core 0.84.0 or later, Tooltips registers the renderer for `TooltipLines` through
Core’s `slop_core:gear_tooltips` entrypoint. Both mods still work independently.

An item opts in when a mod adds a grouped line. The name stays first, then rarity and
attributes. A little space separates the groups. Shift shows descriptions under their
titles. When one column is too tall, the list can break between groups into two columns.
A stack's `minecraft:lore` comes last, even with Shift up. An ordinary tooltip keeps its
old layout.

Use `io.github.virtuouz.slop.tooltips.api.TooltipGroup` in an item tooltip callback.
For a new group, supply a unique ID, its order and an optional 9 by 9 texture.
Here a rune goes between gems and enchantments.

```java
static final TooltipGroup RUNES = new TooltipGroup(
        ResourceLocation.parse("example:runes"), 45,
        Optional.of(ResourceLocation.parse("example:textures/rune.png")));

lines.add(RUNES.line(title, 0, false));
lines.add(RUNES.line(description, 0, true));
```

Add the returned components directly. The second argument orders lines within the
group. Ties keep their original order. The last argument makes a line small print.
Groups with the same order sort by ID. Built in are `RARITY` (0), `STATS` (10),
`PARTS` (20), `EFFECT` (30), `GEM` (40), `ENCHANTMENT` (50), `ABILITY` (60),
`SET` (70), `TRIM` (80) and `FLAVOR` (last). The six symbols are drawn by
`node mods/tooltips/art/symbols.mjs`.
