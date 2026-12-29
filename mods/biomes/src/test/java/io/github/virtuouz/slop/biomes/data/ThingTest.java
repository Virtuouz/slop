package io.github.virtuouz.slop.biomes.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** The format of things, and what is said about mistakes in it. */
class ThingTest {
    private static Thing thing(String json) {
        return PartKind.THING.read(
                JsonParser.parseString(json.replace('\'', '"')).getAsJsonObject());
    }

    private static void mistake(String json, String message) {
        String told = assertThrows(Mistake.class, () -> thing(json)).getMessage();
        assertTrue(told.contains(message), told);
    }

    @Test
    void aNumberOrABlockCanStandForMany() {
        Thing brief = thing("{'trunk': {'height': 9, 'block': 'minecraft:oak_log'}}");
        Thing full =
                thing(
                        "{'trunk': {'height': {'min': 9, 'max': 9}, 'block': {'minecraft:oak_log': 1}}}");
        assertEquals(full, brief);
    }

    @Test
    void mistakesSayWhereAndWhat() {
        mistake("{'trunk': {'hight': 9}}", "trunk: unknown field: hight");
        mistake("{'trunk': {'height': 99}}", "trunk: height: 99 is not from 1 to 48");
        mistake("{'trunk': {'height': {'min': 9, 'max': 3}}}", "height: min is larger than max");
        mistake(
                "{'crown': {'shape': 'square'}}",
                "not one of round, flat, ragged, bare, wings: square");
        mistake("{'crown': {'block': {}}}", "crown: block: there is no block in it");
        mistake("{'rock': {}, 'crown': {}}", "a thing is one of these");
        mistake("{'rock': {'shape': 'arch', 'size': 30, 'width': 10}}", "reaches up to 37 blocks");
        mistake("{'piece': {'key': {'#': 'minecraft:stone'}, 'layers': [['#o']]}}", "what o is");
        mistake("{'piece': {'key': {}, 'layers': [[' ']]}}", "there is nothing in them");
    }

    @Test
    void aPartAloneIsNoThing() {
        assertFalse(thing("{'roots': {}}").stands());
        assertTrue(thing("{'crown': {}}").stands());
    }

    @Test
    void largeThingsAreKnown() {
        assertFalse(thing("{'trunk': {}, 'crown': {}}").large());
        assertTrue(thing("{'trunk': {'width': 9}, 'crown': {'size': 18}}").large());
    }
}
