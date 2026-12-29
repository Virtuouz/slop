color: #5a101c
met: command
issues: 163, 183, 187, 190, 280
under: pool

She rises from her pool in the Nether, an eclipse behind her head. She is slow and solemn, and never walks after anyone.

## dance: Dance of the Flame Pillars
She waves one hand after the other for {seconds} s. Each wave marks a circle for every player, at their place or where they are heading, and a moment later a pillar of black flame stands in it. Leave each circle before the next wave. At the end she raises both hands, and rings of fire spread from her to {rings.reach} blocks away, one after the other, a little faster than you can sprint. The ground turns black before it burns. Walk to the inner border of your ring, wait until the one in front of you has burnt out, then step **inward** onto its ground. Meanwhile she is spent for {recovery_seconds} s, and within {rings.start} blocks of her nothing burns.

## teleport: Into the Pool
animation: sink
If players stay close to her for {close_seconds} s, she sinks into her pool and rises from a second one {min_distance} to {max_distance} blocks away. The pool she left holds and hurts whoever stands in it. Below {bosses.morwenna.phase_health.1%} of her health she opens false pools too: she comes up where her sun does.

## answer: Nowhere to Go
animation: dance_end
If she wants to leave and finds no safe place to rise, she stays and sends out her rings of fire. This time the first one burns at her feet. Step out of it when both her hands go up, and back in as soon as it has burnt out.

## revive: Raising the Fallen
Three nuns kneel at the foot of her gown and cast for her, one at a time. They turn with her and go through her pool with her, and a small bar over each shows her health. A nun who has lain for {nuns.revive_delay_seconds} s is raised again. Morwenna draws her cloak up for {followers.morwenna.revive_seconds} s, and enough damage to her breaks it off.

## nun_ember
animation: cast
Throws a slow ball of fire at one player. Step aside or raise a shield.

## nun_chain
animation: cast
Marks a circle, and drowned hands reach out of it and slow whoever stands inside. Leave the circle.

## nun_veil
animation: cast
Ties a thread of light to Morwenna, and only {nuns.veil_share%} of the damage reaches her. Step into the thread, or kill the nun.

## look_hand: A Drowned Hand
One of the hands that reach out of the dark water around her.

## look_pool: Her Pool
The dark water she stands in, and out of which she rises.

## look_bride: The Bride
An operator can preview her with `/slop_bosses look bride`. The gown ends at her feet. Little black suns circle the hem at the back. In the game a black disc rimmed with fire hangs above her crown. The viewer here shows only the model.

## look_refusal: The Refusal
With `/slop_bosses look refusal` the dead hold the train high and the sun cracks. Both previews have standing and walking poses. Use `/slop_bosses look usual` to see her fight.
