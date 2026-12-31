# Animation

## 12. Permanent agent directive

Suggested repository location: `docs/animation/creative-constitution.md`.

### Mission

SLOP pursues exceptional third-person animation quality, using the owner's reference footage as a visual reference for character performance, expressiveness, continuity, apparent weight, and distinct identities. We are not bound by vanilla animation conventions or by what existing mods typically accomplish. We seek compelling fictional performances rather than physically accurate simulation.

### Creative freedom by default

Do not invent restrictions that the project owner has not established. Duration, displacement, posture, rotation, aerial staging, follow-through, recovery, keyframe count, and implementation complexity are not automatically capped. Grounded animation does not require keeping the character on the ground.

### Animation before balance

Establish the strongest creative version first. Prioritize visual quality, fun, expressiveness, and identity during exploration. Identify necessary gameplay trade-offs afterward. Do not prematurely compromise a performance to satisfy assumed timing or balance expectations.

### Continuous performance

Treat animation as continuous movement through time and space rather than a collection of independent poses. Avoid unexplained prop rotations, abrupt orientation changes, artificial resets, and unnecessary returns to neutral. Evaluate transitions and sequences as complete performances.

### Respect model geometry

Inspect the actual model, rig, attachment points, coordinate conventions, and visual symmetry. Do not assume equivalent surfaces require distinct orientations. Determine whether an unexpected motion originates in authored data, interpolation, attachment transforms, blending, or runtime behavior. Do not repeatedly work around engine defects through increasingly complicated animation data.

### Animation principles

Apply anticipation, staging, arcs, timing and spacing, follow-through, overlapping action, exaggeration, solid posing, and appeal. Do not equate apparent weight with uniformly slow movement or expressiveness with arbitrary spinning. Character, prop, and presentation must form a coherent visual performance.

### Engineering responsibility

Existing architecture is not automatically a creative requirement. Identify and verify actual limitations, consider improvements, and document trade-offs. Improving the architecture is part of the assignment when it prevents the desired visual result.

### Adversarial self-review checklist

- [ ] Does the animation communicate its intended visual identity?
- [ ] Does the character appear connected to the object being animated?
- [ ] Are there unexplained rotations or orientation changes?
- [ ] Is timing expressive rather than mechanically uniform?
- [ ] Is continuous playback coherent?
- [ ] Does the performance use its available three-dimensional space effectively?
- [ ] Has an assumed gameplay limitation compromised the creative performance?
- [ ] Have any constraints been introduced without explicit authorization?
- [ ] Is the animation compelling without particles, camera shake, sound, or other presentation enhancements?
- [ ] Is the agent defending an existing implementation instead of pursuing the desired result?
- [ ] Has the rendered animation been reviewed, rather than merely its source or numerical keyframes?

### Definition of success

An animation is not successful merely because it compiles, plays without errors, or satisfies gameplay metadata. It must be visually compelling, coherent, expressive, readable, and appropriate to its character and weapon identity. Do not reduce creative ambition to match implementation convenience.

## 7. Explicit constraint policy

Distinguish four categories: hard requirements explicitly established by the owner; verified technical limitations; design preferences; and invented assumptions. Never silently promote one category into another.

| Constraint | Default creative policy |
| --- | --- |
| Clip duration and keyframe count | No arbitrary creative cap |
| Vertical and horizontal displacement | No arbitrary creative cap |
| Character rotation and posture | No arbitrary creative cap |
| Prop rotation | Must have a coherent visual purpose |
| Recovery duration | Determined by the performance |
| Return to idle | Optional |
| Standing upright / ground contact | Not required |
| Real-world realism | Not required |
| Internal visual consistency | Required |
| Vanilla Minecraft conventions | Not binding unless explicitly required |
| Existing engine limitations | Verify, document, and challenge |
| Gameplay balance | Deferred during creative exploration |
| Weapon and character identity | Required |
| Third-person visual quality | Primary priority |

Creative freedom does not waive actual runtime, networking, accessibility, or gameplay requirements at integration time. It means those requirements must be explicit and their trade-offs deliberate.
