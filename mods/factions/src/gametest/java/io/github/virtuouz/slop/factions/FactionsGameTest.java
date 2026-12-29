package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.mob.Factions;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class FactionsGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_fight", timeoutTicks = 260)
    public void bothSidesStrike(GameTestHelper h) {
        Field field = new Field(h, 120, 8);
        Mob a = field.spawn(EntityType.VINDICATOR, 2, 3);
        Mob b = field.spawn(EntityType.ZOMBIE, 6, 3);
        h.succeedWhen(() -> {
            h.assertTrue(
                    a.getLastHurtByMob() == b && b.getLastHurtByMob() == a,
                    "They didn't exchange blows");
            h.assertTrue(
                    a.getHealth() < a.getMaxHealth() && b.getHealth() < b.getMaxHealth(),
                    "No damage");
            field.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_leave", timeoutTicks = 210)
    public void onlyNearAPlayer(GameTestHelper h) {
        Field field = new Field(h, 124, 8);
        Mob a = field.spawn(EntityType.VINDICATOR, 2, 3);
        Mob b = field.spawn(EntityType.ZOMBIE, 6, 3);
        for (Mob mob : List.of(a, b)) mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Field.Settings.enable(false);
        h.runAtTickTime(
                35,
                () -> {
                    h.assertTrue(
                            a.getTarget() == null && b.getTarget() == null, "Started switched off");
                    Field.Settings.enable(true);
                });
        h.runAtTickTime(
                70,
                () -> {
                    h.assertTrue(a.getTarget() == b && b.getTarget() == a, "No rivals");
                    field.player.setPos(a.position().add(0, 65, 0));
                });
        h.runAtTickTime(
                100,
                () -> {
                    h.assertTrue(
                            a.getTarget() == null && b.getTarget() == null,
                            "Still fighting far away");
                    field.player.setPos(a.position().add(0, 3, 0));
                });
        h.runAtTickTime(
                135,
                () -> {
                    h.assertTrue(a.getTarget() == b, "Didn't return");
                    field.player.setGameMode(GameType.SURVIVAL);
                });
        h.runAtTickTime(
                149,
                () -> {
                    h.assertTrue(
                            a.getTarget() == field.player && b.getTarget() == field.player,
                            "Forgot the player");
                    field.close();
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_out")
    public void evenWithAnExplicitTag(GameTestHelper h) {
        Field field = new Field(h, 128, 8);
        var level = h.getLevel();
        var wolf = field.spawn(EntityType.WOLF, 2, 2);
        wolf.tame(field.player);
        var named = field.spawn(EntityType.ZOMBIE, 4, 5);
        named.setCustomName(Component.literal("Safe"));
        for (Mob mob :
                List.of(
                        wolf,
                        named,
                        EntityType.WITHER.create(level),
                        EntityType.ENDER_DRAGON.create(level),
                        EntityType.ENDERMAN.create(level))) {
            h.assertTrue(Factions.of(mob).isEmpty(), "Assigned " + mob);
        }
        var raider = field.spawn(EntityType.VINDICATOR, 4, 3);
        raider.setCurrentRaid(new Raid(55, level, raider.blockPosition()));
        var enemy = field.spawn(EntityType.ZOMBIE, 5, 4);
        h.runAtTickTime(
                45,
                () -> {
                    h.assertTrue(
                            raider.getTarget() == null && enemy.getTarget() == null,
                            "Joined a raid");
                    field.close();
                    h.succeed();
                });
    }

    private static Mob victim(Field field) {
        Mob mob = field.spawn(EntityType.VINDICATOR, 4, 4);
        mob.setHealth(20);
        mob.setNoAi(true);
        mob.setItemSlot(EquipmentSlot.MAINHAND, Items.IRON_AXE.getDefaultInstance());
        mob.setDropChance(EquipmentSlot.MAINHAND, 1);
        return mob;
    }

    private static void hit(Mob mob, DamageSource source, float damage) {
        mob.invulnerableTime = 0;
        mob.hurt(source, damage);
    }

    private static void rewards(GameTestHelper h, Mob mob, boolean earned) {
        h.assertFalse(mob.isAlive(), "Still alive");
        var box = mob.getBoundingBox().inflate(2);
        h.assertTrue(Factions.allowsLoot(mob) == earned, "Wrong bonus credit");
        h.assertTrue(
                h.getLevel().getEntitiesOfClass(ItemEntity.class, box).isEmpty() != earned,
                "Wrong drops");
        h.assertTrue(
                h.getLevel().getEntitiesOfClass(ExperienceOrb.class, box).isEmpty() != earned,
                "Wrong experience");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_farm")
    public void noFarmEvenWithASmallHit(GameTestHelper h) {
        try (Field field = new Field(h, 136, 8)) {
            var sources = h.getLevel().damageSources();
            var killer = field.spawn(EntityType.ZOMBIE, 2, 2);
            for (int i = 0; i < 12; i++) {
                Mob mob = victim(field);
                if (i > 0) hit(mob, sources.playerAttack(field.player), 4);
                hit(mob, sources.mobAttack(killer), 100);
                rewards(h, mob, false);
            }
            Mob mob = victim(field);
            var pet = field.spawn(EntityType.WOLF, 3, 2);
            pet.tame(field.player);
            hit(mob, sources.mobAttack(pet), 2);
            var ball = new Snowball(h.getLevel(), field.player);
            hit(mob, sources.thrown(ball, null), 3);
            hit(mob, sources.mobAttack(killer), 100);
            rewards(h, mob, true);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_expire", timeoutTicks = 250)
    public void oldDamageExpires(GameTestHelper h) {
        Field field = new Field(h, 140, 8);
        Mob mob = victim(field);
        hit(mob, mob.damageSources().playerAttack(field.player), 10);
        h.runAtTickTime(
                205,
                () -> {
                    hit(
                            mob,
                            mob.damageSources().mobAttack(field.spawn(EntityType.ZOMBIE, 2, 2)),
                            100);
                    rewards(h, mob, false);
                    field.close();
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_save")
    public void standingSurvivesSaving(GameTestHelper h) {
        try (Field field = new Field(h, 144, 8)) {
            var side = SlopFactions.id("night");
            SlopFactions.setStanding(field.player, side, -9);
            var saved = field.player.saveWithoutId(new CompoundTag());
            SlopFactions.setStanding(field.player, side, 1);
            field.player.load(saved);
            h.assertTrue(SlopFactions.standing(field.player, side) == -9, "Lost standing");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_flee", timeoutTicks = 160)
    public void aWoundedMobRuns(GameTestHelper h) {
        Field field = new Field(h, 150, 14);
        Mob weak = field.spawn(EntityType.VINDICATOR, 6, 6);
        Mob hunter = field.spawn(EntityType.ZOMBIE, 2, 6);
        hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        weak.setHealth(4);
        h.succeedWhen(() -> {
            h.assertTrue(
                    hunter.getTarget() == weak
                            && weak.getTarget() == null
                            && weak.distanceTo(hunter) > 7,
                    "Didn't flee");
            field.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_fuse")
    public void fuseAndBarterComeFirst(GameTestHelper h) {
        Field field = new Field(h, 156, 8);
        var lit = field.spawn(EntityType.CREEPER, 2, 3);
        lit.ignite();
        var trader = field.spawn(EntityType.PIGLIN, 5, 4);
        trader.setImmuneToZombification(true);
        field.player.setItemSlot(EquipmentSlot.MAINHAND, Items.GOLD_INGOT.getDefaultInstance());
        h.assertTrue(
                trader.mobInteract(field.player, net.minecraft.world.InteractionHand.MAIN_HAND)
                        .consumesAction(),
                "No deal");
        var witch = field.spawn(EntityType.WITCH, 4, 2);
        h.assertTrue(
                Factions.of(witch).orElseThrow().equals(SlopFactions.id("illagers")), "Wrong side");
        h.runAtTickTime(
                24,
                () -> {
                    h.assertTrue(
                            lit.getSwelling(1) > 0 && lit.getTarget() == null,
                            "Interrupted a fuse");
                    h.assertTrue(
                            witch.getTarget() == null
                                    && trader.getTarget() == null
                                    && trader.getOffhandItem().is(Items.GOLD_INGOT),
                            "Interrupted a trade or fuse");
                    field.close();
                    h.succeed();
                });
    }
}
