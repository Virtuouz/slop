package io.github.virtuouz.slop.armor.client.shell;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.client.gem.GemPlace;
import io.github.virtuouz.slop.armor.client.gem.GemPlace.Part;
import io.github.virtuouz.slop.armor.client.gem.GemPlaces;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Where gems sit on shells: in front of what stands out there. The two named sets have places of
 * their own here, clear of the eye; every other model says itself where.
 */
public final class ShellGems {
    private static final ResourceLocation BONE = SlopArmor.id("bone_set");
    private static final ResourceLocation RIFT = SlopArmor.id("rift_set");

    private ShellGems() {}

    public static void register() {
        GemPlaces.register(ShellGems::place);
    }

    private static GemPlace place(ItemStack stack, EquipmentSlot slot, int place) {
        if (!(stack.getItem() instanceof ShellArmor item)) {
            return null;
        }
        var registries = ArmorRegistries.current();
        if (registries == null) {
            return null;
        }
        // The places are those of the model, whichever piece has it.
        ResourceLocation shell = Shells.look(registries, ShellArmor.fit(stack));
        int tier = Math.max(1, Armor.tier(stack));
        boolean bone = shell.equals(BONE);
        if (!bone && !shell.equals(RIFT)) {
            return written(stack, item, place);
        }
        return switch (slot) {
            case HEAD -> bone ? skull(tier, place) : hood(tier, place);
            case CHEST -> bone ? ribs(tier, place) : glass(tier, place);
            case LEGS -> hip(tier, place, bone);
            default -> shin(tier, place, bone);
        };
    }

    private static GemPlace written(ItemStack stack, ShellArmor item, int place) {
        ShellModels.Look look = ShellRenderer.look(stack);
        int piece = Shells.PIECES.indexOf(item);
        float[] at = look == null ? null : look.model().gem(piece, place);
        if (at == null) {
            return null;
        }
        return switch (item.getEquipmentSlot()) {
            case HEAD -> new GemPlace(Part.HEAD, at[0], at[1], at[2], 0, 0, 1, false);
            case CHEST -> new GemPlace(Part.BODY, at[0], at[1], at[2], 0, 0, 1, false);
            case LEGS -> small(Part.BODY, at[0], at[1], at[2]);
            default -> small(place == 0 ? Part.RIGHT_LEG : Part.LEFT_LEG, at[0], at[1], at[2]);
        };
    }

    private static GemPlace skull(int tier, int place) {
        if (tier == 5) {
            return place == 0 ? at(Part.HEAD, -9, -7.3F, 0) : at(Part.HEAD, -10.6F, -5.8F, 45);
        }
        return place == 0 ? at(Part.HEAD, -7.6F, -6, 0) : at(Part.HEAD, -9.4F, -5.3F, 45);
    }

    private static GemPlace hood(int tier, int place) {
        float front = tier == 5 ? -5.5F : -6.2F;
        return place == 0 ? at(Part.HEAD, -8.7F, front, 0) : small(Part.HEAD, 0, -10.6F, front);
    }

    /** Below the eye that opens at tier III. */
    private static GemPlace ribs(int tier, int place) {
        float front = tier == 5 ? -5.6F : tier == 4 ? -4.8F : tier == 3 ? -4 : -3.7F;
        return place == 0 ? at(Part.BODY, 7.2F, front, 0) : at(Part.BODY, 10.4F, front, 0);
    }

    private static GemPlace glass(int tier, int place) {
        float front = tier == 5 ? -4.3F : tier > 2 ? -4 : -3.5F;
        return place == 0 ? at(Part.BODY, 5, front, 0) : at(Part.BODY, 9, front, 0);
    }

    private static GemPlace hip(int tier, int place, boolean bone) {
        float front = bone && tier > 3 ? -5.6F : tier > 2 ? -3.8F : -3.5F;
        return small(Part.BODY, place == 0 ? -2.6F : 2.6F, 12.6F, front);
    }

    private static GemPlace shin(int tier, int place, boolean bone) {
        Part leg = place == 0 ? Part.RIGHT_LEG : Part.LEFT_LEG;
        // On the knee, where bone has a cap; else on the shard before the shin.
        float front = bone ? tier == 5 ? -6.1F : tier > 2 ? -5 : -3.5F : tier > 2 ? -4 : -3.6F;
        return small(leg, 0, bone ? 5.8F : 7.4F, front);
    }

    private static GemPlace at(Part part, float y, float z, float tilt) {
        return new GemPlace(part, 0, y, z, tilt, 0, 1, false);
    }

    private static GemPlace small(Part part, float x, float y, float z) {
        return new GemPlace(part, x, y, z, 0, 0, 0.8F, false);
    }
}
