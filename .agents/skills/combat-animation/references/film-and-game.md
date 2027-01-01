# Films and the game

## Films
- Real speed, 60 pictures a second, at least 1152 x 648, smooth edges. Name it when a part is slowed down.
- **Calm camera:** one gliding path over the whole film, fixed height and lens, no zoom, never fastened to the hips
  or to the enemy. Steady limbs looked jittery because the camera copied every step.
- Two views: from the side, and over the shoulder as the player sees it. Both fighters whole in the picture.
- Fighter, blade and background differ clearly in brightness. Exactly the enemies you meant are in the picture.
- Film time is frame / 3 ticks, sampled from the smooth curves, not rounded.

## From the drawing into the game
A clean drawing is no proof for the game. The same hammer takes that were steady when drawn jerked in play.

- Import the curves as they are. One source of contact times for the drawing and the server.
- Corrections (planting, steering, reaching the target) are decided once per step or blow and run as smooth
  curves. Never solved anew per frame.
- A hit stop holds the whole body at once. Blends start from the present speed.
- Feet keep walking under an attack if the player walks, but the upper body takes part.
- Record the joints the client really draws and run `gate.py` on them. Compare joint by joint with the drawing.
- Reach is won by turning and stepping, never by a larger invisible hit area.
- Test at 0 and at 150 ms delay, standing, walking, turning, against a small and a large enemy, on uneven ground.

## First person
Simple, close to the swings players know, with the timing of the third person. The path of the head may be smooth
while the weapon flips over: spread its turning over the swing. Forearms come from their own side and don't cross.
For a variation tilt the whole swing, then solve the arms anew. Follow through longer than 3 ticks.

## Effects
They follow the real path of the blade, hand or head, never a painted shape, and they change in every frame. First
the move must be good without them.
