<!-- Website design for #641 -->
# SLOP — Website & Wiki Design Architecture

**Status** — Design proposal, prior to implementation  
**Reference** — [Existing SLOP wiki](https://virtuouz.github.io/slop/)

The homepage should make people want to play the mod. The boss pages should make them want to encounter its creatures. The wiki should help them survive those encounters.

Give SLOP the visual identity of a dark fantasy RPG. Make the contrast between elaborate, painterly splash art and authentic Minecraft models a recognizable feature of the website.

Every major encounter has three layers.

- **The Stage** establishes the fantasy through illustration, atmosphere, typography and motion.
- **The Dossier** explains the encounter with scannable stats, progression, tactics and drops.
- **The Observatory** lets players inspect actual game assets and study attacks in motion.

## 1. Understanding the existing wiki

The inventory below reflects the wiki at the time of the design review. During development, generate counts, stats and availability from the project so the site stays current.

| Existing content | Design opportunity |
|---|---|
| [6 individual story bosses](https://virtuouz.github.io/slop/bosses/) | Bespoke cinematic experiences |
| [7 mob families](https://virtuouz.github.io/slop/mobs/) | Distinct visual identities |
| 42 tiered mobs | Interactive evolution explorers |
| 14 tiered bosses within those families | Family-themed boss experiences |
| Interactive 3D models | Dedicated model inspection |
| Individual attack animations | Interactive combat guides |
| [Randomized equipment](https://virtuouz.github.io/slop/gear/) | Equipment and build explorers |
| [Boss prerequisites](https://virtuouz.github.io/slop/order/) | Interactive progression map |
| [Multiple independent mods](https://virtuouz.github.io/slop/mods/) | Modular installation guides |
| [GitHub issue integration](https://virtuouz.github.io/slop/progress/) | Living development roadmap |
| Hidden encounters | Spoiler-aware discovery |
| Generated wiki content | Automated publishing pipeline |

[Aveline](https://virtuouz.github.io/slop/bosses/aveline/) alone has 39 attack animation links. Other bosses have a handful, and some still await combat implementation. The same template should handle all three situations gracefully.

### What to preserve

- Automatically generated mechanical information and individual development statuses.
- Interactive game models, animation controls and player scale comparisons.
- The understated, ominous writing style.
- Spoiler protection and direct links between related entities.
- Clear distinctions between implemented features, planned content and encounters available through normal play.

## 2. Creative direction

### The Forbidden Bestiary

Imagine an illustrated bestiary documenting a world that grows increasingly hostile and incomprehensible. The website itself should feel like an artifact from that world.

| Reference | What to borrow |
|---|---|
| League of Legends | Character presentation and splash art |
| Elden Ring | Environmental storytelling and restraint |
| Diablo IV | Materials, darkness and ornamental interface details |
| Path of Exile | Mechanical depth and interconnected systems |
| Hunt: Showdown | Distressed typography and unsettling atmosphere |
| Monster Hunter | Creature documentation and combat information |
| Minecraft | Pixel geometry, authentic models and item artwork |

### Global visual identity

| Element | Direction |
|---|---|
| Background | Charcoal, volcanic black, aged ink |
| Primary text | Warm bone white |
| Accents | Tarnished gold and dried blood red |
| Ornamentation | Etched metal, engraved illustrations, fractured stone |
| Typography | Monumental serif headings and highly legible body copy |
| Iconography | Custom engraved SVG symbols |
| Texture | Subtle paper grain, soot, scratches and imperfections |
| Geometry | Angular, architectural, occasionally asymmetric |

### Proposed base palette

| Color | Hex |
|---|---|
| Abyss | `#08090B` |
| Charcoal | `#111316` |
| Iron | `#222429` |
| Weathered bone | `#E4DDCB` |
| Tarnished gold | `#B99B60` |
| Dried blood | `#862E2B` |
| Ash | `#96938D` |

Boss themes can override these colors while preserving text contrast and the meaning of interface controls.

### Typography candidates

- **Cinzel Decorative** for select monumental titles.
- **Cormorant Garamond** for narrative headings and quotations.
- **Source Sans 3** for documentation and interface text.
- **IBM Plex Mono** for numbers, commands and technical information.

Create a custom SLOP wordmark. The name’s irreverence is part of its appeal. Present it with the same gravity as the cosmic horrors and fallen angels around it.

## 3. Information architecture

**Global navigation** — SLOP · Bestiary · Armory · World · Guide · Development · Search · Get Started

```mermaid
flowchart TD
    A[SLOP] --> B[Bestiary]
    A --> C[Armory]
    A --> D[World]
    A --> E[Guide]
    A --> F[Development]
    B --> B1[Story Bosses]
    B --> B2[Mob Families]
    B --> B3[Great Horrors]
    B --> B4[Size Comparison]
    C --> C1[Weapons]
    C --> C2[Armor]
    C --> C3[Gems]
    C --> C4[Items and Trophies]
    D --> D1[Biomes and Places]
    D --> D2[Events]
    D --> D3[Boss Progression]
    E --> E1[Getting Started]
    E --> E2[Combat and Loot]
    E --> E3[Mods and Installation]
    E --> E4[Technical Reference]
    F --> F1[Roadmap]
    F --> F2[Changelog]
```

Use transparent navigation over cinematic scenes. As the visitor scrolls, transition to a compact, opaque bar. Illustrated mega menus feature artwork, quick links and recently viewed entities. Keep search accessible throughout the site, including via `Ctrl + K`.

## 4. Homepage

The homepage opens like an interactive game announcement trailer and becomes an encyclopedia as visitors scroll.

### 01 — The opening scene

Fill the viewport with a featured boss, starting with Aveline’s existing splash illustration. Place the wordmark and two actions in the foreground.

> **SLOP**
>
> *The world grows teeth.*
>
> A collection of dark fantasy mods for Minecraft.
>
> **Explore the Bestiary** · **Getting Started**

Use full-bleed artwork, independently moving atmospheric layers, drifting ash, subtle lighting changes and foreground silhouettes. Reveal the engraved wordmark and include a small Minecraft version, development status and ornamental scroll indicator.

As more art becomes available, let visitors select a featured boss manually. Change the lighting, atmosphere, particles and ornamentation with each selection. Keep the scene stable while someone reads.

### 02 — The familiar becomes unrecognizable

> **You know these creatures.**  
> **You haven’t seen what they become.**

Make this the site’s signature interaction. An actual 3D model occupies most of the viewport, beginning with the Creeper family.

| Leather | Gold | Iron | Diamond | Netherite | Nether Star |
|---|---|---|---|---|---|
| Charred Creeper | Hollow Creeper | Cinder Husk | Furnace Abomination | Bloodfire Behemoth | World-Ender |

As visitors advance through tiers, change the model, intensify the environment, adjust the camera and reveal new abilities. Keep a Minecraft player visible for scale. The tier selector becomes increasingly ornate. Let visitors switch families and repeat the sequence.

### 03 — The story bosses

> **Some horrors have names.**

Arrange portrait crops like monumental cathedral windows. Give each portrait its own artwork, crest, name, title, environmental animation, color treatment and encounter status.

On hover or keyboard focus, expand the portrait, let its neighbors recede and change the surrounding atmosphere. Selecting it carries the illustration into the boss page. Provide equivalent touch controls. Keep hidden bosses obscured until deliberately revealed.

### 04 — The combat experience

Present wide gameplay clips with precise explanations. Let visitors select dodging, attack telegraphs, boss phases, weak states, multiplayer encounters and equipment interactions. Frame the section like an in-game tutorial.

### 05 — The armory

> **Power comes at a cost.**

Display a rotating weapon or armor piece in a dark, illuminated workshop. Visitors inspect materials, rarity, modifiers, gem sockets, effects and tradeoffs. A future equipment simulator could use the mod’s actual rules.

### 06 — A world of its own

Explore biomes, generated places, events and their associated mods through landscape imagery and short gameplay loops. Let visitors opt into environmental audio.

### 07 — Development

> **The world is still taking shape.**

Curate recently completed features, active development, upcoming encounters and new footage from the project’s issue tracking. Link to the complete roadmap.

### 08 — Final invitation

Close with a quieter scene, installation information, project links and release availability. Before releases are available, direct visitors to documentation and development progress.

## 5. Boss page architecture

Give each story boss the creative scope of a miniature promotional site. Keep the information structure predictable across encounters.

### Layer I — The Stage

Use roughly 85–100% of the viewport on a first visit. For Aveline, let the scythe frame the composition. Embers cross the foreground, torn banners extend beyond the illustration and fragments of pale armor shape the interface.

> CHAMPION OF THE ASHEN THRONE
>
> **AVELINE**
>
> *Aveline was champion of a throne that burned.*
>
> **Study the Fight** · **Inspect Model**

1. Show the artwork faintly against near-black.
2. Trace the broken circlet in glowing metal.
3. Reveal the title through drifting ash.
4. Bring the artwork to full illumination.
5. Settle the remaining interface into position.

Keep the sequence brief and interruptible. Navigation and **Jump to stats** work immediately.

### Layer II — The Dossier

Transition into a dark, quiet reading surface through a custom illustrated divider. Aveline’s divider could resemble a broken sword, torn banner or fragmented armor.

#### Aveline quick reference

| Attribute | Value |
|---|---:|
| Health | 600 solo |
| Armor | 8 |
| Height | 5.5 blocks |
| Experience | 500 |
| Phase transitions | 66% / 33% |
| Weak state duration | 6 seconds |
| Weak state damage | 1.5× |
| Development | In work |
| Natural encounter | Unavailable at review |

#### Sticky encounter navigation

**Overview · Fight · Attacks · 3D Model · Loot · Progression · Lore**

Show this navigation as the visitor leaves the opening scene. Separate encounter requirements, current behavior, natural spawning and testing access. For example, Aveline’s intended progression requires great horrors from three distinct families. At review, only a spawn egg or operator command could summon her.

### Layer III — The Observatory

Give the existing model viewer a dedicated, immersive environment. Aveline stands in a burned throne room. Celophane hangs in an almost empty starfield. Preserve the models’ pixel geometry.

| Control | Purpose |
|---|---|
| Rotate and zoom | Inspect details |
| Animation selector | View individual movements |
| Playback speed | Study telegraphs |
| Timeline scrubbing | Inspect specific moments where supported |
| Player comparison | Understand scale |
| Phase selector | Inspect transformations |
| Related models | View summons, companions and alternate forms |
| Lighting presets | Examine model details |
| Fullscreen | Inspect without surrounding content |
| Screenshot | Capture a pose |

For Morwenna, show illustrated thumbnails for her pool, drowned hand and accompanying nuns.

#### Art to Model

Place an **Illustration / In-game Model / Gameplay** control on the Stage. Transition through atmospheric effects from the painting to the actual model in a similarly composed pose. Offer gameplay when footage exists.

## 6. Interactive combat documentation

### Phase explorer

Use a boss health bar as a phase selector. Give each phase a readable label and keyboard-accessible control.

| Aveline phase | Health | Encounter theme |
|---|---|---|
| I | 100–66% | Scythe combat |
| II | 66–33% | Uncontrolled claw |
| III | Below 33% | Flight and autonomous scythe |

Phase selection updates the model or footage, attacks, strategy, environmental effects and warnings. Let Aveline’s pristine interface crack in phase II. In phase III, fragments of ornamental armor drift apart.

### Attack library

Pair a searchable attack list with a persistent media viewer. Filter by phase, solo or multiplayer, attack type, weapon and footage availability.

> **Pendulum**  
> Phase III · Solo
>
> The scythe swings beneath Aveline on its tether, once outward and once back.
>
> **What to watch for**  
> Watch for the initial outward swing.
>
> **How to respond**  
> Account for the returning blade before closing the distance.
>
> **Gameplay clip** · **3D animation** · **Slow motion**

Where footage is missing, use the 3D animation as the primary demonstration. Adding a clip should automatically make it available in the viewer.

### Loot tables

Separate shared drops from each player’s bag. The example shows Aveline’s shared drops.

| Drop | Quantity | Chance |
|---|---:|---:|
| Netherite Scrap | 1–2 | Guaranteed |
| Diamond | 2–4 | Guaranteed |
| Enchanted Golden Apple | 1 | 80% |
| Weapon | 1 | 40% with Slop Weapons |

Link each item to its reference page and provide an accessible preview.

## 7. Individual boss art directions

These are proposed visual interpretations of the existing character descriptions.

### Aveline — Fallen royalty

A kingdom burns long after its destruction. Combine ivory, blood red, pale turquoise and amber with fractured enamel, tarnished silver, torn banners, floating armor fragments and drifting embers. Use the broken circlet as her emblem.

**Signature interaction** — Corruption consumes the interface as visitors advance through her phases.

### Morwenna — Religious horror

A forbidden wedding beneath an eclipsed sun. Use obsidian, molten gold and oxblood, cathedral arches, blackened wedding lace, liquid reflections and candlelight. Suspend a black sun behind her title.

**Signature interaction** — The eclipse closes as visitors descend into the encounter, revealing her pool and accompanying figures.

### Celophane — Cosmic dread

Something has outlived the universe around it. Use near-black, cold violet, silver and ultraviolet with distant stars, gravitational distortion and thin astronomical diagrams. Leave enough negative space to feel almost uncomfortable.

**Signature interaction** — Begin at the scale of a Minecraft player. Zoom out until the viewer can grasp her full 43-block height.

### Ondine — Beautiful delirium

Beauty becomes difficult to trust. Combine iridescent violet, pearl and poisonous teal with butterfly-wing structures, concealed eyes, mirrored compositions and subtle chromatic separation.

**Signature interaction** — Decorative eyes follow the pointer. Rotating the model reveals the second mouth behind her.

### Frater 474 — Monastic horror

An order whose members have lost their individuality. Use wax white, charcoal and faded gold, illuminated manuscripts, heavy fabric, repeating religious symbols and light escaping stitched seams.

**Signature interaction** — Shadow Brothers gradually appear behind him as visitors explore the encounter.

### Bula — Fallen divinity

A celestial being carries something that does not belong to him. Use weathered gold, pale sky blue, ivory, broken halos, feathers, suspended debris and sacred geometry. Echo his eight arms in radial compositions.

**Signature interaction** — Let visitors independently inspect the captive spirit inside his globe.

## 8. Tiered mob families

Create seven reusable family themes. Each controls materials, particles, environments, borders and iconography.

| Family | Visual theme | Signature motion |
|---|---|---|
| Creepers | Volcanic furnaces and cracked basalt | Pulsing heat |
| Endermen | Torn space and dimensional fractures | Spatial displacement |
| Evokers | Forbidden rituals and puppet strings | Suspended threads |
| Skeletons | Arcane scholarship and bone | Orbiting inscriptions |
| Spiders | Pale silk and unnatural faces | Tensioned webs |
| Witches | Diseased forests and ritual charms | Swaying lanterns |
| Zombies | Burial grounds and accumulated corpses | Falling soil and debris |

### Escalation by tier

| Tier | Presentation |
|---|---|
| Leather | Minimal ornamentation |
| Gold | Family-specific accents |
| Iron | Stronger environmental details |
| Diamond | Animated atmospheric treatment |
| Netherite | Full boss presentation |
| Nether Star | Maximum family spectacle |

Netherite and Nether Star bosses receive individual splash art while inheriting their family’s design. This lets all 42 creatures share a maintainable page structure.

## 9. Features unique to SLOP

### Interactive size comparison

Expand the existing comparison into a dedicated experience. Visitors can place any combination of creatures side by side, toggle a player for scale, compare tiers, zoom out, read heights in blocks and share the comparison through a URL.

Pairing 5.5-block Aveline with 43-block Celophane makes the difference in scale immediately tangible.

### Interactive boss progression

Visualize the [intended order of encounters](https://virtuouz.github.io/slop/order/). Display current implementation and availability separately. Optionally store defeated bosses locally on the player’s device.

```mermaid
flowchart TD
    A[Great Horrors] --> B[Defeat three distinct families]
    B --> C[Aveline]
    B --> D[Ondine]
    C --> E[Both defeated]
    D --> E
    E --> M[Morwenna]
    F[Ender Dragon] --> G[Celophane]
    H[Independent encounters] --> I[Bula]
    H --> J[Frater 474]
```

Either a Netherite or Nether Star boss counts toward the three-family requirement. Count each family once.

### Spoiler preferences

- **Blind** conceals hidden encounters, transformations and major reveals.
- **Guided** shows encounter information while protecting major surprises.
- **Complete** reveals everything.

Apply preferences to search results, thumbnails, progression maps and related content as well as individual pages.

### Field guide mode

Remember a returning player’s preference to collapse cinematic introductions, reduce atmospheric effects, prioritize numbers and open directly into the Dossier. Someone checking a drop during gameplay should reach it immediately.

## 10. Animation system

| Interaction | Proposed animation |
|---|---|
| Page entrance | Themed environmental reveal |
| Navigation | Engraved line drawing |
| Boss selection | Artwork expansion and atmospheric change |
| Boss page transition | Shared artwork transformation |
| Section entrance | Masked reveals and subtle depth |
| Tier changes | Model transition and environmental escalation |
| Phase selection | Health bar movement and transformation |
| Item hover | Controlled illumination |
| Model selection | Camera repositioning |
| Spoiler reveal | Dissolving veil |
| Background | Slow continuous atmospheric movement |

### Motion timing

| Category | Duration |
|---|---:|
| Hover feedback | 100–180 ms |
| Interface transitions | 180–300 ms |
| Component transitions | 300–500 ms |
| Cinematic reveals | 600–1,200 ms |
| Ambient movement | 8–30 seconds |

Respect reduced-motion preferences and provide a global effects toggle. Preserve native scrolling and familiar cursors. Keep text stable and information accessible immediately. Avoid mandatory cinematics, repeated introductions, autoplaying audio and full-screen effects beneath reference tables.

## 11. Media architecture

### Standard asset package per boss

| Asset | Recommended format | Purpose |
|---|---|---|
| Master splash art | High-resolution PNG | Source artwork |
| Desktop hero | AVIF/WebP, 16:9 | Full-width presentation |
| Ultrawide crop | AVIF/WebP, 21:9 | Wide displays |
| Mobile composition | AVIF/WebP, 4:5 or 9:16 | Mobile hero |
| Portrait | AVIF/WebP, 2:3 | Bestiary listings |
| Thumbnail | WebP, 1:1 | Search and navigation |
| Crest | SVG | Identity and navigation |
| Decorative borders | SVG | Page theming |
| Model | Existing game assets | Interactive inspection |
| Gameplay footage | WebM/MP4 | Combat demonstrations |
| Video poster | WebP | Deferred loading |
| Atmospheric layers | Transparent WebP/AVIF | Depth and environmental animation |

### Art direction for future commissions

- Reserve clear areas for typography and preserve identifiable silhouettes.
- Plan separate mobile compositions and accommodate left- and right-aligned layouts.
- Request isolated foreground and background layers where possible.
- Keep all titles and interface text outside the illustration.
- Record focal points for responsive cropping.

### Missing asset strategy

Treat incomplete media as a normal publishing state while the mod is in development.

| Available assets | Presentation |
|---|---|
| Splash art and model | Full cinematic experience |
| Model only | Themed 3D hero |
| Artwork only | Illustrated encounter presentation |
| Animation without gameplay | Interactive animation demonstration |
| Written mechanics only | Illustrated reference documentation |
| Unannounced encounter | Spoiler-protected silhouette |

## 12. Technical architecture

Keep the site fundamentally static and load interactive components independently. Inspect the existing wiki generator before choosing whether to extend it or migrate to Eleventy or Astro. Preserve the existing renderer wherever practical, especially its support for Minecraft-specific animations.

| Technology | Responsibility |
|---|---|
| Eleventy or Astro | Static page generation |
| TypeScript | Interactive systems |
| Tailwind CSS | Layout and utility styling |
| CSS custom properties | Dynamic boss themes |
| GSAP | Complex cinematic sequences |
| CSS animations | Lightweight environmental motion |
| Existing model renderer | Minecraft model presentation |
| Three.js | Additional 3D environments where needed |
| SVG | Borders, emblems, illustrations and masks |
| Pagefind | Static wiki search |
| Sharp | Responsive image generation |
| FFmpeg | Video processing |
| Object storage and CDN | Large media delivery |

### Content pipeline

```mermaid
flowchart TD
    A[Mod source files] --> D[Content extraction]
    B[GitHub issues] --> D
    C[Editorial content] --> E[Content validation]
    D --> E
    F[Artwork and media] --> G[Media processing]
    G --> E
    E --> H[Static site generation]
    H --> I[Wiki pages]
    H --> J[Search index]
    H --> K[Interactive data]
    H --> L[Progression map]
```

The mod supplies authoritative mechanics and numerical values. GitHub issues supply development status. Editorial content supplies narrative, art direction, strategy and presentation. Keep these sources separate so a balance change can flow into every relevant page without manual transcription.

## 13. Boss theme architecture

Separate boss content, visual themes and reusable components. The following illustrative configuration describes Aveline’s presentation. Components consume it alongside generated mechanical data.

```yaml
id: aveline
name: Aveline
title: Champion of the Ashen Throne

theme:
  id: ashen-throne

  colors:
    background: "#100D0E"
    primary: "#E7DDC8"
    accent: "#A63329"
    secondary: "#91C9C6"
    glow: "#FF853C"

  atmosphere:
    particles: embers
    environment: ruined-throne
    transition: ash-dissolve

  ornamentation:
    crest: broken-circlet
    border: fractured-enamel
    divider: torn-banner

  hero:
    alignment: left
    focalPoint: [0.58, 0.35]

media:
  splash: aveline/splash
  portrait: aveline/portrait
  model: aveline/model

features:
  phaseExplorer: true
  attackLibrary: true
  modelViewer: true
```

### Theme inheritance

```mermaid
flowchart TD
    A[Global SLOP theme] --> B[Story boss template]
    A --> C[Mob family template]
    B --> D[Aveline]
    B --> E[Morwenna]
    B --> F[Other story bosses]
    C --> G[Creeper theme]
    C --> H[Enderman theme]
    C --> I[Other families]
    G --> J[Bloodfire Behemoth]
    G --> K["World-Ender"]
```

Allow individual bosses to introduce custom components when mechanics or storytelling warrant them. Morwenna’s eclipse interaction and Celophane’s scale visualization are candidates.

## 14. Performance and mobile experience

A player should be able to check the wiki on a phone during a Minecraft session. Treat these as initial targets to test during prototyping.

| Metric | Target |
|---|---:|
| Initial compressed JavaScript | Under 180 KB excluding deferred viewers |
| Mobile hero artwork | Under 500 KB |
| Desktop hero artwork | Under 1 MB |
| Largest Contentful Paint | Under 2.5 seconds |
| Simultaneously active heavy 3D viewers | 1 |
| Cumulative Layout Shift | Under 0.1 |

### Rendering rules

- Load artwork before decorative effects.
- Initialize expensive viewers on demand and dispose of unused 3D resources.
- Pause offscreen video and animation.
- Use poster images on listing pages.
- Defer gameplay footage until requested or approaching the viewport.
- Scale particle density to device capability.
- Preserve access to documentation without JavaScript.

### Mobile adaptations

Use portrait splash art, compact sticky section navigation, fullscreen model inspection, touch-friendly tier selectors and expandable attack entries. Simplify environmental effects, keep loot tables legible and give search a dedicated overlay.

## 15. Recommended implementation roadmap

Validate the creative and technical direction with a small set of complete pages before expanding to the full wiki.

| Phase | Deliverable |
|---|---|
| 01 — Art direction | Wordmark, typography, palette, ornamentation and motion language |
| 02 — Homepage | Cinematic opening, tier evolution, boss gallery and development section |
| 03 — Aveline | Complete flagship boss experience |
| 04 — Creepers | Family theme, six-tier explorer and two boss presentations |
| 05 — Second story boss | Contrasting identity to validate theme flexibility |
| 06 — Wiki foundation | Search, navigation, gear, items, guides and progression |
| 07 — Content integration | Existing generator, models, issues and media pipeline |
| 08 — Remaining content | Other bosses and families |
| 09 — Polish | Performance, accessibility, mobile and interaction refinement |

### First prototype

1. **Homepage** establishes the brand.
2. **Bestiary** establishes discovery and spoiler-aware browsing.
3. **Aveline** tests cinematic storytelling and detailed combat documentation.
4. **Creeper family** demonstrates tier progression.
5. **Celophane** tests how far the art direction can change within one design system.

Aveline is intimate, tragic and fiery. Celophane is cosmic, enormous and cold. The design system succeeds when each feels unmistakably individual and a visitor can find the same information just as easily on either page.
