package io.github.virtuouz.slop.armor.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.trim.OresMessage;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.GearChances;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code config/slop_armor.json}.
 *
 * @param version of the file, which {@link #UPGRADE} goes by
 * @param enabled off, nothing new is rolled; what has a roll keeps it
 * @param chances how often armor rolls, by where it comes from
 * @param excluded item IDs and mod IDs that never roll
 * @param trims what armor trims do
 * @param weight what light and heavy armor change with the combat engine
 * @param freePieces whether loot and benches give our own pieces that belong to no set
 * @param gemChests loot tables, mostly of chests, and the table with gems that each also rolls
 */
public record ArmorConfig(
        int version,
        boolean enabled,
        Found found,
        Effects effects,
        GearChances chances,
        List<String> excluded,
        int gemsPerPiece,
        int rerollMaterials,
        int rerollLevels,
        WeightSettings weight,
        Trims trims,
        boolean freePieces,
        Map<ResourceLocation, ResourceLocation> gemChests) {
    /**
     * What is found, in five steps: like iron, diamond and netherite, and two that are better.
     *
     * @param raisedArmor armor points a piece of the fourth step has more than the item itself
     * @param bestArmor the same for the fifth
     * @param weights how often each step comes up where several fit
     * @param bossChance how often one of the strongest bosses, which may give the best weapons,
     *     also gives armor of the last two steps
     * @param deepChests loot tables that may hold a piece of them
     * @param deepChestChance how often they do
     */
    public record Found(
            double raisedArmor,
            double bestArmor,
            List<Integer> weights,
            double bossChance,
            List<ResourceLocation> deepChests,
            double deepChestChance) {
        static final Found DEFAULT =
                new Found(
                        0.5,
                        1,
                        List.of(40, 30, 20, 8, 2),
                        0.1,
                        List.of(
                                ResourceLocation.withDefaultNamespace("chests/ancient_city"),
                                ResourceLocation.withDefaultNamespace("chests/bastion_treasure"),
                                ResourceLocation.withDefaultNamespace("chests/end_city_treasure")),
                        0.01);

        private static final Codec<Found> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "raised_armor",
                                                        Codec.doubleRange(0, 10),
                                                        DEFAULT.raisedArmor)
                                                .forGetter(Found::raisedArmor),
                                        Settings.setting(
                                                        "best_armor",
                                                        Codec.doubleRange(0, 10),
                                                        DEFAULT.bestArmor)
                                                .forGetter(Found::bestArmor),
                                        Settings.setting(
                                                        "weights",
                                                        Codec.intRange(0, 1_000_000).listOf(5, 5),
                                                        DEFAULT.weights)
                                                .forGetter(Found::weights),
                                        Settings.setting(
                                                        "boss_chance",
                                                        Codec.doubleRange(0, 1),
                                                        DEFAULT.bossChance)
                                                .forGetter(Found::bossChance),
                                        Settings.setting(
                                                        "deep_chests",
                                                        ResourceLocation.CODEC.listOf(),
                                                        DEFAULT.deepChests)
                                                .forGetter(Found::deepChests),
                                        Settings.setting(
                                                        "deep_chest_chance",
                                                        Codec.doubleRange(0, 1),
                                                        DEFAULT.deepChestChance)
                                                .forGetter(Found::deepChestChance))
                                .apply(i, Found::new));

        /** What a step adds to the item's own armor points. */
        double armor(int step) {
            return step >= 5 ? bestArmor : step == 4 ? raisedArmor : 0;
        }
    }

    /**
     * @param armor the armor points that shares of effects are parts of: a share of 0.04 costs 0.04
     *     times this
     * @param maxShare the most all effects of a piece take together
     * @param stillSeconds how long somebody stands before it counts as standing still
     * @param fallBlocks how deep a fall has to be for effects of landing
     * @param heavyHit the part of the health a hit has to take for effects of heavy hits
     */
    public record Effects(
            double armor,
            double maxShare,
            double stillSeconds,
            double fallBlocks,
            double heavyHit) {
        static final Effects DEFAULT = new Effects(5, 0.12, 1, 4, 0.2);

        private static final Codec<Effects> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "armor",
                                                        Codec.doubleRange(0, 100),
                                                        DEFAULT.armor)
                                                .forGetter(Effects::armor),
                                        Settings.setting(
                                                        "max_share",
                                                        Codec.doubleRange(0, 0.9),
                                                        DEFAULT.maxShare)
                                                .forGetter(Effects::maxShare),
                                        Settings.setting(
                                                        "still_seconds",
                                                        Codec.doubleRange(0.05, 60),
                                                        DEFAULT.stillSeconds)
                                                .forGetter(Effects::stillSeconds),
                                        Settings.setting(
                                                        "fall_blocks",
                                                        Codec.doubleRange(0.5, 256),
                                                        DEFAULT.fallBlocks)
                                                .forGetter(Effects::fallBlocks),
                                        Settings.setting(
                                                        "heavy_hit",
                                                        Codec.doubleRange(0, 1),
                                                        DEFAULT.heavyHit)
                                                .forGetter(Effects::heavyHit))
                                .apply(i, Effects::new));
    }

    /**
     * @param enabled off, trims only look good, as without this mod
     * @param disabled patterns that do nothing
     * @param mostLogs of one tree, whatever its trim's file says
     * @param mostOresShown at once
     * @param searchBlocks how many blocks a player's search for ores reads in a tick
     */
    public record Trims(
            boolean enabled,
            List<ResourceLocation> disabled,
            int mostLogs,
            int mostOresShown,
            int searchBlocks) {
        static final Trims DEFAULT = new Trims(true, List.of(), 160, 32, 4096);

        private static final Codec<Trims> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                                .forGetter(Trims::enabled),
                                        Settings.setting(
                                                        "disabled",
                                                        ResourceLocation.CODEC.listOf(),
                                                        DEFAULT.disabled)
                                                .forGetter(Trims::disabled),
                                        Settings.setting(
                                                        "most_logs",
                                                        Codec.intRange(0, 4096),
                                                        DEFAULT.mostLogs)
                                                .forGetter(Trims::mostLogs),
                                        Settings.setting(
                                                        "most_ores_shown",
                                                        Codec.intRange(0, OresMessage.MOST),
                                                        DEFAULT.mostOresShown)
                                                .forGetter(Trims::mostOresShown),
                                        Settings.setting(
                                                        "search_blocks",
                                                        Codec.intRange(1, 65536),
                                                        DEFAULT.searchBlocks)
                                                .forGetter(Trims::searchBlocks))
                                .apply(i, Trims::new));

        public boolean allows(ResourceLocation pattern) {
            return enabled && !disabled.contains(pattern);
        }
    }

    /**
     * Version 1 calls {@code found} what was {@code tiers} before. Version 2 turns {@code
     * free_pieces} on, as they have looks of their own.
     */
    static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(2, Set.of("free_pieces"), 2, ArmorConfig::change);

    private static void change(JsonObject file) {
        if (!(file.remove("tiers") instanceof JsonObject found) || file.has("found")) {
            return;
        }
        rename(found, "tier_4_armor", "raised_armor");
        rename(found, "tier_5_armor", "best_armor");
        file.add("found", found);
    }

    private static void rename(JsonObject file, String before, String now) {
        JsonElement value = file.remove(before);
        if (value != null) {
            file.add(now, value);
        }
    }

    public static final ArmorConfig DEFAULT =
            new ArmorConfig(
                    UPGRADE.version(),
                    true,
                    Found.DEFAULT,
                    Effects.DEFAULT,
                    GearChances.DEFAULT,
                    List.of(),
                    2,
                    8,
                    10,
                    WeightSettings.DEFAULT,
                    Trims.DEFAULT,
                    true,
                    usualGemChests());

    public static final Codec<ArmorConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("config_version", Codec.INT, DEFAULT.version)
                                            .forGetter(ArmorConfig::version),
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(ArmorConfig::enabled),
                                    Settings.setting("found", Found.CODEC, DEFAULT.found)
                                            .forGetter(ArmorConfig::found),
                                    Settings.setting("effects", Effects.CODEC, DEFAULT.effects)
                                            .forGetter(ArmorConfig::effects),
                                    GearChances.CODEC.forGetter(ArmorConfig::chances),
                                    Settings.setting(
                                                    "excluded",
                                                    Codec.STRING.listOf(),
                                                    DEFAULT.excluded)
                                            .forGetter(ArmorConfig::excluded),
                                    Settings.setting(
                                                    "gems_per_piece",
                                                    Codec.intRange(0, 4),
                                                    DEFAULT.gemsPerPiece)
                                            .forGetter(ArmorConfig::gemsPerPiece),
                                    Settings.setting(
                                                    "reroll_materials",
                                                    Codec.intRange(1, 64),
                                                    DEFAULT.rerollMaterials)
                                            .forGetter(ArmorConfig::rerollMaterials),
                                    // Above 38 the anvil's screen would say "Too Expensive".
                                    Settings.setting(
                                                    "reroll_levels",
                                                    Codec.intRange(0, 38),
                                                    DEFAULT.rerollLevels)
                                            .forGetter(ArmorConfig::rerollLevels),
                                    Settings.setting("weight", WeightSettings.CODEC, DEFAULT.weight)
                                            .forGetter(ArmorConfig::weight),
                                    Settings.setting("trims", Trims.CODEC, DEFAULT.trims)
                                            .forGetter(ArmorConfig::trims),
                                    Settings.setting("free_pieces", Codec.BOOL, DEFAULT.freePieces)
                                            .forGetter(ArmorConfig::freePieces),
                                    Settings.setting(
                                                    "gem_chests",
                                                    Codec.unboundedMap(
                                                            ResourceLocation.CODEC,
                                                            ResourceLocation.CODEC),
                                                    DEFAULT.gemChests)
                                            .forGetter(ArmorConfig::gemChests))
                            .apply(i, ArmorConfig::new));

    /** Each place has gems made of what is found there. */
    private static Map<ResourceLocation, ResourceLocation> usualGemChests() {
        Map<ResourceLocation, ResourceLocation> chests = new TreeMap<>();
        chests.put(chest("ancient_city"), SlopArmor.id("gems/deep"));
        chests.put(chest("bastion_treasure"), SlopArmor.id("gems/deep"));
        chests.put(chest("end_city_treasure"), SlopArmor.id("gems/deep"));
        chests.put(chest("stronghold_library"), SlopArmor.id("gems/deep"));
        chests.put(chest("abandoned_mineshaft"), SlopArmor.id("gems/webs"));
        chests.put(chest("desert_pyramid"), SlopArmor.id("gems/tombs"));
        chests.put(chest("simple_dungeon"), SlopArmor.id("gems/bones"));
        chests.put(chest("nether_bridge"), SlopArmor.id("gems/bones"));
        chests.put(chest("pillager_outpost"), SlopArmor.id("gems/raiders"));
        chests.put(chest("jungle_temple"), SlopArmor.id("gems/raiders"));
        chests.put(chest("woodland_mansion"), SlopArmor.id("gems/gallows"));
        chests.put(chest("shipwreck_treasure"), SlopArmor.id("gems/gallows"));
        chests.put(chest("bastion_other"), SlopArmor.id("gems/blood"));
        return Collections.unmodifiableMap(chests);
    }

    private static ResourceLocation chest(String name) {
        return ResourceLocation.withDefaultNamespace("chests/" + name);
    }

    private static ConfigFile<ArmorConfig> file;

    public static ConfigFile<ArmorConfig> file() {
        return file;
    }

    static void register() {
        file = ConfigFile.register(SlopArmor.MOD_ID, CODEC, DEFAULT, UPGRADE);
    }
}
