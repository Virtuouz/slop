# Iron Sickle

Run `python3 mods/combat/art/trial/sickle/install_sickle.py` at the project root. Each world file holds one playable drawing sampled four times per tick. Edit the hit windows in moves.json. Installation uses the shared clip and path importer, then links the short pass, low finish and arrival routes.

The first three ordinary cuts scale by 1.27. Two discarded early taps break a link and leave a flat 0.80 glancing cut. On a full hook, an enemy beside the aimed body takes 12% damage. A lone enemy still takes the full hit. The high finish remains available against bosses. The timed return after a dash starts at the tear and pays 2.40 on an ordinary target.

Slot one requires a kill within the last 100 ticks. A new kill refreshes one charge. Aim at a living enemy within seven blocks. Empty aim keeps the charge. The dive loads for three ticks, travels for five and sweeps at 7.5–8.5. The game turns the drawn lateral movement into a forward stride and checks for gaps along it.
