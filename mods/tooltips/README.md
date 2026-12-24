# Slop Tooltips

Readable tooltips for Minecraft 1.21.1 with Fabric. It is for the client only, so it works on any
server, and it needs Fabric API and nothing else: no Slop core and none of the other Slop mods.

- **Wrapping.** A line wider than 45% of the window (but never under 170 pixels) breaks at spaces.
  Colors and formatting stay, and indented lines stay indented.
- **On the screen.** The tooltip and its frame stay inside the window.
- **Scrolling.** A tooltip taller than the window keeps its name at the top, and the mouse wheel
  moves through the rest. The wheel does this only while such a tooltip shows.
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
