package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.test.Casters.spell;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.spell.Wick;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Replay the clean five-spell rotation from BalanceTest alongside 96 light swings. */
public final class MinuteGameTest implements FabricGameTest {
    private static final int MINUTE = 1200;
    private static final int WARMUP = 20;

    private static Optional<ResourceLocation> part(String name) {
        return Optional.of(ResourceLocation.fromNamespaceAndPath("slop_weapons", name));
    }

    private static ItemStack iron(ServerPlayer wielder) {
        ItemStack sword = new ItemStack(WeaponItems.SWORD);
        var parts =
                new WeaponData(
                        .5,
                        part("common"),
                        part("iron"),
                        part("iron"),
                        part("straight_blade"),
                        part("short_grip"),
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        WeaponData.VERSION);
        sword.set(WeaponComponent.TYPE, WeaponComponent.of(parts.withBase(Base.CRAFTED)));
        Weapons.refresh(sword, wielder.registryAccess());
        return sword;
    }

    private static Mob target(GameTestHelper h, int x) {
        Mob mob = SpellGameTest.dummy(h, new Vec3(x + .5, 2, 3.5));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            skyAccess = true,
            timeoutTicks = 1250,
            batch = "magic_minute")
    public void wallAndOpenSky(GameTestHelper h) {
        Casters.floor(h);
        for (int x = 0; x < 8; x++) for (int y = 2; y < 6; y++) h.setBlock(x, y, 4, Blocks.STONE);
        ServerPlayer sword = Casters.player(h, new Vec3(6.5, 2, 1.5));
        ServerPlayer wand = Casters.player(h, new Vec3(1.5, 2, .5));
        sword.setItemInHand(InteractionHand.MAIN_HAND, iron(sword));
        Mob one = target(h, 6);
        Mob two = target(h, 1);
        // The test connection has no network tick to advance the sword's attack meter.
        for (int tick = 1; tick <= WARMUP + MINUTE; tick++) {
            int elapsed = tick - WARMUP;
            h.runAfterDelay(
                    tick,
                    () -> {
                        sword.doTick();
                        if (elapsed >= 0
                                && elapsed < MINUTE
                                && (elapsed % 25 == 0 || elapsed % 25 == 13)) sword.attack(one);
                    });
        }
        new Rotation(h, wand).schedule();
        h.runAfterDelay(
                WARMUP + MINUTE,
                () -> {
                    double melee = 1000 - one.getHealth();
                    double magic = 1000 - two.getHealth();
                    SlopMagic.LOGGER.info(
                            "One minute, iron: sword {}, five spells {}", melee, magic);
                    h.assertTrue(Math.abs(melee - 576) < .01, "Sword did " + melee);
                    h.assertTrue(Math.abs(magic - 583.5) < .05, "Spells did " + magic);
                    Casters.end(h, sword, wand);
                });
    }

    private record Page(String name, int draw, int rest) {}

    private static final List<Page> PAGES =
            List.of(
                    new Page("long_nail", 31, 160),
                    new Page("corpse_candle", 46, 360),
                    new Page("second_mouth", 30, 280),
                    new Page("rain_of_teeth", 66, 560),
                    new Page("long_look", 66, 600));

    private record Rotation(GameTestHelper h, ServerPlayer player) {
        void schedule() {
            int[] ready = new int[PAGES.size()];
            int bolt = 0;
            int lit = -1;
            for (int now = 0; now < MINUTE; ) {
                int next = -1;
                for (int i = 0; i < PAGES.size(); i++) {
                    Page page = PAGES.get(i);
                    int duration = page.draw + (page.name.equals("long_look") ? 80 : 0);
                    if (now >= ready[i] && now + duration <= MINUTE) {
                        next = i;
                        break;
                    }
                }
                if (next < 0) {
                    if (now >= bolt) {
                        boolean burst = lit >= 0 && now >= lit + 120 && now < lit + 240;
                        if (burst) lit = -1;
                        h.runAfterDelay(WARMUP + now, () -> shoot(burst));
                        bolt = now + 12;
                    }
                    now++;
                } else {
                    Page page = PAGES.get(next);
                    now += page.draw;
                    ready[next] = now + page.rest;
                    bolt = now + 12;
                    h.runAfterDelay(WARMUP + now, () -> release(page.name));
                    if (page.name.equals("corpse_candle")) lit = now;
                    if (page.name.equals("long_look")) now += 80;
                }
            }
        }

        void release(String name) {
            player.setYRot(0);
            player.setXRot(0);
            if (name.equals("corpse_candle"))
                player.lookAt(Anchor.EYES, player.position().add(1.4, 0, 2));
            if (name.equals("rain_of_teeth"))
                player.lookAt(Anchor.EYES, player.position().add(0, 0, 2.5));
            h.assertTrue(Spells.cast(player, spell(name), Source.book(1, 1, 6)), "Refused " + name);
        }

        void shoot(boolean burst) {
            player.setYRot(0);
            player.setXRot(0);
            if (burst) {
                Wick wick =
                        player.serverLevel()
                                .getEntitiesOfClass(Wick.class, player.getBoundingBox().inflate(5))
                                .getFirst();
                player.lookAt(Anchor.EYES, wick.getBoundingBox().getCenter());
            }
            h.assertTrue(Casting.attack(player), "Refused shot");
        }
    }
}
