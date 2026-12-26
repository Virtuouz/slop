color: #5a101c
met: command
issues: 163, 183, 187, 190, 280
under: pool

She rises from her pool in the Nether, an eclipse behind her head. She is slow and solemn, and never walks after anyone.

## dance: Dance of the Flame Pillars
She waves one hand after the other for {seconds} s. Each wave marks a circle on the ground, and a moment later a pillar of black flame stands in it. Leave each circle before the next wave. At the end a ring of pillars rises around her, and she is spent for {recovery_seconds} s.

## teleport: Into the Pool
animation: sink
If players stay close to her for {close_seconds} s, she sinks into her pool and rises from a second one {min_distance} to {max_distance} blocks away. The pool she left holds and hurts whoever stands in it. Below {bosses.morwenna.phase_health.1%} of her health she opens false pools too: she comes up where her sun does.

## answer: Nowhere to Go
animation: dance_end
If she wants to leave and finds no safe place to rise, she stays. A pillar rises at her feet and two rings of them close around her, so step away when both her hands go up.

## revive: Raising the Fallen
Three nuns kneel at the foot of her gown and cast for her, one at a time. A nun who has lain for {nuns.revive_delay_seconds} s is raised again. Morwenna draws her cloak up for {followers.morwenna.revive_seconds} s, and enough damage to her breaks it off.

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
