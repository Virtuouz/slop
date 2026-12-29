package io.github.virtuouz.slop.bosses.celophane;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Celophane. What she does is in {@link CelophaneAttacks}, and which comes when in her file. Here
 * is what she remembers between it, and how she cries out, bows and gets up again.
 */
public final class CelophaneFight extends BossBehavior {
    /** How long her cry at a change of phase takes. */
    static final int PHASE_TICKS = 90;

    private static final int LEAVE_TICKS = 80;

    private final HandBoxes hands = new HandBoxes();

    private final DoomFight doom = new DoomFight();
    private final LightningStrikes lightning = new LightningStrikes();
    // Ticks until she is gone behind the sky, or 0 if she isn't leaving.
    private int leaving;
    // From a world saved before her attacks came from a file, until the next tick.
    @Nullable private CompoundTag oldDoom;

    @Override
    public Map<String, Vec3> partCenters(Boss boss) {
        return hands.tick(boss);
    }

    public DoomFight doom() {
        return doom;
    }

    public LightningStrikes lightning() {
        return lightning;
    }

    @Override
    public boolean hasFightFile() {
        return true;
    }

    // She stays in her place anyway, so there is nothing else to take from her.
    @Override
    public boolean attacksWithoutAi() {
        return true;
    }

    static List<ServerPlayer> fighters(Boss boss) {
        return boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
    }

    /** Those in the fight, or these if there is nobody: for an operator who only looks at it. */
    static List<? extends LivingEntity> targets(Boss boss, List<? extends LivingEntity> others) {
        List<ServerPlayer> fighters = fighters(boss);
        return fighters.isEmpty() ? others : fighters;
    }

    /** She cries out, or gets up from her bow. */
    @Override
    public boolean isOccupied(Boss boss) {
        return !boss.animation().isEmpty() && !boss.animation().startsWith(LightningAttack.CLIPS);
    }

    @Override
    public void tick(Boss boss) {
        if (leaving > 0) {
            leave(boss);
            return;
        }
        // Both are asked, so that neither change is left for later.
        if (doom.takeChange() | lightning.takeChange()) {
            JsonObject numbers = OldSettings.alone(doom.testSettings(), lightning.testSettings());
            boss.attacks()
                    .setRules(
                            FightFiles.with(SlopBosses.id(boss.kind().name()), numbers.toString()));
        }
        if (oldDoom != null) {
            boss.attacks().load(converted(oldDoom));
            oldDoom = null;
        }
        if (doom.casting() || boss.isArriving() || boss.isWeak()) {
            lightning.drop();
        } else {
            lightning.follow(fighters(boss));
        }
    }

    /** She rises, slowly at first, and is gone. */
    private void leave(Boss boss) {
        double share = 1 - leaving / (double) LEAVE_TICKS;
        boss.setPos(boss.getX(), boss.getY() + 2.5 * share * share, boss.getZ());
        ServerLevel level = (ServerLevel) boss.level();
        for (ServerPlayer player : level.players()) {
            level.sendParticles(
                    player,
                    ParticleTypes.END_ROD,
                    true,
                    boss.getX(),
                    boss.getY() + 18,
                    boss.getZ(),
                    12,
                    3,
                    9,
                    3,
                    0.02);
        }
        if (--leaving == 0) {
            cry(boss, SoundEvents.GLASS_BREAK);
            boss.discard();
        }
    }

    /** Heard in all the arena. */
    private static void cry(Boss boss, SoundEvent sound) {
        boss.level()
                .playSound(
                        null,
                        boss.getX(),
                        boss.getY(),
                        boss.getZ(),
                        sound,
                        SoundSource.HOSTILE,
                        6,
                        0.5F);
    }

    /** What the command asked for comes as soon as her hands are home. */
    @Override
    public void beforeChoice(Boss boss) {
        if (!lightning.asked().isEmpty()
                && !isOccupied(boss)
                && !boss.attacks().running().contains(CelophaneAttacks.LIGHTNING)) {
            boss.attacks().cast(CelophaneAttacks.LIGHTNING);
        }
    }

    @Override
    public void phaseChanged(Boss boss, int phase) {
        if (boss.isWeak()) {
            // She stays in her bow.
            boss.stopAnimation();
        } else {
            boss.play("phase", PHASE_TICKS);
        }
    }

    @Override
    public void weakStarted(Boss boss) {
        // The rest of her cry would keep her from bowing.
        if (boss.animation().equals("phase")) {
            boss.stopAnimation();
        }
    }

    @Override
    public void weakEnded(Boss boss) {
        if (!doom.casting()) {
            if (boss.loop().equals("bowed")) {
                boss.loop("");
            }
            DoomHands.restore(boss);
        }
    }

    @Override
    public void lifeEnded(Boss boss) {
        lightning.drop();
    }

    @Override
    public void died(Boss boss) {
        SkyShard.died(boss);
    }

    /** Whoever came to the island leaves it. In a body of hers she does so by {@link #reset}. */
    @Override
    public boolean startsOver(ServerLevel level, UUID fight, @Nullable Boss last) {
        if (!SkyShard.isVisit(level, fight)) {
            return true;
        }
        if (last == null) {
            SkyShard.lost(ArrivalSaved.get(level));
        } else if (!(last.behavior() instanceof CelophaneFight own && own.leaving > 0)) {
            last.discard();
        }
        return false;
    }

    @Override
    public void calledOff(ServerLevel level, UUID fight) {
        if (SkyShard.isVisit(level, fight)) {
            SkyShard.lost(ArrivalSaved.get(level));
        }
    }

    @Override
    public void reset(Boss boss) {
        lightning.drop();
        // The fight is lost. The shard brings her back; one that an operator summoned stays.
        if (leaving == 0 && SkyShard.isVisitor(boss)) {
            leaving = LEAVE_TICKS;
            boss.awaitArrival();
            cry(boss, SoundEvents.BEACON_DEACTIVATE);
        }
    }

    @Override
    public void removed(Boss boss) {
        lightning.leave(boss.level().getServer());
    }

    @Override
    public void save(CompoundTag tag) {
        if (leaving > 0) {
            tag.putInt("leaving", leaving);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        leaving = tag.getInt("leaving");
        oldDoom = tag.contains("doom") ? tag.getCompound("doom") : null;
    }

    /** What the engine would have saved. */
    private static CompoundTag converted(CompoundTag old) {
        CompoundTag tag = new CompoundTag();
        if (old.getBoolean("casting")) {
            CompoundTag own = old.copy();
            for (int side = 0; side < DoomHands.SIDES.length; side++) {
                String name = DoomHands.SIDES[side];
                // More than are needed: it is down, whatever the settings are now.
                int hits = old.getBoolean("down_" + name) ? 1000 : old.getInt("hits_" + name);
                own.putInt("hits_" + DoomHands.part(side), hits);
            }
            own.putString("attack", CelophaneAttacks.DOOM);
            ListTag again = new ListTag();
            again.add(own);
            tag.put("again", again);
        } else {
            CompoundTag rests = new CompoundTag();
            rests.putInt("cooldown", old.getInt("wait"));
            CompoundTag attacks = new CompoundTag();
            attacks.put(CelophaneAttacks.DOOM, rests);
            tag.put("attacks", attacks);
        }
        return tag;
    }
}
