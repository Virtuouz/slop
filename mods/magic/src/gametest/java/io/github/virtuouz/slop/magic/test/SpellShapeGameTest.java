package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.test.Casters.cast;
import static io.github.virtuouz.slop.magic.test.Casters.end;
import static io.github.virtuouz.slop.magic.test.Casters.enemy;
import static io.github.virtuouz.slop.magic.test.Casters.floor;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellShape;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What players' games are told to draw. */
public final class SpellShapeGameTest implements FabricGameTest {
    private static final Vec3 CASTER = new Vec3(3.5, 2, 0.5);

    private static Listener<SpellShape.View> viewer(GameTestHelper helper, Vec3 at) {
        Listener<SpellShape.View> viewer = new Listener<>(helper, at, SpellShape.View.TYPE);
        viewer.player.setNoGravity(true);
        Casters.arm(viewer.player);
        return viewer;
    }

    /** Only what the caster made: other tests cast beside this one. */
    private static List<SpellShape.View> told(
            Listener<SpellShape.View> viewer, Listener<SpellShape.View> caster) {
        return viewer.told().stream().filter(v -> v.owner() == caster.player.getId()).toList();
    }

    private static List<SpellShape> shapes(List<SpellShape.View> told, String painter) {
        return told.stream()
                .map(SpellShape.View::shape)
                .filter(shape -> shape.painter().equals(SlopMagic.id(painter)) && shape.left() > 0)
                .toList();
    }

    /** Also right in front of the caster, where no flight is seen before. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aNailIsSeenInWhoeverItCannotThrow(GameTestHelper helper) {
        floor(helper);
        Listener<SpellShape.View> caster = viewer(helper, CASTER);
        LivingEntity boss = enemy(helper, EntityType.WARDEN, new Vec3(3.5, 2, 2.4));
        cast(caster.player, "long_nail", 1);
        List<SpellShape.View> told = told(caster, caster);
        helper.assertTrue(shapes(told, "nail").isEmpty(), "Drawn as thrown");
        helper.assertTrue(shapes(told, "embedded").size() == 1, "Not seen in a boss: " + told);
        double high = shapes(told, "embedded").getFirst().at().y - boss.getY();
        helper.assertTrue(high > 0.8 && high < 1.7, "Seen " + high + " above its feet");
        boss.discard();
        LivingEntity weak = enemy(helper, EntityType.HUSK, new Vec3(3.5, 2, 2.4));
        weak.setHealth(1);
        cast(caster.player, "long_nail", 1);
        helper.assertTrue(weak.isDeadOrDying(), "It lives");
        told = told(caster, caster);
        helper.assertTrue(shapes(told, "embedded").size() == 1, "Not seen in the dead: " + told);
        end(helper, caster.player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aThrownNailIsDrawnOnce(GameTestHelper helper) {
        floor(helper);
        Listener<SpellShape.View> caster = viewer(helper, CASTER);
        enemy(helper, EntityType.HUSK, new Vec3(3.5, 2, 2.4));
        cast(caster.player, "long_nail", 0.1);
        List<SpellShape.View> told = told(caster, caster);
        helper.assertTrue(shapes(told, "nail").size() == 1, "Not on its target: " + told);
        helper.assertTrue(shapes(told, "embedded").isEmpty(), "A second nail: " + told);
        end(helper, caster.player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void othersSeeWhoseFenceItIsAndThatItGoesWithItsCaster(GameTestHelper helper) {
        floor(helper);
        Listener<SpellShape.View> caster = viewer(helper, CASTER);
        Listener<SpellShape.View> friend = viewer(helper, new Vec3(5.5, 2, 0.5));
        caster.player.setXRot(40);
        cast(caster.player, "bone_fence", 1);
        helper.runAfterDelay(
                3,
                () -> {
                    List<SpellShape.View> own = told(caster, caster);
                    List<SpellShape.View> others = told(friend, caster);
                    helper.assertTrue(
                            !own.isEmpty()
                                    && own.stream().allMatch(v -> v.side() == SpellShape.Side.OWN),
                            "Own: " + own);
                    helper.assertTrue(
                            !others.isEmpty()
                                    && others.stream()
                                            .allMatch(v -> v.side() == SpellShape.Side.FRIEND),
                            "Friend: " + others);
                    Casters.remove(caster.player);
                });
        helper.runAfterDelay(
                6,
                () -> {
                    List<SpellShape.View> told = told(friend, caster);
                    helper.assertTrue(
                            !told.isEmpty() && told.getLast().shape().left() == 0,
                            "It stays without its caster: " + told);
                    end(helper, friend.player);
                });
    }
}
