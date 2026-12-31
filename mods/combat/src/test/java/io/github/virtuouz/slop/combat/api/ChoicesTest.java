package io.github.virtuouz.slop.combat.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.DamagePerTime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ChoicesTest {
    private static final String SWING =
            "\"shape\":{\"type\":\"arc\",\"reach\":3,\"angle\":90},"
                    + "\"hit_at\":0.5,\"duration\":1,\"damage\":1";

    private static Attack attack(String more) {
        return Attack.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{" + SWING + more + "}"))
                .getOrThrow();
    }

    private static final Attack DIRECTED =
            attack(
                    ",\"step\":{\"distance\":1},\"choices\":{\"usual\":\"forward\","
                            + "\"forward\":{\"damage\":1.2,\"duration\":1.2},"
                            + "\"back\":{\"step\":{\"distance\":2,\"jump\":0.4}},"
                            + "\"left\":{\"hit_at\":0.3}}");

    /** The gametest pack's weapon, which has all of it. */
    static Moveset colossus() throws Exception {
        Path at =
                Path.of(
                        "../../../src/gametest/resources/data/slop_combat_test/slop_combat/moveset",
                        "colossus.json");
        return Moveset.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(at)))
                .getOrThrow();
    }

    @Test
    void theKeysHeldChoose() throws Exception {
        Attack dash = colossus().light().getLast();
        assertEquals(StepWay.FORWARD, dash.choose(Steering.NONE));
        assertEquals(StepWay.BACK, dash.choose(Steering.of(-1, 0)));
        assertEquals(StepWay.FORWARD, DIRECTED.choose(Steering.NONE));
        assertEquals(StepWay.BACK, DIRECTED.choose(Steering.of(-1, 0)));
        assertEquals(StepWay.LEFT, DIRECTED.choose(Steering.of(0, 1)));
        // Of two the one to the side, if it is a choice.
        assertEquals(StepWay.LEFT, DIRECTED.choose(Steering.of(1, 1)));
        assertEquals(StepWay.BACK, DIRECTED.choose(Steering.of(-1, -1)));
        // No choice at all is the usual one.
        assertEquals(StepWay.FORWARD, DIRECTED.choose(Steering.of(0, -1)));
        assertEquals(StepWay.NONE, attack("").choose(Steering.of(1, 1)));
    }

    @Test
    void aChoiceChangesOnlyWhatItSays() {
        Attack left = DIRECTED.toward(StepWay.LEFT);
        assertEquals(0.3, left.hitAt());
        assertEquals(1, left.damage());
        assertEquals(1, left.step().orElseThrow().distance());
        assertEquals(StepWay.LEFT, left.step().orElseThrow().goes());
        Attack back = DIRECTED.toward(StepWay.BACK);
        assertEquals(0.5, back.hitAt());
        assertEquals(2, back.step().orElseThrow().distance());
        assertEquals(1.2, DIRECTED.usual().damage());
        assertTrue(back.choices().isEmpty());
        assertEquals(3, DIRECTED.variants().size());
    }

    @Test
    void aStepWithAWayOfItsOwnKeepsIt() {
        Attack fixed = attack(",\"step\":{\"distance\":1,\"way\":\"back\"}");
        assertEquals(StepWay.BACK, fixed.toward(StepWay.NONE).step().orElseThrow().goes());
        Attack plain = attack(",\"step\":{\"distance\":1}");
        assertEquals(StepWay.FORWARD, plain.usual().step().orElseThrow().goes());
    }

    @Test
    void withoutTheFieldsNothingIsThere() {
        Attack plain = attack("");
        assertSame(plain, plain.usual());
        var json = Attack.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().getAsJsonObject();
        assertFalse(json.has("step") || json.has("choices"));
        var moveset = new Moveset(false, 1, List.of(plain), Optional.empty(), Optional.empty(), 1);
        json = Moveset.CODEC.encodeStart(JsonOps.INSTANCE, moveset).getOrThrow().getAsJsonObject();
        assertFalse(json.has("full_combo"));
    }

    @Test
    void whatTheServerSendsArrivesUnchanged() throws Exception {
        Moveset sent = colossus();
        var tag = Moveset.CODEC.encodeStart(NbtOps.INSTANCE, sent).getOrThrow();
        assertEquals(sent, Moveset.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        for (int code = 0; code < 9; code++) {
            assertEquals(code, Steering.of(code).code());
        }
        assertEquals(Steering.NONE, Steering.of(9));
        assertEquals(Steering.NONE, Steering.of(-1));
    }

    @Test
    void errorsSayWhatIsWrong() {
        error(",\"step\":{\"distance\":-9}", "distance: must be");
        error(",\"step\":{\"distance\":1,\"from\":1}", "\"to\" must be after \"from\"");
        error(",\"step\":{\"distance\":1,\"way\":\"up\"}", "forward, back, left or right");
        error(",\"step\":{\"distance\":1,\"hight\":1}", "hight");
        error(",\"choices\":{\"usual\":\"left\",\"back\":{}}", "there is no choice \"left\"");
        error(",\"choices\":{\"back\":{}}", "usual");
        error(",\"choices\":{\"usual\":\"back\",\"back\":{\"demage\":1}}", "demage");
    }

    private static void error(String more, String expected) {
        var result =
                Attack.CODEC.parse(
                        JsonOps.INSTANCE, JsonParser.parseString("{" + SWING + more + "}"));
        String message = result.error().orElseThrow().message();
        assertTrue(message.contains(expected), message);
    }

    /** Whatever the player chooses, a balanced weapon stays as strong as it is. */
    @Test
    void everyChoiceCountsForTheBalance() throws Exception {
        assertTrue(colossus().balanced(), "" + colossus().comboDamagePerTime());
        Attack strong =
                attack(",\"choices\":{\"usual\":\"back\",\"back\":{},\"left\":{\"damage\":1.5}}");
        assertFalse(combo(strong).balanced());
        assertEquals(1.5, combo(strong).comboDamagePerTime(), 1.0E-9);
        Attack weak =
                attack(",\"choices\":{\"usual\":\"back\",\"back\":{},\"left\":{\"damage\":0.5}}");
        assertFalse(combo(weak).balanced());
        // The stronger one isn't always the better one: 2 in 2 against 1.5 in 1.
        Attack slow =
                attack(
                        ",\"choices\":{\"usual\":\"back\",\"back\":{\"damage\":2,\"duration\":2},"
                                + "\"left\":{\"damage\":1.5}}");
        assertEquals(1.5, DamagePerTime.most(List.of(slow)).ratio(), 1.0E-9);
        assertEquals(1, DamagePerTime.least(List.of(slow)).ratio(), 1.0E-9);
    }

    private static Moveset combo(Attack attack) {
        return new Moveset(false, 1, List.of(attack), Optional.empty(), Optional.empty(), 1);
    }

    /** As Minecraft counts: 0 is south, and turning right goes west. */
    @Test
    void waysAreAsThePlayerSeesThem() {
        near(new Vec3(0, 0, 1), StepWay.FORWARD.in(0));
        near(new Vec3(1, 0, 0), StepWay.LEFT.in(0));
        near(new Vec3(-1, 0, 0), StepWay.FORWARD.in(90));
        near(new Vec3(0, 0, -1), StepWay.RIGHT.in(90));
        near(Vec3.ZERO, StepWay.NONE.in(33));
    }

    private static void near(Vec3 expected, Vec3 way) {
        assertTrue(expected.distanceTo(way) < 1.0E-6, way.toString());
    }
}
