# Unreleased

- Simplify the book sigils. Smaller traces keep their color and a shaky stroke can still earn Rough. Trace to the ring or draw at your own size and let go of Use. Start Corpse Candle or The Long Look at any corner and follow the same direction.

- Lower the prototype wand’s default bolt damage from 4 to 2.5. Crafted wands and sigil strengths stay the same. Existing servers keep their saved value. To adopt the new default, set `bolt.damage` to `2.5` in `config/slop_magic.json` and run `/slop reload`.
- Clarify spell effects, sigil feedback, wand and staff controls, workbench prompts and the message for missing mods.
- Casting gear uses the numbered weapon abilities. A keyed effect takes 2 before Left-Behind Shade on 3. Requires Slop Core 0.92.0.

- Craft and swap four ornaments on wands and two-handed staffs. Copy one page onto a staff and charge it with Use. The original wand keeps its bolt and stones.

- Slop Tooltips marks the wand controls with the ability symbol.
- Set Left-Behind Shade on a spell book or the prototype wand at the weapon workbench. Both start at Epic. Existing books keep their pages. Requires Slop Core 0.77.0.

- The book uses the choices of Slop Core 0.56.0. G still goes to the next spell. New: J goes back, Left Alt with
  the mouse wheel goes both ways, and K puts the pages in order outside of fights. The chosen spell is
  remembered when you leave or die. If you had changed the key for the next spell, set it again
  under Slop Choices.

- Find Second Mouth, Corpse Candle, Rain of Teeth and The Long Look in dungeon and stronghold library chests.
  Each has its own sigil. Existing books keep their pages.
- Rain of Teeth stays in the hand where there is a roof, and its circle turns gray. Mods can do the same with
  `SpellAction.obstacle`.
- A friend can burst your candle. Take cover from falling teeth or roll to end a stare.
- Added `bite`, `candle` and `beam` actions, an open-sky check for areas and four new spell looks.
  A queued spell can no longer come with you to another dimension.

- Long Nail flies and sticks, Shed Skin folds up, Forked Tongue lashes from the wand, Bone Fence cracks
  with each blow and Many Hands reaches up to grip feet. Colors show the kind of spell and the bindings
  show whose it is. Fewer particles and Hide Lightning Flashes simplify the shapes.
- Each spell can choose a pixel texture. The split hide has holes you can see through, the tongue
  ripples out of a gold ring, and stained bone, knuckles and iron show wear.
- Data packs can choose painters and mods can register new ones. Update server and clients together
  for the new spell messages. Existing spell files, books and settings still work.
- Long Nail sticks for a moment in bosses and others it can't throw, and in whoever it kills.

- Spells are data files made of actions that can be combined, for books, staffs and commands alike. Other mods can
  add actions. See the README.
- Five spells: Long Nail, Shed Skin, Forked Tongue, Bone Fence and Many Hands. Gust, Ember Lance and Ward are gone.
  Books that held them stay as they are and show no page for them.
- Cooldowns are saved, so a restart doesn't end them any more.
- Going down (Slop Downed) or being possessed ends a sigil or a spell in the hand.
- The server keeps the time of a trace itself. A changed game can't have its spell sooner than it says it drew it.
- `/slopmagic cast` and `/slopmagic rest`.
- A first prototype: a wand that shoots, and a book whose spells are cast by tracing their sigils with the mouse.
