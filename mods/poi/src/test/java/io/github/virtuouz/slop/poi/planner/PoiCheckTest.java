package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PoiCheckTest {
    private static final PrintStream NOWHERE = new PrintStream(OutputStream.nullOutputStream());

    @TempDir Path folder;

    @Test
    void theTollhouseHasItsClueInEveryPlan() throws IOException {
        PoiCheck.Report report = check("ninth_tollhouse", 1000, "", s -> s);
        assertEquals(java.util.List.of(), report.codes());
        assertEquals(1000, plans(report, "ninth_tollhouse"));
    }

    @Test
    void theIllagerRoomsFitAnotherHouse() throws IOException {
        PoiCheck.Report report = check("watch_house", 300, "", s -> s);
        assertTrue(report.clean());
        assertEquals(300, plans(report, "watch_house"));
    }

    /** The mistake that the trial's first four versions had, and what to do about it. */
    @Test
    void aGoalThatCanNeverLieInTheCellarIsExplained() throws IOException {
        PoiCheck.Report report =
                check(
                        "ninth_tollhouse",
                        50,
                        "poi/ninth_tollhouse.json",
                        s -> s.replaceFirst("(\"up\": \\{\\s*\"max\": )0", "$11"));
        assertEquals(0, plans(report, "ninth_tollhouse"));
        assertTrue(
                report.findings().stream()
                        .anyMatch(f ->
                                f.code().equals("P-101") && f.hint().contains("floors.up to 0")),
                report.findings().toString());
        assertFalse(report.clean());
    }

    @Test
    void aBlockThatDoesNotExistIsFound() throws IOException {
        PoiCheck.Report report =
                check(
                        "ninth_tollhouse",
                        1,
                        "style/ninth_tollhouse/toll_timber.json",
                        s -> s.replace("minecraft:calcite", "minecraft:calcitt"));
        assertTrue(report.codes().contains("R-101"), report.findings().toString());
        assertTrue(report.findings().get(0).message().contains("calcitt"));
    }

    @Test
    void aFileThatCannotBeReadSaysWhy() throws IOException {
        PoiCheck.Report report =
                check(
                        "ninth_tollhouse",
                        1,
                        "purpose/ninth_tollhouse/tollhouse.json",
                        s -> s.replace("\"main_route\"", "\"main_raute\""));
        assertTrue(report.codes().contains("R-104"), report.findings().toString());
        assertTrue(report.findings().get(0).message().contains("main_raute"));
    }

    @Test
    void aClueThatNoRoomHasIsFound() throws IOException {
        PoiCheck.Report report =
                check(
                        "ninth_tollhouse",
                        20,
                        "room/ninth_tollhouse/confiscated.json",
                        s ->
                                s.replace(
                                        "slop_places:ninth_tollhouse/delivery_mark",
                                        "slop_poi:chest"));
        assertTrue(report.codes().contains("D-101"), report.findings().toString());
    }

    private static int plans(PoiCheck.Report report, String family) {
        return report.numbers().getAsJsonObject("slop_places:" + family).get("plans").getAsInt();
    }

    /** A copy of the family with one file changed. */
    @Test
    void aTrialWithAnUnknownMobIsRefused() throws IOException {
        PoiCheck.Report report =
                check(
                        "weavers_prospect",
                        1,
                        "trial/weavers_prospect/brood.json",
                        s -> s.replace("minecraft:cave_spider", "minecraft:cave_spidre"));
        assertFalse(report.clean());
        assertTrue(report.findings().toString().contains("there is no mob minecraft:cave_spidre"));
    }

    @Test
    void aTrialSpawnerThatNamesNoTrialIsRefused() throws IOException {
        PoiCheck.Report report =
                check(
                        "weavers_prospect",
                        1,
                        "piece/weavers_prospect/brood.json",
                        s -> s.replaceFirst(",\\s*\"trial\": \"[^\"]*\"", ""));
        assertFalse(report.clean());
        assertTrue(report.findings().toString().contains("trial"), report.findings().toString());
    }

    @Test
    void aBossLargerThanItsRoomIsRefused() throws IOException {
        PoiCheck.Report report =
                check(
                        "weavers_prospect",
                        1,
                        "room/weavers_prospect/web_den.json",
                        s ->
                                s.replaceFirst(
                                        "\"inside\": \\{",
                                        "\"inside\": {\"boss\": {\"id\": \"slop_poi_test:boss\","
                                                + " \"width\": 15, \"length\": 15, \"height\": 9},"));
        assertFalse(report.clean());
        assertTrue(report.findings().toString().contains("the room is never that large"));
    }

    private PoiCheck.Report check(
            String family, int seeds, String file, UnaryOperator<String> change)
            throws IOException {
        PoiCheck.copy(FamilyPacks.folder(family), folder.resolve(family));
        Path pack = folder.resolve(family).resolve("pack");
        if (!file.isEmpty()) {
            Path changed = pack.resolve("data/slop_places/slop_poi").resolve(file);
            String before = Files.readString(changed);
            String after = change.apply(before);
            assertFalse(before.equals(after), "nothing was changed in " + file);
            Files.writeString(changed, after);
        }
        return PoiCheck.run(
                new PoiCheck.Options(pack, "", 0, seeds, 0, false, folder.resolve("out")), NOWHERE);
    }
}
