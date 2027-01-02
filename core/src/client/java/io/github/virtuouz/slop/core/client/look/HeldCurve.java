package io.github.virtuouz.slop.core.client.look;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Optional held mesh deformation in raw model units. Resolve per wearer, never cache on the item.
 */
public interface HeldCurve {
    float[] seams();

    Vector3f map(Vector3f point);

    final class Registry {
        private Registry() {}

        private static final Map<Item, Function<LivingEntity, HeldCurve>> providers =
                new HashMap<>();

        public static void register(Item item, Function<LivingEntity, HeldCurve> provider) {
            providers.put(item, provider);
        }

        public static HeldCurve resolve(ItemStack stack, LivingEntity wearer) {
            var fn = providers.get(stack.getItem());
            return fn == null || wearer == null ? null : fn.apply(wearer);
        }
    }
}
