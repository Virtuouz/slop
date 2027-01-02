package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Somebody walks into a house with guards: they fight in its rooms, and go back when it is over.
 */
public final class FightGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");
    private static final int IN_A_ROOM = 160;
    private static final int AFTER = 500;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesFightWatch")
    public void aFightInTheWatchHouse(GameTestHelper helper) {
        fight(helper, "slop_places:watch_house", 0, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesFightToll")
    public void aFightInTheTollhouse(GameTestHelper helper) {
        fight(helper, "slop_places:ninth_tollhouse", 0, 1);
    }

    private static List<Mob> mobs(ServerLevel level, KeysGameTest.Built house) {
        return level.getEntitiesOfClass(
                Mob.class,
                new AABB(house.origin()).inflate(48),
                mob -> mob.isAlive() && Watch.of(mob).isPresent());
    }

    private static boolean in(KeysGameTest.Built house, Room room, BlockPos pos) {
        var box = room.box();
        BlockPos low = house.at(box.from().x(), box.from().y(), box.from().z());
        return pos.getX() >= low.getX()
                && pos.getX() < low.getX() + box.width()
                && pos.getY() >= low.getY()
                && pos.getY() < low.getY() + box.height()
                && pos.getZ() >= low.getZ()
                && pos.getZ() < low.getZ() + box.length();
    }

    @SuppressWarnings("removal")
    private static void fight(GameTestHelper helper, String poi, long seed, int row) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(4000, 100, 4000 + row * 128);
        KeysGameTest.Built house = KeysGameTest.build(level, poi, seed, at);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        Map<Integer, String> names = new HashMap<>();
        house.plan().map().spots().forEach(s -> names.put(s.id(), s.room().orElse("")));
        List<Room> rooms = new ArrayList<>();
        for (Room room : house.plan().rooms()) {
            if (house.plan().markers().stream()
                    .anyMatch(m ->
                            m.spot() == room.spot()
                                    && (m.kind() == Marker.Kind.MOB
                                            || m.kind() == Marker.Kind.POST))) {
                rooms.add(room);
            }
        }
        List<String> quiet = new ArrayList<>();
        Set<Mob> fought = new HashSet<>();
        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            // Where a mob was planned there is room for a player.
            Marker spot =
                    house.plan().markers().stream()
                            .filter(m -> m.spot() == room.spot())
                            .filter(m ->
                                    m.kind() == Marker.Kind.MOB || m.kind() == Marker.Kind.POST)
                            .findFirst()
                            .orElseThrow();
            Vec3 to =
                    Vec3.atBottomCenterOf(house.at(spot.pos().x(), spot.pos().y(), spot.pos().z()));
            int start = 40 + i * IN_A_ROOM;
            helper.runAfterDelay(
                    start,
                    () -> {
                        player.setHealth(1000);
                        player.teleportTo(level, to.x, to.y, to.z, 0, 0);
                    });
            for (int tick = 10; tick < IN_A_ROOM - 2; tick += 10) {
                helper.runAfterDelay(
                        start + tick,
                        () ->
                                mobs(level, house).stream()
                                        .filter(mob -> mob.getTarget() == player)
                                        .forEach(fought::add));
            }
            helper.runAfterDelay(
                    start + IN_A_ROOM - 2,
                    () -> {
                        long after =
                                mobs(level, house).stream()
                                        .filter(mob -> mob.getTarget() == player)
                                        .peek(fought::add)
                                        .count();
                        LOGGER.info(
                                "{}: {} after the player, {} damage done",
                                names.get(room.spot()),
                                after,
                                1000 - player.getHealth());
                        // Its guards may have come to a fight next door before.
                        boolean before =
                                fought.stream()
                                        .map(mob -> Watch.of(mob).orElseThrow().at())
                                        .anyMatch(home -> in(house, room, home));
                        if (after == 0 && !before && player.getHealth() > 999) {
                            quiet.add(names.get(room.spot()));
                            mobs(level, house).stream()
                                    .filter(mob ->
                                            in(house, room, Watch.of(mob).orElseThrow().at()))
                                    .forEach(mob ->
                                            LOGGER.info(
                                                    "No fight with {} of {}, {} from the player at {}",
                                                    mob,
                                                    Watch.of(mob).orElseThrow(),
                                                    mob.distanceTo(player),
                                                    player.position()));
                        }
                    });
        }
        int over = 40 + rooms.size() * IN_A_ROOM;
        helper.runAfterDelay(
                over, () -> player.teleportTo(level, at.getX() + 400, 200, at.getZ(), 0, 0));
        helper.runAfterDelay(
                over + AFTER,
                () -> {
                    DungeonGameTest.leave(player);
                    List<String> lost = new ArrayList<>();
                    for (Mob mob : mobs(level, house)) {
                        Watch watch = Watch.of(mob).orElseThrow();
                        double far = mob.position().distanceTo(Vec3.atBottomCenterOf(watch.at()));
                        if (watch.duty() == Canvas.Duty.POST && far > 1.5) {
                            lost.add(
                                    mob.getType().toShortString()
                                            + " is "
                                            + (int) far
                                            + " blocks off");
                        }
                        if (watch.duty() == Canvas.Duty.CAPTIVE) {
                            helper.assertTrue(
                                    mob.getHealth() == mob.getMaxHealth(), "a captive was hurt");
                        }
                    }
                    LOGGER.info(
                            "{}: {} fought, quiet rooms {}, not back {}",
                            poi,
                            fought.size(),
                            quiet,
                            lost);
                    helper.assertTrue(quiet.isEmpty(), "no fight in " + quiet);
                    helper.assertTrue(lost.isEmpty(), "not back at their posts: " + lost);
                    helper.succeed();
                });
    }
}
