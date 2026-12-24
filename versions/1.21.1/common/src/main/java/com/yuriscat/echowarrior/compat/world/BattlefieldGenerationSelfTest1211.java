package com.yuriscat.echowarrior.compat.world;

import com.yuriscat.echowarrior.world.BattlefieldBiomePolicy;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BrushableBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Explicit test-server-only acceptance across real ticks and vanilla chunk generation/unloading. */
public final class BattlefieldGenerationSelfTest1211 {
    private static boolean armed;
    private static ServerLevel level;
    private static BattlefieldSavedData1211 original;
    private static BattlefieldSavedData1211 fixture;
    private static long started;
    private static int stage;
    private static BlockPos verifiedPlacement;
    private static final BlockPos ORIGIN = new BlockPos(7680000, 64, 7680000);
    private static final List<ChunkPos> generatedChunks = new ArrayList<>();

    private BattlefieldGenerationSelfTest1211() {}

    public static void arm() {
        if (Boolean.getBoolean("echo_warrior.battlefield_generation_test")) armed = true;
    }

    public static void tick(MinecraftServer server) {
        if (!armed) return;
        try {
            if (level == null) {
                level = server.overworld();
                original = BattlefieldSavedData1211.get(level);
                BattlefieldSystem1211.clear();
                fixture = new BattlefieldSavedData1211();
                level.getDataStorage().set("echo_warrior_battlefield_sites", fixture);
                verifyReuse(level.getGameTime());
                EchoWarrior1211.LOGGER.info("BATTLEFIELD HISTORY SELFTEST PASSED legacy=origin salvage=both-orders eviction=97 relay=reload biomes=registry+fallback");
                queue(ORIGIN, level.getGameTime(), true);
                started = level.getGameTime();
                stage = 0;
            }
            long now = level.getGameTime();
            require(now - started < 5000, "real generation/unload timed out");
            if (stage == 0) {
                if (fixture.replacementJobCount() != 0) return;
                require(fixture.findActiveByCenter(ORIGIN.asLong()) != null, "replacement prepared before excavation");
                fixture.removeBrushableAt(ORIGIN, now);
                require(fixture.replacementJobCount() == 0, "completion cannot enqueue a second relay");
                var site = fixture.nearestKnownActive(ORIGIN);
                require(site != null, "successor remains active");
                double dx = site.center().getX() - ORIGIN.getX();
                double dz = site.center().getZ() - ORIGIN.getZ();
                require(dx * dx + dz * dz >= 512 * 512 && dx * dx + dz * dz <= 1280 * 1280,
                        "replacement distance preserved");
                require(site.brushables().size() >= 6 && site.brushables().size() <= 9, "brushable count preserved");
                require(site.center().equals(verifiedPlacement), "registered site matches placement verified under its chunk tickets");
                ChunkPos center = new ChunkPos(site.center());
                for (int x = center.x - 1; x <= center.x + 1; x++) {
                    for (int z = center.z - 1; z <= center.z + 1; z++) generatedChunks.add(new ChunkPos(x, z));
                }
                stage = 1;
            } else if (stage == 1) {
                // No players/tickets are near this distant fixture. Real unload proves lease release.
                for (ChunkPos chunk : generatedChunks) {
                    if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null) return;
                }
                require(fixture.activeSites().size() == 1 && fixture.replacementJobCount() == 0,
                        "unload does not duplicate or lose saved site");
                BattlefieldSystem1211.clear();
                fixture = new BattlefieldSavedData1211();
                level.getDataStorage().set("echo_warrior_battlefield_sites", fixture);
                queue(ORIGIN, now, false);
                for (int x = 9997; x <= 10002; x++) {
                    for (int z = 9997; z <= 10002; z++) {
                        if (x == 10000 && z == 10000) continue;
                        BlockPos occupied = new BlockPos(x * 768 + 384, 64, z * 768 + 384);
                        var region = fixture.prepareForcedRegion(level, new ChunkPos(occupied));
                        fixture.activate(region.key(), occupied, occupied, "roman", List.of(occupied));
                    }
                }
                stage = 2;
                started = now;
            } else if (stage == 2 && now - started >= 40) {
                var dormant = fixture.nextReadyReplacement(Long.MAX_VALUE);
                require(dormant != null && dormant.readyAt() >= started + 1200 && dormant.attempts() == 1,
                        "fully occupied search area sleeps without dropping old job");
                require(fixture.replacementJobCount() == 1, "dormant job preserved");
                for (ChunkPos chunk : generatedChunks) {
                    require(level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null, "occupied search did not load chunks");
                }
                BattlefieldSystem1211.clear();
                level.getDataStorage().set("echo_warrior_battlefield_sites", original);
                EchoWarrior1211.LOGGER.info("BATTLEFIELD GENERATION SELFTEST PASSED replacement=actual distance=preserved unload=actual crowded=backoff");
                reset();
            }
        } catch (RuntimeException | Error error) {
            if (level != null && original != null) {
                BattlefieldSystem1211.clear();
                level.getDataStorage().set("echo_warrior_battlefield_sites", original);
            }
            reset();
            throw error;
        }
    }

    // The production owner releases its temporary tickets when this attempt returns. Inspect while it owns them.
    static void verifyPlaced(BattlefieldSavedData1211 data, BlockPos center) {
        if (!armed || data != fixture) return;
        var site = data.findActiveByCenter(center.asLong());
        require(site != null, "placed site registered before verification");
        for (BlockPos pos : site.brushables()) {
            var chunk = level.getChunkSource().getChunkNow(Math.floorDiv(pos.getX(), 16), Math.floorDiv(pos.getZ(), 16));
            require(chunk != null, "owned FULL chunk available for " + pos);
            require(chunk.getBlockState(pos).getBlock() instanceof BrushableBlock, "actual brushable at " + pos);
        }
        verifiedPlacement = center;
    }

    private static BattlefieldSavedData1211 roundTrip(BattlefieldSavedData1211 data) {
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        return BattlefieldSavedData1211.load(saved, level.registryAccess());
    }

    private static void verifyLegacySite(long now) {
        var data = new BattlefieldSavedData1211();
        var region = data.prepareForcedRegion(level, new ChunkPos(0, 0));
        data.activate(region.key(), BlockPos.ZERO, BlockPos.ZERO, "roman", List.of(BlockPos.ZERO));
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        saved.getList("Regions", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove("Brushables");
        saved.remove("RelayedSites");
        data = BattlefieldSavedData1211.load(saved, level.registryAccess());
        data = roundTrip(data);
        var removed = data.removeBrushableAt(BlockPos.ZERO, now);
        require(removed != null && removed.relicCompleted() && data.hasPendingRelay(0L),
                "legacy relic-only site at packed zero completes after reload");
        data.retryReplacement(0L, now + 20);
        data = roundTrip(data);
        var retry = data.nextReadyReplacement(now + 20);
        require(data.nextReadyReplacement(now + 19) == null && retry != null && retry.attempts() == 1
                && retry.originCenter() == 0L, "relay retry deadline and attempt survive reload");
    }

    private static void verifyCompletedSite(long now, boolean relicFirst) {
        var data = new BattlefieldSavedData1211();
        var region = data.prepareForcedRegion(level, new ChunkPos(0, 0));
        BlockPos relic = new BlockPos(-1, 0, -1);
        BlockPos other = BlockPos.ZERO.west();
        data.activate(region.key(), BlockPos.ZERO, relic, "roman", List.of(relic, other));
        BlockPos first = relicFirst ? relic : other;
        var removed = data.removeBrushableAt(first, now);
        require(removed != null && removed.relicCompleted() == relicFirst && removed.remaining().size() == 1,
                "removal across negative region boundary");
        data = roundTrip(data);
        require((data.findSalvageByCenter(0L) != null) == relicFirst && data.removeBrushableAt(first, now) == null,
                "only relic removal starts salvage, duplicate removal ignored");
        var last = data.removeBrushableAt(relicFirst ? other : relic, now + 1);
        require(last != null && last.relicCompleted() != relicFirst && last.remaining().isEmpty(),
                "last block completes exactly once");
        data = roundTrip(data);
        require(data.replacementJobCount() == 1 && data.findSalvageByCenter(0L) == null
                && data.findActiveByCenter(0L) == null, "cleared site preserves one relay and no compass target");
        require(!data.isFarEnoughFromKnownSites(new BlockPos(-511, 200, 0), 512)
                && data.isFarEnoughFromKnownSites(BlockPos.ZERO.east(512), 512)
                && !data.isFarEnoughFromKnownSites(new BlockPos(362, 0, -362), 512)
                && data.isFarEnoughFromKnownSites(new BlockPos(363, 0, -362), 512),
                "horizontal completed site spacing survives reload, relic first=" + relicFirst);
    }

    private static void verifyHistoryLimit(long now) {
        var data = new BattlefieldSavedData1211();
        UUID first = new UUID(0, 1);
        UUID second = new UUID(0, 2);
        int stride = BattlefieldSavedData1211.REGION_CHUNKS * 16;
        for (int index = 0; index <= 96; index++) {
            BlockPos center = BlockPos.ZERO.east(index * stride);
            var region = data.prepareForcedRegion(level, new ChunkPos(index * BattlefieldSavedData1211.REGION_CHUNKS, 0));
            data.activate(region.key(), center, center, "roman", List.of(center, center.east()));
            data.removeBrushableAt(center, now + index);
            data.completeReplacement(center.asLong());
            if (index == 0) data.setSalvageTracker(first, center);
            if (index == 1) data.setSalvageTracker(second, center);
            if (index == 95) {
                data = roundTrip(data);
                require(data.salvageCenter(first).orElseThrow() == 0L && data.findSalvageByCenter(0L) != null
                        && !data.isFarEnoughFromKnownSites(BlockPos.ZERO, 512), "96 sites retain oldest salvage");
            }
        }
        data = roundTrip(data);
        BlockPos retained = BlockPos.ZERO.east(stride);
        require(data.salvageCenter(first).isEmpty() && data.findSalvageByCenter(0L) == null
                && data.isFarEnoughFromKnownSites(BlockPos.ZERO, 512), "97th site expires oldest salvage and tracker");
        require(data.salvageCenter(second).orElseThrow() == retained.asLong()
                && data.findSalvageByCenter(retained.asLong()) != null
                && !data.isFarEnoughFromKnownSites(retained, 512), "eviction preserves next site and tracker");
    }

    private static void verifyBiomes() {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        require(BattlefieldSystem1211.eligibleBiome(biomes.getHolderOrThrow(Biomes.PLAINS))
                && BattlefieldSystem1211.eligibleBiome(biomes.getHolderOrThrow(Biomes.BADLANDS)), "vanilla battlefield tag loaded");
        for (var key : List.of(Biomes.OCEAN, Biomes.RIVER, Biomes.DEEP_DARK, Biomes.NETHER_WASTES, Biomes.THE_END)) {
            require(!BattlefieldSystem1211.eligibleBiome(biomes.getHolderOrThrow(key)), "excluded vanilla biome " + key);
        }
        require(BattlefieldBiomePolicy.additionalLand("terralith", true, false, false)
                && BattlefieldBiomePolicy.additionalLand("regions_unexplored", true, false, false)
                && !BattlefieldBiomePolicy.additionalLand("minecraft", true, false, false)
                && !BattlefieldBiomePolicy.additionalLand("example", false, false, false)
                && !BattlefieldBiomePolicy.additionalLand("example", true, true, false)
                && !BattlefieldBiomePolicy.additionalLand("example", true, false, true), "modded Overworld land fallback");
        require(!BattlefieldBiomePolicy.additionalLand("example", true, true, true),
                "conflicting river and ocean tags cannot opt in through the land fallback");
    }

    private static void verifyReuse(long now) {
        verifyBiomes();
        verifyLegacySite(now);
        verifyCompletedSite(now, true);
        verifyCompletedSite(now, false);
        verifyHistoryLimit(now);
        for (int distance : new int[]{896, 897}) {
            var data = new BattlefieldSavedData1211();
            for (BlockPos center : List.of(ORIGIN, ORIGIN.offset(distance, 0, 0))) {
                var region = data.prepareForcedRegion(level, new ChunkPos(center));
                data.activate(region.key(), center, center, "roman", List.of(center));
            }
            data.enterSite(ORIGIN, now);
            require(data.replacementJobCount() == (distance == 896 ? 0 : 1), "reuse radius includes 896 only");
            data.completeReplacement(ORIGIN.asLong());
            data = roundTrip(data);
            data.enterSite(ORIGIN, now + 1);
            data.removeBrushableAt(ORIGIN, now + 2);
            require(data.replacementJobCount() == 0, "later arrivals and completion reuse the recorded handoff");
        }
    }

    private static void queue(BlockPos origin, long now, boolean enter) {
        var region = fixture.prepareForcedRegion(level, new ChunkPos(origin));
        fixture.activate(region.key(), origin, origin, "roman", List.of(origin));
        if (enter) {
            fixture.enterSite(origin, now);
            fixture.enterSite(origin, now + 1);
        } else {
            fixture.removeBrushableAt(origin, now);
        }
        fixture.markPlaced(now - 600);
        require(fixture.replacementJobCount() == 1, "actual completion queues one replacement");
    }

    private static void reset() {
        armed = false;
        verifiedPlacement = null;
        level = null;
        fixture = null;
        original = null;
        generatedChunks.clear();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Battlefield generation acceptance: " + message);
    }
}
