title: The shared workbench
state: done
issues: 298

A bench is where players change their gear: a new handle, another gem. The core has the bench, and each mod says what it can do there. So either bench takes the gear of all mods that are installed.

{{diagram workbench}}

### A tab
Each thing that can be changed is a **tab**, which a mod registers while the game starts. This is how Slop Armor adds its gems:

{{example mods/armor/src/main/java/io/github/virtuouz/slop/armor/impl/ArmorWorkbench.java from Benches.register(GEM_TAB, new ArmorGemTab())}}

For gems, extend `GemTab` and say which gems a piece has, how many slots, and how they are written. The core does the rest. The whole tab of Slop Armor:

{{example mods/armor/src/main/java/io/github/virtuouz/slop/armor/impl/ArmorGemTab.java from class ArmorGemTab}}

For anything else, implement `BenchTab`. It lists its rows, and for each row it makes an offer: a changed copy of the item, what it costs and what breaks, or the reason why not.

### What the core takes care of
- The preview and the change come from the same offer, so players get what they saw.
- The server works everything out again itself. The player's game only says which row it wants.
- `changes()` names what a tab may change on an item. An offer that changes more, or costs more than there is, is refused, and the log names the tab.
- Two players at one bench have slots of their own. Nothing is lost when the screen closes or the bench is gone.

### A bench of your own
Your mod can add a block with its own look. The core brings the block's behavior and the screen. It has no bench itself, so without such a mod there is none.
