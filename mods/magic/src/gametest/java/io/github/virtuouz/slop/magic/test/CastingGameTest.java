package io.github.virtuouz.slop.magic.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Casting as the server handles it. These run without Slop Combat. */
public final class CastingGameTest implements FabricGameTest {
    private static final int NAIL = 0;
    private static final int TONGUE = 2;
    private static final int FENCE = 3;
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);

    /** After so many ticks a trace of {@link #QUICK} has taken as long as it says. */
    private static final int DRAWN = 8;

    /** Milliseconds, about as fast as a hand can be. */
    private static final int QUICK = 350;

    private static ServerPlayer player(GameTestHelper helper) {
        return Casters.player(helper, PLAYER);
    }

    private static void arm(ServerPlayer player) {
        Casters.arm(player);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        Casters.end(helper, player);
    }

    private static ResourceLocation id(int page) {
        return MagicItems.SPELL_BOOK.components().get(MagicItems.PAGES).get(page);
    }

    private static List<TracePoint> perfect(ServerPlayer player, int page) {
        return perfect(player, page, QUICK);
    }

    private static List<TracePoint> perfect(ServerPlayer player, int page, int milliseconds) {
        return MagicData.spell(player.registryAccess(), id(page))
                .orElseThrow()
                .sigil()
                .course()
                .traced(milliseconds);
    }

    /** Traces a page's sigil without a mistake. */
    private static void prepare(GameTestHelper helper, ServerPlayer player, int number, int page) {
        helper.assertTrue(Casting.begin(player, number, id(page)), "Refused to begin");
        Casting.trace(player, number, perfect(player, page));
        helper.assertTrue(
                Casting.waiting(player).equals(java.util.Optional.of(Grade.FLAWLESS)),
                "No flawless spell in the hand, but " + Casting.waiting(player));
    }

    private static Mob target(GameTestHelper helper) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        mob.setNoGravity(true);
        return mob;
    }

    private static int full(int page, ServerPlayer player) {
        return MagicConfig.ticks(
                MagicData.spell(player.registryAccess(), id(page))
                        .orElseThrow()
                        .spell()
                        .cooldown());
    }

    private static int fizzled() {
        return MagicConfig.ticks(MagicConfig.get().fizzleSeconds());
    }

    private static final Set<UUID> HELD = new HashSet<>();

    static {
        Held.when(player -> HELD.contains(player.getUUID()));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSmallTraceAwayFromTheGuidePreparesTheSpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.assertTrue(Casting.begin(player, 1, id(NAIL)), "Refused to begin");
        List<TracePoint> small =
                perfect(player, NAIL).stream()
                        .map(p -> new TracePoint(0.7F + p.x() / 4, 0.5F + p.y() / 4, p.time()))
                        .toList();
        Casting.trace(player, 1, small);
        helper.assertTrue(Casting.waiting(player).isPresent(), "Small trace rejected");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTracedSpellStrikesWhenReleased(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob mob = target(helper);
        prepare(helper, player, 1, NAIL);
        helper.assertTrue(Cooldowns.left(player, id(NAIL)) == 0, "Cooling down in the hand");
        helper.runAfterDelay(
                DRAWN,
                () -> {
                    helper.assertTrue(
                            mob.getHealth() == mob.getMaxHealth(), "It struck before its release");
                    helper.assertTrue(Casting.attack(player), "Not released");
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "Still in the hand");
                    helper.assertTrue(
                            Cooldowns.left(player, id(NAIL)) == full(NAIL, player),
                            "No full cooldown");
                });
        helper.runAfterDelay(
                DRAWN + 4,
                () -> {
                    helper.assertTrue(
                            mob.getLastHurtByMob() == player, "The strike isn't the player's");
                    helper.assertTrue(mob.getHealth() < mob.getMaxHealth() - 12, "Weak");
                    end(helper, player);
                });
    }

    /** A changed game can send a perfect line the moment it began. It gains no time by that. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aTraceTakesAsLongAsItSays(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer hasty = player(helper);
        Casting.begin(player, 1, id(NAIL));
        Casting.trace(player, 1, perfect(player, NAIL, 1000));
        // Faster than any hand, though the judge lets it pass.
        Casting.begin(hasty, 1, id(NAIL));
        Casting.trace(hasty, 1, perfect(hasty, NAIL, 110));
        helper.assertTrue(Casting.attack(player), "The click is lost");
        helper.assertTrue(Casting.attack(hasty), "The hasty one's click is lost");
        helper.runAfterDelay(
                5,
                () ->
                        helper.assertTrue(
                                Cooldowns.left(hasty, id(NAIL)) == 0, "Cast in no time at all"));
        helper.runAfterDelay(
                DRAWN,
                () -> helper.assertTrue(Cooldowns.left(hasty, id(NAIL)) > fizzled(), "Never cast"));
        helper.runAfterDelay(
                18,
                () ->
                        helper.assertTrue(
                                Cooldowns.left(player, id(NAIL)) == 0, "Cast before its time"));
        helper.runAfterDelay(
                22,
                () -> {
                    helper.assertTrue(
                            Cooldowns.left(player, id(NAIL)) > fizzled(),
                            "The click was forgotten");
                    Casters.end(helper, player, hasty);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWandShootsByItself(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        Mob mob = target(helper);
        helper.assertTrue(!Casting.begin(player, 1, id(NAIL)), "Cast without a book");
        helper.assertTrue(Casting.attack(player), "No bolt");
        helper.assertTrue(!Casting.attack(player), "Two bolts at once");
        helper.runAfterDelay(
                3,
                () -> {
                    float lost = mob.getMaxHealth() - mob.getHealth();
                    helper.assertTrue(lost > 2 && lost <= 4, "Lost " + lost);
                });
        helper.runAfterDelay(
                MagicConfig.get().bolt().ticks(),
                () -> {
                    helper.assertTrue(Casting.attack(player), "No second bolt");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                });
        helper.runAfterDelay(
                MagicConfig.get().bolt().ticks() * 3L,
                () -> {
                    helper.assertTrue(!Casting.attack(player), "A stick shoots");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBoltSparesPetsAndVillagers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(3.5, 2, 3.5));
        villager.setNoGravity(true);
        Mob mob = target(helper);
        Casting.attack(player);
        helper.runAfterDelay(
                4,
                () -> {
                    helper.assertTrue(
                            villager.getHealth() == villager.getMaxHealth(), "Hit the villager");
                    helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), "Stopped by it");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cooldownsStayWithPlayerAndSpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.assertTrue(Spells.cast(player, id(NAIL), Source.staff(1, Casters.BLOW)), "Not cast");
        // Another wand and another book.
        arm(player);
        helper.assertTrue(!Casting.begin(player, 2, id(NAIL)), "New items end the cooldown");
        helper.assertTrue(
                !Spells.cast(player, id(NAIL), Source.staff(1, Casters.BLOW)),
                "A staff casts what rests in the book");
        ItemStack other = new ItemStack(MagicItems.SPELL_BOOK);
        other.set(MagicItems.PAGES, List.of(id(NAIL)));
        player.setItemInHand(InteractionHand.OFF_HAND, other);
        helper.assertTrue(!Casting.begin(player, 3, id(0)), "On another page it is ready");
        arm(player);
        helper.assertTrue(Casting.begin(player, 4, id(TONGUE)), "The other spells wait too");
        ServerPlayer friend = player(helper);
        helper.assertTrue(Casting.begin(friend, 1, id(NAIL)), "Another player waits too");
        Casters.end(helper, friend, player);
    }

    /** Saved with the player, by name: also a spell that no data pack has any more. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void cooldownsAreSaved(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Spells.cast(player, id(FENCE), Source.staff(1, Casters.BLOW));
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        CompoundTag cooldowns =
                saved.getCompound("fabric:attachments").getCompound("slop_magic:cooldowns");
        helper.assertTrue(!cooldowns.isEmpty(), "Not saved: " + saved.getAllKeys());
        cooldowns.put("gone:spell", cooldowns.getCompound(id(FENCE).toString()).copy());
        ServerPlayer again = player(helper);
        again.load(saved);
        int left = Spells.rest(again, id(FENCE));
        helper.assertTrue(left == full(FENCE, player), "After loading " + left);
        helper.assertTrue(
                Spells.rest(again, ResourceLocation.parse("gone:spell")) == left,
                "The spell that is gone lost its rest");
        // In a younger world it isn't longer than it ever was.
        cooldowns.getCompound(id(FENCE).toString()).putLong("until", Long.MAX_VALUE);
        again.load(saved);
        helper.assertTrue(Spells.rest(again, id(FENCE)) == left, "Rests for ever");
        Casters.end(helper, player, again);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingWithASpellInTheHandCostsTheShortCooldown(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, NAIL);
        ServerPlayConnectionEvents.DISCONNECT
                .invoker()
                .onPlayDisconnect(player.connection, player.server);
        helper.assertTrue(Spells.rest(player, id(NAIL)) == fizzled(), "Left at no cost");
        end(helper, player);
    }

    /** Books keep pages of spells that a data pack took away, and show and cast the others. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpellThatIsGoneDoesNoHarm(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ResourceLocation gone = ResourceLocation.parse("slop_magic:ember_lance");
        ItemStack book = new ItemStack(MagicItems.SPELL_BOOK);
        book.set(MagicItems.PAGES, List.of(gone, id(NAIL)));
        player.setItemInHand(InteractionHand.OFF_HAND, book);
        helper.assertTrue(
                MagicItems.pages(player).equals(List.of(id(NAIL))),
                "Pages " + MagicItems.pages(player));
        helper.assertTrue(book.get(MagicItems.PAGES).size() == 2, "The page is gone from the book");
        helper.assertTrue(!Casting.begin(player, 1, gone), "Began a spell that isn't there");
        helper.assertTrue(Casting.begin(player, 2, id(0)), "The other one is lost too");
        helper.assertTrue(
                !Spells.cast(player, gone, Source.staff(1, Casters.BLOW)), "Cast what is gone");
        end(helper, player);
    }

    /** Down, possessed or otherwise not one's own master. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverIsHeldCastsNothing(GameTestHelper helper) {
        ServerPlayer tracing = player(helper);
        ServerPlayer waiting = player(helper);
        Casting.begin(tracing, 1, id(NAIL));
        prepare(helper, waiting, 1, NAIL);
        HELD.add(tracing.getUUID());
        HELD.add(waiting.getUUID());
        helper.assertTrue(!Casting.attack(waiting), "Released while held");
        helper.assertTrue(
                !Spells.cast(waiting, id(FENCE), Source.staff(1, Casters.BLOW)), "Cast while held");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(!Casting.isTracing(tracing), "Traces on while held");
                    helper.assertTrue(Casting.waiting(waiting).isEmpty(), "Still in the hand");
                    helper.assertTrue(
                            Cooldowns.left(waiting, id(NAIL)) > 0, "No price for the lost spell");
                    HELD.clear();
                    Casters.end(helper, tracing, waiting);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherWorldEndsIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, NAIL);
        Casters.cast(player, "many_hands", 1);
        helper.assertTrue(Runs.count(player) == 1, "Nothing runs");
        ServerLevel nether = player.server.getLevel(Level.NETHER);
        player.teleportTo(nether, 0, 100, 0, 0, 0);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "Taken along");
                    helper.assertTrue(Runs.count(player) == 0, "The hands still come");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBadTraceFizzles(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, id(NAIL));
        Casting.trace(player, 1, perfect(player, TONGUE));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "Another sigil casts it");
        helper.assertTrue(Cooldowns.left(player, id(NAIL)) == fizzled(), "No short cooldown");
        helper.assertTrue(!Casting.begin(player, 2, id(NAIL)), "It can be tried again at once");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aSpellNobodyReleasesIsLost(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, NAIL);
        // Counted from when the spell may leave the hand.
        int waits = QUICK / 50 + MagicConfig.ticks(MagicConfig.get().waitSeconds());
        helper.runAfterDelay(
                waits - 2,
                () -> helper.assertTrue(Casting.waiting(player).isPresent(), "Gone too early"));
        helper.runAfterDelay(
                waits + 2,
                () -> {
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "It waits on");
                    int left = Cooldowns.left(player, id(NAIL));
                    helper.assertTrue(left > 0 && left <= fizzled(), "Cooldown " + left);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void puttingTheBookAwayLosesTheSpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, NAIL);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.assertTrue(!Casting.attack(player), "Released without the book");
        helper.runAfterDelay(
                2,
                () -> {
                    arm(player);
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "Still in the hand");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollStopsTheTracingOnly(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, id(NAIL));
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(0, 0, 1));
        helper.assertTrue(!Casting.isTracing(player), "Tracing on in a roll");
        Casting.trace(player, 1, perfect(player, NAIL));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "The trace counts anyway");
        helper.assertTrue(Cooldowns.left(player, id(NAIL)) == 0, "A roll costs a cooldown");
        prepare(helper, player, 2, NAIL);
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(0, 0, 1));
        helper.assertTrue(Casting.waiting(player).isPresent(), "The finished spell is lost");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void damageDoesNotStopTheTracing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, id(NAIL));
        player.setHealth(10);
        player.hurt(player.damageSources().fellOutOfWorld(), 3);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(player.getHealth() < 10, "Not hurt");
                    helper.assertTrue(Casting.isTracing(player), "Stopped");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathEndsIt(GameTestHelper helper) {
        ServerPlayer tracing = player(helper);
        ServerPlayer waiting = player(helper);
        Casting.begin(tracing, 1, id(NAIL));
        prepare(helper, waiting, 1, NAIL);
        tracing.kill();
        waiting.kill();
        helper.assertTrue(!Casting.attack(waiting), "The dead cast");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(!Casting.isTracing(tracing), "The dead trace");
                    helper.assertTrue(Casting.waiting(waiting).isEmpty(), "The dead hold on");
                    int left = Cooldowns.left(waiting, id(NAIL));
                    var players = helper.getLevel().getServer().getPlayerList();
                    ServerPlayer again =
                            players.respawn(waiting, false, Entity.RemovalReason.KILLED);
                    helper.assertTrue(
                            left > 0 && Cooldowns.left(again, id(NAIL)) == left,
                            "Death ends the cooldown");
                    players.remove(again);
                    end(helper, tracing);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nonsenseIsRefused(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // A trace that nobody began, and pages that aren't there.
        Casting.trace(player, 1, perfect(player, NAIL));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "A trace out of nowhere");
        for (String page : List.of("long_look", "nothing")) {
            helper.assertTrue(!Casting.begin(player, 2, SlopMagic.id(page)), "Page " + page);
        }
        // Another sigil's number.
        Casting.begin(player, 3, id(NAIL));
        Casting.trace(player, 2, perfect(player, NAIL));
        helper.assertTrue(Casting.isTracing(player), "An old trace counts");
        Casting.trace(player, 3, List.of());
        helper.assertTrue(Casting.waiting(player).isEmpty(), "An empty trace casts");
        helper.assertTrue(!Casting.isTracing(player), "It may be sent again and again");
        // Longer than allowed.
        Casting.begin(player, 4, id(TONGUE));
        List<TracePoint> slow =
                MagicData.spell(player.registryAccess(), id(TONGUE))
                        .orElseThrow()
                        .sigil()
                        .course()
                        .traced(1_000_000);
        Casting.trace(player, 4, slow);
        helper.assertTrue(Casting.waiting(player).isEmpty(), "Took a quarter of an hour");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lettingGoCostsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, id(NAIL));
        Casting.stop(player, 1);
        helper.assertTrue(!Casting.isTracing(player), "Tracing on");
        helper.assertTrue(Casting.begin(player, 2, id(NAIL)), "It can't be begun again");
        end(helper, player);
    }
}
