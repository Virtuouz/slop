package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** What a mod about luck is asked, and that nothing changes without one. */
public final class FortuneGameTest implements FabricGameTest {
    private static final ResourceLocation TABLE =
            ResourceLocation.withDefaultNamespace("chests/simple_dungeon");

    /** Writes down what is drawn while a test listens, and uses one random number for it. */
    static final class Listener implements GearMod, GearDraw {
        static List<String> heard;

        @Override
        public ResourceKey<Registry<Loaded<EffectData>>> effects() {
            return new TestGear().effects();
        }

        @Override
        public List<GearPiece> worn(Player player) {
            return List.of();
        }

        @Override
        public Optional<GearDraw> draw() {
            return heard == null ? Optional.empty() : Optional.of(this);
        }

        @Override
        public void draw(
                ItemStack stack,
                GearSource source,
                HolderLookup.Provider registries,
                RandomSource random) {
            heard.add(stack + " " + source + " " + random.nextLong());
        }

        @Override
        public boolean isGear(ItemStack ingredient) {
            return false;
        }
    }

    private record Rolled(List<String> items, List<String> drawn) {}

    private static Rolled roll(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, TABLE));
        List<String> items = new ArrayList<>();
        List<String> drawn = new ArrayList<>();
        Listener.heard = drawn;
        level.random.setSeed(490);
        try {
            table.getRandomItems(
                    new LootParams.Builder(level)
                            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(LootContextParamSets.CHEST),
                    490,
                    stack -> items.add(stack.toString()));
        } finally {
            Listener.heard = null;
        }
        return new Rolled(items, drawn);
    }

    /** One draw for each item, in order, each with the next of the world's random numbers. */
    private static void asEver(GameTestHelper helper, Rolled rolled) {
        RandomSource random = RandomSource.create(490);
        List<String> wanted =
                rolled.items.stream().map(item -> item + " CHEST " + random.nextLong()).toList();
        helper.assertTrue(
                rolled.items.size() > 3 && rolled.drawn.equals(wanted),
                "Drawn " + rolled.drawn + " instead of " + wanted);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune")
    public void withoutAModFindsAreAsEver(GameTestHelper helper) {
        helper.assertFalse(Fortune.isProvided(), "The core has none itself");
        Rolled usual = roll(helper);
        asEver(helper, usual);
        try {
            Fortune.provide(new Provider(Optional.empty()));
            helper.assertTrue(usual.equals(roll(helper)), "No answer changes nothing");
        } finally {
            Fortune.provide(null);
        }
        helper.succeed();
    }

    private record Provider(Optional<Fortune.Finds> finds) implements Fortune.Provider {
        static Fortune.Site asked;
        static MobSpawnType reason;

        @Override
        public Optional<Fortune.Finds> finds(Fortune.Site site) {
            asked = site;
            return finds;
        }

        @Override
        public Optional<ToDoubleFunction<String>> tiers(
                ServerLevel level, BlockPos pos, MobSpawnType how) {
            reason = how;
            return Optional.of(tier -> 2);
        }
    }

    private record Same(ItemStack stack) implements Fortune.Finds {
        @Override
        public ItemStack find(ItemStack found, RandomSource random) {
            if (stack == null) {
                throw new IllegalStateException("On purpose");
            }
            return stack;
        }

        @Override
        public ScoreRange score(Optional<ScoreRange> asked, RandomSource random) {
            return asked.orElseThrow();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune")
    public void aModDecidesAboutEachFind(GameTestHelper helper) {
        Rolled usual = roll(helper);
        try {
            Fortune.provide(new Provider(Optional.of(new Same(new ItemStack(Items.BREAD)))));
            Rolled bread = roll(helper);
            helper.assertTrue(
                    bread.items.size() == usual.items.size()
                            && bread.items.stream().allMatch("1 minecraft:bread"::equals)
                            && bread.drawn.isEmpty(),
                    "Is " + bread);
            helper.assertTrue(
                    TABLE.equals(Provider.asked.table())
                            && Vec3.ZERO.equals(Provider.asked.origin())
                            && Provider.asked.opener() == null,
                    "Asked with " + Provider.asked);
            Fortune.provide(new Provider(Optional.of(new Same(null))));
            helper.assertTrue(roll(helper).items.equals(usual.items), "A mistake loses items");
        } finally {
            Fortune.provide(null);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune")
    public void aMobRemembersHowItCameUntilItIsThere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(pos, 0, 0);
        helper.assertTrue(Fortune.tiers(level, zombie).isEmpty(), "Nobody is asked");
        try {
            Fortune.provide(new Provider(Optional.empty()));
            helper.assertTrue(Fortune.tiers(level, zombie).isEmpty(), "Nobody knows how it came");
            // Never a baby on a chicken, which would be saved with the chicken only.
            zombie.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(pos),
                    MobSpawnType.CHUNK_GENERATION,
                    new Zombie.ZombieGroupData(false, false));
            // As the game does with the mobs of a new chunk.
            CompoundTag saved = new CompoundTag();
            zombie.save(saved);
            Zombie read = (Zombie) EntityType.create(saved, level).orElseThrow();
            helper.assertTrue(
                    Fortune.tiers(level, read).orElseThrow().applyAsDouble("iron") == 2,
                    "Not asked");
            helper.assertTrue(
                    Provider.reason == MobSpawnType.CHUNK_GENERATION, "Is " + Provider.reason);
            level.addFreshEntity(read);
            helper.assertTrue(Fortune.tiers(level, read).isEmpty(), "It is there already");
            read.discard();
        } finally {
            Fortune.provide(null);
        }
        helper.succeed();
    }

    /** A baby zombie in a new chunk may come on a chicken, and is saved with it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune")
    public void aRiderRemembersHowItCameToo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        List<Entity> read = new ArrayList<>();
        try {
            Fortune.provide(new Provider(Optional.empty()));
            Zombie zombie = null;
            for (int seed = 0; seed < 1000 && (zombie == null || !zombie.isPassenger()); seed++) {
                zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(pos, 0, 0);
                level.random.setSeed(seed);
                zombie.finalizeSpawn(
                        level,
                        level.getCurrentDifficultyAt(pos),
                        MobSpawnType.CHUNK_GENERATION,
                        new Zombie.ZombieGroupData(true, true));
            }
            helper.assertTrue(zombie.isPassenger(), "Never comes on a chicken");
            helper.assertTrue(!zombie.save(new CompoundTag()), "Is saved without its chicken");
            ProtoChunk chunk =
                    new ProtoChunk(
                            new ChunkPos(pos),
                            UpgradeData.EMPTY,
                            level,
                            level.registryAccess().registryOrThrow(Registries.BIOME),
                            null);
            // This one is in the world already, which made it forget. In a new chunk it isn't.
            Mobs.spawnedBy((Mob) zombie.getVehicle(), MobSpawnType.JOCKEY);
            chunk.addEntity(zombie.getVehicle());
            chunk.addEntity(zombie);
            zombie.getVehicle().discard();
            EntityType.loadEntitiesRecursive(chunk.getEntities(), level).forEach(read::add);
            helper.assertTrue(
                    read.size() == 2
                            && read.get(0) instanceof Chicken
                            && read.get(1) instanceof Zombie rider
                            && rider.getVehicle() == read.get(0),
                    "Read " + read);
            for (int i = 0; i < 2; i++) {
                Mob mob = (Mob) read.get(i);
                MobSpawnType came = i == 0 ? MobSpawnType.JOCKEY : MobSpawnType.CHUNK_GENERATION;
                Provider.reason = null;
                helper.assertTrue(Fortune.tiers(level, mob).isPresent(), "Not asked about " + mob);
                helper.assertTrue(Provider.reason == came, mob + " came by " + Provider.reason);
            }
            level.addFreshEntityWithPassengers(read.get(0));
            for (Entity mob : read) {
                helper.assertTrue(
                        Fortune.tiers(level, (Mob) mob).isEmpty(), mob + " is there already");
            }
        } finally {
            Fortune.provide(null);
            read.forEach(Entity::discard);
            level.random.setSeed(System.nanoTime());
        }
        helper.succeed();
    }
}
