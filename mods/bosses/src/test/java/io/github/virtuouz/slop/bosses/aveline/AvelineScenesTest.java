package io.github.virtuouz.slop.bosses.aveline;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.beast.Drawn;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What is heard comes when it is seen. */
class AvelineScenesTest {
    private static final double SCALE = 0.3175;

    private final Drawn drawn = new Drawn("aveline");

    private double[] piece(String piece, double tick) {
        return drawn.bounds(
                bone -> bone.equals("s3_ash_" + piece), "death", Math.max(0, tick) / 20, SCALE);
    }

    @Test
    void everyPieceStrikesTheGroundWithItsSound() {
        for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
            double[] lands = piece(drop.piece(), drop.tick());
            assertEquals(0, lands[1], 0.12, drop.piece() + " lies there");
            double before = piece(drop.piece(), drop.tick() - 3)[1];
            assertTrue(before > 0.25, drop.piece() + " still falls: " + before);
            assertEquals(drop.right(), (lands[0] + lands[3]) / 2, 0.4, drop.piece() + " right");
            assertEquals(drop.ahead(), (lands[2] + lands[5]) / 2, 0.4, drop.piece() + " ahead");
        }
    }

    @Test
    void herArmorLiesStillBeforeSheFalls() {
        for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
            double[] lies = piece(drop.piece(), drop.tick() + 12);
            assertTrue(drop.tick() + 12 < AvelineMoments.FALLS - 20, drop.piece());
            for (int tick : List.of(AvelineMoments.FALLS, AvelineMoments.CRUMBLES)) {
                assertArrayEquals(lies, piece(drop.piece(), tick), 0.02, drop.piece());
            }
        }
        double upright = drawn("s012_chest", 60)[4];
        assertEquals(upright, drawn("s012_chest", AvelineMoments.FALLS)[4], 0.5);
    }

    /** Nothing falls onto a piece or through it: their boxes stay apart. */
    @Test
    void sheAndTheScytheComeDownBesideHerArmor() {
        double[] shaft = drawn("scythe", AvelineMoments.CRUMBLES);
        for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
            double[] piece = piece(drop.piece(), AvelineMoments.CRUMBLES);
            for (String limb :
                    List.of(
                            "head",
                            "chest",
                            "hips",
                            "arm_left",
                            "arm_right",
                            "forearm_left",
                            "forearm_right",
                            "hand_left",
                            "hand_right")) {
                String part = "(s01\\d?_)?" + limb;
                AABB body = box(drawn(part, AvelineMoments.CRUMBLES));
                assertFalse(body.intersects(box(piece)), drop.piece() + " under " + part);
            }
            assertTrue(piece[2] > 0.85 || piece[5] < 0.6 || piece[0] > shaft[3], drop.piece());
        }
    }

    private static AABB box(double[] b) {
        return new AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    @Test
    void herBodyStaysForAllOfHerDeath() {
        double settings = BossConfig.DEFAULT.bosses().aveline().deathSeconds();
        assertEquals(drawn.seconds("death") + Look.blendTicks("death") / 20.0, settings, 0.01);
    }

    private double[] drawn(String bones, double tick) {
        return drawn.bounds(bone -> bone.matches(bones), "death", tick / 20, SCALE);
    }

    /** Once on her knees she only sinks, but for one try that stays on them. */
    @Test
    void sheNeverGetsUpFromHerKnees() {
        double standing = 2;
        for (int tick = 20; tick <= AvelineMoments.CRUMBLES; tick++) {
            double[] hips = drawn("hips|s\\d+_hips", tick);
            assertTrue(hips[4] < standing, "Her hips are at " + hips[4] + " in tick " + tick);
        }
    }

    @Test
    void sheAndTheScytheLieThereWithTheSound() {
        for (String bones : List.of("scythe", "s012_hips", "s012_chest", "s01_head")) {
            double[] before = drawn(bones, AvelineMoments.LIES - 6);
            double[] lies = drawn(bones, AvelineMoments.LIES + 1);
            double[] later = drawn(bones, AvelineMoments.CRUMBLES);
            assertTrue(before[4] > lies[4] + 0.2, bones + " still falls");
            assertTrue(lies[4] < 1.1, bones + " lies at " + lies[4]);
            assertEquals(lies[4], later[4], 0.1, bones + " lies still");
        }
    }

    @Test
    void theAshRisesWhereSheLies() {
        double[] scythe = drawn("scythe", AvelineMoments.CRUMBLES);
        for (Vec3 spot : AvelineMoments.SCYTHE) {
            assertTrue(isAt(spot, scythe), spot + " is on the scythe");
        }
        assertTrue(
                isAt(AvelineMoments.BODY.getFirst(), drawn("tip_.*|shin_.*|s01.*_shin_.*", 139)));
        assertTrue(isAt(AvelineMoments.BODY.get(3), drawn("s01.*_chest", 139)));
        assertTrue(isAt(AvelineMoments.BODY.getLast(), drawn("s01.*_head", 139)));
    }

    private static boolean isAt(Vec3 spot, double[] box) {
        return box(box).inflate(0.2).contains(spot);
    }
}
