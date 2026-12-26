package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She sinks into her pool, is gone for a moment and rises elsewhere; late in the fight among false
 * pools. Then she is free for something else, while the pool she left goes on.
 *
 * <p>While she sinks, a weak state breaks it off. Once she is on her way nothing but her death
 * does, and after a restart she still rises.
 */
final class TeleportAttack extends Attack<TeleportAttack.Numbers> {
    /**
     * Distances are in blocks.
     *
     * @param minDistance she rises at least this far from the nearest player
     * @param maxDistance and at most this far
     * @param arenaRadius and no farther than this from her place
     * @param poolSeconds how long the pool she left stays dangerous
     * @param poolRadius how far its hands reach
     * @param poolDamage what they do to whoever they hold, each second
     * @param decoys further pools that open with the true one, late in the fight
     */
    record Numbers(
            double downSeconds,
            double goneSeconds,
            double upSeconds,
            double minDistance,
            double maxDistance,
            double arenaRadius,
            double poolSeconds,
            double poolRadius,
            double poolDamage,
            int decoys) {
        private static final Numbers USUAL = new Numbers(0.8, 0.6, 1, 10, 16, 24, 4, 3, 2, 2);

        static final Codec<Numbers> CODEC = codec(USUAL);

        private static Codec<Numbers> codec(Numbers d) {
            Codec<Double> seconds = Codec.doubleRange(0, 600);
            Codec<Double> distance = Codec.doubleRange(0, 128);
            return RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("down_seconds", seconds, d.downSeconds)
                                            .forGetter(Numbers::downSeconds),
                                    Settings.setting("gone_seconds", seconds, d.goneSeconds)
                                            .forGetter(Numbers::goneSeconds),
                                    Settings.setting("up_seconds", seconds, d.upSeconds)
                                            .forGetter(Numbers::upSeconds),
                                    Settings.setting("min_distance", distance, d.minDistance)
                                            .forGetter(Numbers::minDistance),
                                    Settings.setting("max_distance", distance, d.maxDistance)
                                            .forGetter(Numbers::maxDistance),
                                    Settings.setting("arena_radius", distance, d.arenaRadius)
                                            .forGetter(Numbers::arenaRadius),
                                    Settings.setting("pool_seconds", seconds, d.poolSeconds)
                                            .forGetter(Numbers::poolSeconds),
                                    Settings.setting("pool_radius", distance, d.poolRadius)
                                            .forGetter(Numbers::poolRadius),
                                    Settings.setting(
                                                    "pool_damage",
                                                    Codec.doubleRange(0, 1000),
                                                    d.poolDamage)
                                            .forGetter(Numbers::poolDamage),
                                    Settings.setting("decoys", Codec.intRange(0, 8), d.decoys)
                                            .forGetter(Numbers::decoys))
                            .apply(i, Numbers::new));
        }
    }

    // Between her and where she was aimed for, or from a decoy to her, at least this.
    private static final double APART = 5;
    // Between the several pools late in the fight: far enough that they don't run into each other.
    private static final double POOLS_APART = 8;

    private final MorwennaBehavior hers;
    // Until she has risen. After that only what she left behind goes on.
    private boolean moving;
    private Vec3 to = Vec3.ZERO;
    // How large her pool can be there.
    private float toShare = 1;
    @Nullable private LeftPool pool;
    private final List<BossProp> decoys = new ArrayList<>();
    // The tick in which the decoys are gone.
    private int decoysEnd;

    TeleportAttack(Start<Numbers> start) {
        super(start);
        hers = MorwennaAttacks.of(boss);
    }

    static int inTicks(double seconds) {
        return ticks(seconds);
    }

    @Override
    protected boolean begin() {
        RisingPlaces.Spot place =
                RisingPlaces.find(
                        boss,
                        settings,
                        MorwennaBehavior.fighters(boss),
                        List.of(boss.position()),
                        APART);
        if (place == null) {
            return false;
        }
        to = place.at();
        toShare = place.share();
        moving = true;
        hers.forgetCrowd();
        boss.play("sink", ticks(settings.downSeconds()) + ticks(settings.goneSeconds()));
        return true;
    }

    private boolean sinks() {
        return moving && tick < ticks(settings.downSeconds());
    }

    @Override
    protected boolean survives(Ending ending) {
        return ending != Ending.WEAK || !sinks();
    }

    @Override
    protected void act() {
        // Her nuns go down with her, and come up around her again.
        if (sinks()) {
            boss.followers().sink(ticks(settings.downSeconds()), ticks(settings.upSeconds()));
        }
        if (pool != null) {
            pool.tick(
                    boss,
                    settings,
                    (held, damage) -> hurt(held, MorwennaAttacks.DROWNED_HANDS, damage, null));
        }
        if (moving) {
            move();
        }
        if (!moving && (pool == null || pool.isOver()) && tick >= decoysEnd) {
            finish();
        }
    }

    private void move() {
        int down = Math.max(1, ticks(settings.downSeconds()));
        int back = down + Math.max(1, ticks(settings.goneSeconds()));
        if (tick == down) {
            leave(back - down);
        } else if (tick == back) {
            rise();
        } else if (tick >= back + ticks(settings.upSeconds())) {
            moving = false;
            letGo();
        }
    }

    private void leave(int gone) {
        pool = new LeftPool(boss.position(), hers.pool().share(), ticks(settings.poolSeconds()));
        hers.leavesPool(pool);
        boss.stopAnimation();
        // A little longer than needed: it is this that brings her back.
        boss.vanish(gone + 10);
        boss.jumpTo(to);
    }

    private void rise() {
        boss.comeBack();
        hers.pool().setShare(toShare);
        hers.pool().tick(boss);
        int up = Math.max(1, ticks(settings.upSeconds()));
        boss.play("rise", up);
        if (!MorwennaBehavior.late(boss)) {
            return;
        }
        List<ServerPlayer> fighters = MorwennaBehavior.fighters(boss);
        List<Vec3> taken = new ArrayList<>(List.of(to));
        for (int i = 0; i < settings.decoys(); i++) {
            RisingPlaces.Spot spot =
                    RisingPlaces.find(boss, settings, fighters, taken, POOLS_APART);
            if (spot != null) {
                taken.add(spot.at());
                decoy(spot, up);
            }
        }
    }

    private void decoy(RisingPlaces.Spot spot, int up) {
        BossProp decoy = boss.addProp("pool", spot.at(), boss.getYRot());
        if (decoy == null) {
            return;
        }
        int stays = up + LeftPool.HAND_SINK_TICKS;
        decoysEnd = tick + stays;
        decoy.shrink(spot.share());
        decoy.removeAfter(stays);
        decoys.add(decoy);
        // As at the true one, so that only she herself gives it away.
        for (BossProp hand : LeftPool.hands(boss, spot.at(), spot.share())) {
            hand.removeAfter(stays);
            hand.play("sink", LeftPool.HAND_SINK_TICKS, up);
            decoys.add(hand);
        }
    }

    // All but the pool she stands in goes with it.
    @Override
    protected void ended(Ending ending) {
        if (ending == Ending.WHOLE) {
            return;
        }
        if (sinks()) {
            // If she dies or gives up, she sinks on.
            if (ending == Ending.WEAK || ending == Ending.STOPPED) {
                boss.stopAnimation();
            }
        } else if (moving && ending == Ending.STOPPED && boss.isGone()) {
            boss.comeBack();
            hers.pool().setShare(toShare);
        }
        takeAway(
                ending,
                () -> {
                    if (pool != null) {
                        pool.close();
                    }
                    decoys.forEach(BossProp::discard);
                });
    }

    // She may be saved while gone, and then has to rise; before that, the move is dropped.
    @Override
    protected void save(CompoundTag tag) {
        if (moving && !sinks()) {
            tag.putInt("tick", tick);
            LeftPool.put(tag, "to", to);
            tag.putFloat("to_share", toShare);
        }
        if (pool != null && !pool.isOver()) {
            pool.save(tag);
        }
    }

    @Override
    protected boolean resume(CompoundTag tag) {
        moving = tag.contains("tick");
        if (moving) {
            tick = tag.getInt("tick");
            to = LeftPool.get(tag, "to");
            toShare = tag.getFloat("to_share");
        } else {
            letGo();
        }
        pool = LeftPool.load(tag);
        if (pool != null) {
            hers.remember(pool);
        }
        return moving || pool != null;
    }
}
