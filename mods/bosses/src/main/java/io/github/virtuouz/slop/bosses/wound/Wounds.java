package io.github.virtuouz.slop.bosses.wound;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.AttackEffects;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Wounds: tears into another time, out of which a fist strikes. Any boss can use one. What hurts is
 * the attack's work, see {@link WoundAttack}; here they are only opened and shown.
 */
public final class Wounds {
    /** The kind of effect that draws one. */
    public static final ResourceLocation KIND = SlopBosses.id("wound");

    /** The skins of the fist, by the name of its pictures: one for each of Celophane's forms. */
    public static final String PORCELAIN = "porcelain";

    public static final String NIGHT = "night";
    public static final String GALAXY = "galaxy";
    public static final Set<String> SKINS = Set.of(PORCELAIN, NIGHT, GALAXY);

    /** One of them, by its name. */
    public static final Codec<String> SKIN =
            Codec.STRING.validate(name ->
                    SKINS.contains(name)
                            ? DataResult.success(name)
                            : DataResult.error(() -> "There is no skin " + name));

    /** In a map of skins: the one for every form that isn't named. */
    public static final String USUAL = "usual";

    /** A skin for each of a boss's forms, by their names. */
    public static final Codec<Map<String, String>> SKINS_BY_FORM =
            Codec.unboundedMap(Codec.STRING, SKIN);

    /**
     * The stage from which the fist goes home and the Wound closes. Before that the stage is how
     * many hits a hand has taken.
     */
    public static final int LETS_GO = 1000;

    private static Map<ResourceLocation, WoundLook> looks = Map.of();

    private Wounds() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new WoundLoader());
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> WoundCommand.register(dispatcher));
    }

    static void loaded(Map<ResourceLocation, WoundLook> read) {
        looks = read;
    }

    public static Set<ResourceLocation> names() {
        return looks.keySet().stream()
                .filter(name -> look(name).isPresent())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public static Optional<WoundLook> look(ResourceLocation name) {
        return Optional.ofNullable(looks.get(name)).filter(look -> !needsCast(look));
    }

    private static boolean needsCast(WoundLook look) {
        return look.fist().opens() || look.flat() && look.fist().size() > 0;
    }

    /** The hands that open can only be shown with the hole they hold. */
    public static Optional<WoundLook> castingHand(ResourceLocation name) {
        return Optional.ofNullable(looks.get(name))
                .filter(look -> look.flat() && look.fist().opens() && look.fist().size() > 0);
    }

    /**
     * How one opens, beside how it looks.
     *
     * @param yaw which way the fist strikes, in degrees; the Wound hangs on the other side
     * @param skin of the fist
     * @param left whether it is the left one
     * @param stays how long the fist stays after it has struck, in ticks
     * @param needed how many hits bring its hand down, 0 if that isn't how it ends
     * @param seed of its jagged edge
     */
    public record Spot(float yaw, String skin, boolean left, int stays, int needed, int seed) {}

    /**
     * Opens one, which strikes after its warning and closes by itself.
     *
     * @param boss whose it is, or null for one that only shows itself
     * @param ground the place it strikes
     */
    public static AttackEffect open(
            ServerLevel level, @Nullable Boss boss, WoundLook look, Vec3 ground, Spot spot) {
        return open(level, boss, look, ground, spot, null);
    }

    static AttackEffect open(
            ServerLevel level,
            @Nullable Boss boss,
            WoundLook look,
            Vec3 ground,
            Spot spot,
            @Nullable Vec3 focus) {
        if (needsCast(look) != (focus != null)) {
            throw new IllegalArgumentException("An open hand needs its casting point");
        }
        CompoundTag shape = new CompoundTag();
        if (focus != null) {
            shape.putDouble("x", focus.x);
            shape.putDouble("y", focus.y);
            shape.putDouble("z", focus.z);
        }
        shape.put("look", WoundLook.CODEC.encodeStart(NbtOps.INSTANCE, look).getOrThrow());
        shape.putFloat("yaw", spot.yaw);
        shape.putString("skin", spot.skin);
        shape.putBoolean("left", spot.left);
        shape.putInt("stays", spot.stays);
        shape.putInt("needed", spot.needed);
        shape.putInt("seed", spot.seed);
        int life = look.warnTicks() + spot.stays + look.endTicks();
        return AttackEffects.show(level, boss, KIND, ground, life, shape).outlivesItsBoss();
    }

    /** The skin that goes with the form a boss has now. */
    public static String skinOf(Boss boss, Map<String, String> skins) {
        return skinOf(boss.form(), skins);
    }

    static String skinOf(String form, Map<String, String> skins) {
        String usual = skins.getOrDefault(USUAL, PORCELAIN);
        return form.isEmpty() ? usual : skins.getOrDefault(form, usual);
    }

    /** The fist goes home and the Wound closes, now. One that has not struck yet never will. */
    public static void letGo(AttackEffect wound) {
        if (wound.stage() < LETS_GO && !wound.isRemoved()) {
            WoundLook look = lookOf(wound.shape());
            if (look.fist().opens()) {
                CompoundTag shape = wound.shape().copy();
                shape.putInt("lastHits", wound.stage());
                wound.reshape(shape);
            }
            wound.breakUp(LETS_GO, look.endTicks());
        }
    }

    /** What {@link #open} was given. */
    public static WoundLook lookOf(CompoundTag shape) {
        return WoundLook.CODEC.parse(NbtOps.INSTANCE, shape.get("look")).getOrThrow();
    }
}
