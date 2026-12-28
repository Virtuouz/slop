package io.github.virtuouz.slop.magic.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.io.IOException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What a spell's file may say, and that whoever wrote a wrong one is told why. */
class SpellDataTest {
    private static final String HURT = "{'type':'slop_magic:hurt','blows':1}";

    @BeforeAll
    static void prepare() {
        Shipped.prepare();
    }

    private static String spell(String grows, String actions) {
        return ("{'sigil':'a:b','kind':'damage','color':'#FFFFFF','cooldown':1,'grows':"
                        + grows
                        + ",'actions':["
                        + actions
                        + "]}")
                .replace('\'', '"');
    }

    private static String bolt(String inside) {
        return "{'type':'slop_magic:bolt','speed':40,'range':20,'actions':[" + inside + "]}";
    }

    private static String area(int most, String inside) {
        return "{'type':'slop_magic:area','radius':3,'most':"
                + most
                + ",'actions':["
                + inside
                + "]}";
    }

    private static void refused(String json, String why) {
        var result = Shipped.read(Spell.CODEC, json);
        assertTrue(result.error().isPresent(), "Read: " + json);
        String message = result.error().get().message();
        assertTrue(message.contains(why), message);
    }

    @Test
    void theShippedSpellsReadAndKeepWhatTheySay() throws IOException {
        var spells = Shipped.all("spell", Spell.CODEC);
        var sigils = Shipped.all("sigil", io.github.virtuouz.slop.magic.impl.trace.Sigil.CODEC);
        assertEquals(9, spells.size());
        spells.forEach((name, spell) -> {
            assertTrue(sigils.containsKey(spell.sigil().getPath()), name + " has no sigil");
            // As it travels to players.
            var json = Spell.CODEC.encodeStart(JsonOps.INSTANCE, spell).getOrThrow();
            assertEquals(spell, Spell.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), name);
        });
    }

    @Test
    void aPlainOneIsRead() {
        assertTrue(Shipped.read(Spell.CODEC, spell("['damage']", bolt(HURT))).result().isPresent());
    }

    @Test
    void paintersAreOptionalAndMayBelongToAnotherMod() {
        String plain = spell("['damage']", bolt(HURT));
        assertTrue(Shipped.read(Spell.CODEC, plain).getOrThrow().painters().isEmpty());
        String custom = plain.replaceFirst("\\{", "{\"painters\":{\"bolt\":\"other:thorn\"},");
        assertEquals(
                "other:thorn",
                Shipped.read(Spell.CODEC, custom).getOrThrow().painters().get("bolt").toString());
        refused(custom.replace("other:thorn", "Not an ID"), "painters");
    }

    @Test
    void texturesAreOptionalAndMayBelongToAnotherPack() {
        String plain = spell("['damage']", bolt(HURT));
        assertTrue(Shipped.read(Spell.CODEC, plain).getOrThrow().texture().isEmpty());
        String painted = plain.replaceFirst("\\{", "{\"texture\":\"pack:iron\",");
        assertEquals(
                "pack:iron",
                Shipped.read(Spell.CODEC, painted).getOrThrow().texture().orElseThrow().toString());
        assertTrue(
                Shipped.read(Spell.CODEC, painted.replace("pack:iron", "Bad ID"))
                        .error()
                        .isPresent());
    }

    @Test
    void mistakesAreNamed() {
        refused(spell("['damage']", HURT), "needs somebody to act on");
        refused(spell("['time']", bolt(HURT)), "no action of this spell has any time");
        refused(spell("['damage']", ""), "but there are 0");
        refused(spell("['damage']", bolt("{'type':'slop_magic:hrut'}")), "slop_magic:hrut");
        refused(
                spell("['damage']", bolt("{'type':'slop_magic:hurt','blow':1}")),
                "unknown field blow");
        refused(
                spell(
                        "['time']",
                        "{'type':'slop_magic:grant','state':'slop_magic:split','seconds':1}"),
                "there is no slop_magic:split");
    }

    @Test
    void theyMayNotBeInsideEachOtherWithoutEnd() {
        String deep = HURT;
        for (int i = 0; i < Spell.MOST_DEEP - 1; i++) {
            deep = area(1, deep);
        }
        assertTrue(Shipped.read(Spell.CODEC, spell("['damage']", deep)).result().isPresent());
        refused(spell("['damage']", area(1, deep)), "at most 4");
    }

    @Test
    void theyMayNotReachTooManyAtOnce() {
        refused(spell("['damage']", area(32, area(32, HURT))), "1024 creatures at once");
        refused(spell("['damage']", area(33, HURT)), "33");
        String six = String.join(",", HURT, HURT, HURT, HURT, HURT, HURT);
        String four = String.join(",", bolt(six), bolt(six), bolt(six), bolt(six));
        refused(spell("['damage']", four), "there are 28");
    }
}
