# Knight shield study at e580b1b13

BlockingMixin removes the five-tick delay and leaves item wear and axe disables in
vanilla. Blocks times the raise on the server. Default shield coverage is 180°.
A fresh raise after ten ticks down gets seven ticks of perfect protection.
The first eligible catch signals perfect block and adds 15 stagger. Boss damage
needs the perfect_blockable tag. GuardReply waits for the protection group,
checks both hands again and runs a short automatic response. PlayerStrikes.shove
spends its push budget, respects immovable targets and can interrupt without damage.
The response temporarily uncovers the defender.

An ordinary shield catch pays half the capped base plus prevented damage cost,
scaled by armor weight and limited to remaining stamina. Weapon guards can leak
and break instead. StaminaPool regenerates after a delay from the last spend.
Repeated hits from one attacker normally count once per ten ticks.

## Trial order and risks

1. Give ordinary mobs a timed OPEN alongside the existing stagger interrupt.
   Keep boss bars separate and remember bashes per victim across attackers.
2. Scale local use-item movement for bracing. Check diagonal speed and corrections.
3. Replace the automatic shield response for the trial pair. Sample direction
   before impact, preserve server timing and avoid doubling vanilla arrow rebound.
4. Route attack during use to shield contacts. Check equipment, cooldown, allies,
   walls and repeated advance contacts without lowering guard.
5. Spend a short server-earned counter before dispatching a shield attack.
   Keep weapon choices in data. Check late presses, hand changes and release.

Latency can shift a raise across the perfect boundary. Compare local press and
feedback with the server decision. Keep other equipment and default play unchanged.
