package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;

/**
 * Walking faster while eating, drinking or drawing a bow. A player's own game does all of it, as it
 * does vanilla's slowdown.
 *
 * @param speed the part of the usual speed that is left
 */
public record UseWalk(List<Double> speed) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("walk_while_using");
    static final MapCodec<UseWalk> CODEC =
            TrimRules.steps("speed", 0, 1).fieldOf("speed").xmap(UseWalk::new, UseWalk::speed);

    private static final Set<UseAnim> USES =
            Set.of(UseAnim.EAT, UseAnim.DRINK, UseAnim.BOW, UseAnim.CROSSBOW);

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(speed, step) + "%");
    }

    /**
     * @param usual the part of the speed the game leaves
     */
    public static float speed(Player player, float usual) {
        if (!USES.contains(player.getUseItem().getUseAnimation())) {
            return usual;
        }
        return Trims.rule(player, UseWalk.class)
                .map(walk -> Math.max(usual, walk.rule().speed.get(walk.step() - 1).floatValue()))
                .orElse(usual);
    }
}
