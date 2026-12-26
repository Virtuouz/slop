package io.github.virtuouz.slop.bosses.client.beast;

import io.github.virtuouz.slop.bosses.beast.BeastAttacks;
import io.github.virtuouz.slop.bosses.client.attack.AttackEffectRenderer;

/** What the attacks of the eclipse's beast look like. */
public final class BeastPainters {
    private BeastPainters() {}

    public static void register() {
        AttackEffectRenderer.register(BeastAttacks.SLASH, SlashPainter::paint);
        AttackEffectRenderer.register(BeastAttacks.POOL, PoolPainter::paint);
        AttackEffectRenderer.register(BeastAttacks.PORTAL, PortalPainter::paint);
        AttackEffectRenderer.register(BeastAttacks.VOLLEY, VolleyPainter::paint);
    }
}
