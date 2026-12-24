package com.yuriscat.echowarrior.compat.world;

import com.yuriscat.echowarrior.world.BattlefieldBiomePolicy;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.tags.BiomeTags;
import net.minecraft.core.Holder;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.ModTags1211;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class BattlefieldSystem1211 {
    private static final int FORCED_ATTEMPTS_PER_REGION = 4;
    private static final int REPLACEMENT_IDEAL_ATTEMPTS = 8;
    private static final int REPLACEMENT_NORMAL_ATTEMPTS = 24;
    private static final int REPLACEMENT_WIDE_ATTEMPTS = 48;
    private static final int REPLACEMENT_IDEAL_MIN_DISTANCE = 640;
    private static final int REPLACEMENT_IDEAL_MAX_DISTANCE = 720;
    private static final int REPLACEMENT_NORMAL_MIN_DISTANCE = 512;
    private static final int REPLACEMENT_NORMAL_MAX_DISTANCE = 896;
    private static final int REPLACEMENT_WIDE_MAX_DISTANCE = 1024;
    private static final int REPLACEMENT_FALLBACK_MAX_DISTANCE = 1280;
    private static final Set<Long> PENDING_REGIONS = new HashSet<>();
    private static final Map<Long, Set<Long>> LOADED_REGION_CHUNKS = new HashMap<>();
    private static final Map<UUID, ForcedGenerationJob> FORCED_JOBS = new HashMap<>();
    private static int pendingCursor;
    // FULL chunks only, no block/entity ticking. Timeout is a fallback for abnormal teardown.
    private static final TicketType<ChunkPos> GENERATION_TICKET = TicketType.create(
            "echo_warrior_generation", Comparator.comparingLong(ChunkPos::toLong), 620);
    private static GenerationAttempt activeAttempt;

    private BattlefieldSystem1211() {
    }

    public static void noteChunk(ServerLevel level, LevelChunk chunk) {
        noteChunk(level, chunk, false);
    }

    public static void noteChunk(ServerLevel level, LevelChunk chunk, boolean newlyGenerated) {
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        reconcileLoadedChunk(level, chunk);
        // Suppress only our own temporary loads, never unrelated exploration during an async attempt.
        if (activeAttempt != null && activeAttempt.chunks.owns(chunk.getPos().toLong())) return;
        BattlefieldSavedData1211.RegionState state = BattlefieldSavedData1211.get(level)
                .noteNaturalChunkLoad(level, chunk.getPos(), newlyGenerated);
        if (state.status() == BattlefieldSavedData1211.Status.WAITING) {
            PENDING_REGIONS.add(state.key());
            LOADED_REGION_CHUNKS.computeIfAbsent(state.key(), ignored -> new HashSet<>())
                    .add(chunk.getPos().toLong());
        }
    }

    public static void forgetChunk(ServerLevel level, LevelChunk chunk) {
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        ChunkPos pos = chunk.getPos();
        long regionKey = ChunkPos.asLong(Math.floorDiv(pos.x, BattlefieldSavedData1211.REGION_CHUNKS),
                Math.floorDiv(pos.z, BattlefieldSavedData1211.REGION_CHUNKS));
        Set<Long> loaded = LOADED_REGION_CHUNKS.get(regionKey);
        if (loaded == null) return;
        loaded.remove(pos.toLong());
        if (loaded.isEmpty()) {
            LOADED_REGION_CHUNKS.remove(regionKey);
            PENDING_REGIONS.remove(regionKey);
        }
    }

    public static void markPlayerModified(ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(Level.OVERWORLD)) {
            BattlefieldSavedData1211.get(level).markPlayerModified(new ChunkPos(pos));
        }
    }

    public static void tick(MinecraftServer server) {
        BattlefieldGenerationSelfTest1211.tick(server);
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) return;
        long now = level.getGameTime();
        if (activeAttempt != null) {
            tickPreparedGeneration(server, level, now);
            return;
        }
        tickForcedGeneration(server, level);
        if (activeAttempt != null) return;
        if (now % 20L != 0L) return;
        BattlefieldSavedData1211 data = BattlefieldSavedData1211.get(level);
        tickReplacementGeneration(level, data, now);
        if (activeAttempt != null || PENDING_REGIONS.isEmpty() || now - data.lastPlacementTick() < 600L) return;

        Long[] queued = PENDING_REGIONS.toArray(Long[]::new);
        int checks = Math.min(8, queued.length);
        int start = Math.floorMod(pendingCursor, queued.length);
        pendingCursor = (start + checks) % queued.length;
        for (int offset = 0; offset < checks; offset++) {
            long key = queued[(start + offset) % queued.length];
            BattlefieldSavedData1211.RegionState state = data.region(key);
            if (state == null || state.status() != BattlefieldSavedData1211.Status.WAITING) {
                PENDING_REGIONS.remove(key);
                continue;
            }
            if (now < state.readyAt()) continue;
            ChunkPos candidate = chooseLoadedCandidate(level, key, state, now);
            if (candidate == null) continue;
            Placement placement = findAndPlace(level, data, state, candidate);
            if (placement == null) {
                data.defer(key, now + 200L);
                continue;
            }
            data.activate(key, placement.center, placement.relic, placement.culture.id(), placement.brushables);
            data.markPlaced(now);
            PENDING_REGIONS.remove(key);
            LOADED_REGION_CHUNKS.remove(key);
            EchoWarrior1211.LOGGER.info("Generated 1.21.1 battlefield ruin at {} with guaranteed relic block at {}.",
                    placement.center, placement.relic);
            break;
        }
    }

    public static void clear() {
        if (activeAttempt != null) {
            activeAttempt.chunks.close();
            activeAttempt = null;
        }
        PENDING_REGIONS.clear();
        LOADED_REGION_CHUNKS.clear();
        FORCED_JOBS.clear();
        pendingCursor = 0;
    }

    private static void tickReplacementGeneration(ServerLevel level, BattlefieldSavedData1211 data, long now) {
        BattlefieldSavedData1211.ReplacementJob job = data.nextReadyReplacement(now);
        if (job == null || now - data.lastPlacementTick() < 600L) return;
        BlockPos origin = BlockPos.of(job.originCenter());
        // This bounded region lookup needs no chunks. Crowded old worlds can keep their jobs dormant.
        if (!hasReplacementRegion(data, origin)) {
            data.retryReplacement(job.originCenter(), now + 1200L);
            return;
        }
        ReplacementDistance distance = replacementDistance(job.attempts());
        RandomSource random = RandomSource.create(job.seed() ^ (long)job.attempts() * 0x9E3779B97F4A7C15L);
        ChunkPos candidate = null;
        long originRegion = regionKey(new ChunkPos(origin));
        // Prefer a ready chunk among bounded samples. Keep the first available fallback for unexplored terrain.
        for (int sample = 0; sample < 8; sample++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double targetDistance = distance.minimum + random.nextDouble() * (distance.maximum - distance.minimum);
            int x = origin.getX() + (int)Math.round(Math.cos(angle) * targetDistance);
            int z = origin.getZ() + (int)Math.round(Math.sin(angle) * targetDistance);
            ChunkPos option = new ChunkPos(Math.floorDiv(x, 16), Math.floorDiv(z, 16));
            if (regionKey(option) == originRegion || !data.canUseReplacementRegion(option)) continue;
            if (level.getChunkSource().getChunkNow(option.x, option.z) != null) {
                candidate = option;
                break;
            }
            if (candidate == null) candidate = option;
        }
        if (candidate == null) {
            retryReplacement(data, job, now);
            return;
        }
        activeAttempt = new GenerationAttempt(level, candidate, origin, distance.minimum, distance.maximum,
                random, job, null, now);
    }

    private static long regionKey(ChunkPos chunk) {
        return ChunkPos.asLong(Math.floorDiv(chunk.x, BattlefieldSavedData1211.REGION_CHUNKS),
                Math.floorDiv(chunk.z, BattlefieldSavedData1211.REGION_CHUNKS));
    }

    private static boolean hasReplacementRegion(BattlefieldSavedData1211 data, BlockPos origin) {
        int size = BattlefieldSavedData1211.REGION_CHUNKS * 16;
        // Include the candidate chunk's local offset and rounding at the outer search boundary.
        int reach = REPLACEMENT_FALLBACK_MAX_DISTANCE + 32;
        long originRegion = regionKey(new ChunkPos(origin));
        for (int rx = Math.floorDiv(origin.getX() - reach, size); rx <= Math.floorDiv(origin.getX() + reach, size); rx++) {
            for (int rz = Math.floorDiv(origin.getZ() - reach, size); rz <= Math.floorDiv(origin.getZ() + reach, size); rz++) {
                if (ChunkPos.asLong(rx, rz) != originRegion && data.canUseReplacementRegion(
                        new ChunkPos(rx * BattlefieldSavedData1211.REGION_CHUNKS, rz * BattlefieldSavedData1211.REGION_CHUNKS))) return true;
            }
        }
        return false;
    }

    private static void retryReplacement(BattlefieldSavedData1211 data, BattlefieldSavedData1211.ReplacementJob job, long now) {
        // Persist the same job and seed. Failed terrain searches become less frequent, capped at ten seconds.
        long delay = Math.min(200L, 40L << Math.min(3, job.attempts() / 8));
        data.retryReplacement(job.originCenter(), now + delay);
    }

    private static void tickPreparedGeneration(MinecraftServer server, ServerLevel level, long now) {
        GenerationAttempt attempt = activeAttempt;
        if (attempt.level != level) {
            clear();
            return;
        }
        boolean finished = false;
        try {
            BattlefieldChunkPreparation1211.State state = attempt.chunks.tick(now);
            if (state == BattlefieldChunkPreparation1211.State.WAITING) return;
            finished = true;
            BattlefieldSavedData1211 data = BattlefieldSavedData1211.get(level);
            Placement placement = state == BattlefieldChunkPreparation1211.State.READY
                    ? tryPreparedAttempt(level, data, attempt) : null;
            if (attempt.replacement != null) {
                finishReplacement(level, data, attempt.replacement, placement, now);
            } else {
                finishForcedAttempt(server, level, data, attempt.forced, placement);
            }
        } catch (RuntimeException | Error failure) {
            finished = true;
            throw failure;
        } finally {
            if (finished) {
                attempt.chunks.close();
                activeAttempt = null;
            }
        }
    }

    private static Placement tryPreparedAttempt(ServerLevel level, BattlefieldSavedData1211 data, GenerationAttempt attempt) {
        BattlefieldSavedData1211.RegionState region = data.region(regionKey(attempt.candidate));
        if (attempt.replacement != null ? !data.canUseReplacementRegion(attempt.candidate)
                : region != null && region.status() == BattlefieldSavedData1211.Status.ACTIVE) return null;
        RandomSource random = attempt.random;
        for (int localAttempt = 0; localAttempt < 8; localAttempt++) {
            int x = attempt.candidate.getMinBlockX() + 2 + random.nextInt(12);
            int z = attempt.candidate.getMinBlockZ() + 2 + random.nextInt(12);
            double distance = horizontalDistanceSqr(attempt.origin, new BlockPos(x, attempt.origin.getY(), z));
            if (distance < attempt.minimumSqr || distance > attempt.maximumSqr) continue;
            int radius = 7 + random.nextInt(4);
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            BlockPos center = new BlockPos(x, surface, z);
            if (!isSafeSite(level, data, center, radius)) continue;
            Placement placement = placeSite(level, center, radius, random, anchor -> validAnchor(level, data, center, anchor)
                    && horizontalDistanceSqr(attempt.origin, anchor) >= attempt.minimumSqr
                    && horizontalDistanceSqr(attempt.origin, anchor) <= attempt.maximumSqr);
            if (placement != null) return placement;
        }
        return null;
    }

    private static void finishReplacement(ServerLevel level, BattlefieldSavedData1211 data,
                                           BattlefieldSavedData1211.ReplacementJob job, Placement placement, long now) {
        if (placement == null) {
            retryReplacement(data, job, now);
            return;
        }
        BattlefieldSavedData1211.RegionState prepared = data.prepareReplacementRegion(level, new ChunkPos(placement.center));
        data.activate(prepared.key(), placement.center, placement.relic, placement.culture.id(), placement.brushables);
        data.markPlaced(now);
        data.completeReplacement(job.originCenter());
        BattlefieldGenerationSelfTest1211.verifyPlaced(data, placement.center);
        PENDING_REGIONS.remove(prepared.key());
        LOADED_REGION_CHUNKS.remove(prepared.key());
        EchoWarrior1211.LOGGER.info(
                "Generated 1.21.1 replacement battlefield ruin at {} for source site {}; guaranteed relic block at {}.",
                placement.center, BlockPos.of(job.originCenter()), placement.relic);
    }

    private static ReplacementDistance replacementDistance(int attempts) {
        if (attempts < REPLACEMENT_IDEAL_ATTEMPTS) {
            return new ReplacementDistance(REPLACEMENT_IDEAL_MIN_DISTANCE, REPLACEMENT_IDEAL_MAX_DISTANCE);
        }
        if (attempts < REPLACEMENT_NORMAL_ATTEMPTS) {
            return new ReplacementDistance(REPLACEMENT_NORMAL_MIN_DISTANCE, REPLACEMENT_NORMAL_MAX_DISTANCE);
        }
        if (attempts < REPLACEMENT_WIDE_ATTEMPTS) {
            return new ReplacementDistance(REPLACEMENT_NORMAL_MIN_DISTANCE, REPLACEMENT_WIDE_MAX_DISTANCE);
        }
        return new ReplacementDistance(REPLACEMENT_NORMAL_MIN_DISTANCE, REPLACEMENT_FALLBACK_MAX_DISTANCE);
    }

    /** Starts a bounded, tick-spread admin generation job without leaving chunks force-loaded. */
    public static boolean requestForceGeneration(ServerLevel level, ServerPlayer requester,
                                                 int requested, int maximumDistance) {
        if (!level.dimension().equals(Level.OVERWORLD) || FORCED_JOBS.containsKey(requester.getUUID())) return false;
        BlockPos origin = requester.blockPosition();
        FORCED_JOBS.put(requester.getUUID(), new ForcedGenerationJob(requester.getUUID(), origin, requested,
                maximumDistance, forcedRegionCandidates(origin, maximumDistance)));
        return true;
    }

    private static List<RegionCandidate> forcedRegionCandidates(BlockPos origin, int maximumDistance) {
        int regionSize = BattlefieldSavedData1211.REGION_CHUNKS * 16;
        int originRegionX = Math.floorDiv(origin.getX(), regionSize);
        int originRegionZ = Math.floorDiv(origin.getZ(), regionSize);
        int radius = Math.max(1, (int)Math.ceil((double)maximumDistance / regionSize) + 1);
        List<RegionCandidate> regions = new ArrayList<>();
        for (int regionX = originRegionX - radius; regionX <= originRegionX + radius; regionX++) {
            for (int regionZ = originRegionZ - radius; regionZ <= originRegionZ + radius; regionZ++) {
                int centerX = regionX * regionSize + regionSize / 2;
                int centerZ = regionZ * regionSize + regionSize / 2;
                double distanceSqr = horizontalDistanceSqr(origin, new BlockPos(centerX, origin.getY(), centerZ));
                if (distanceSqr <= (double)maximumDistance * maximumDistance) {
                    regions.add(new RegionCandidate(regionX, regionZ, distanceSqr));
                }
            }
        }
        regions.sort(Comparator.comparingDouble(RegionCandidate::distanceSqr));
        return List.copyOf(regions);
    }

    private static void tickForcedGeneration(MinecraftServer server, ServerLevel level) {
        if (FORCED_JOBS.isEmpty() || level.getGameTime() % 20L != 0L) return;
        ForcedGenerationJob job = FORCED_JOBS.values().iterator().next();
        BattlefieldSavedData1211 data = BattlefieldSavedData1211.get(level);
        if (job.regionIndex >= job.regions.size()) {
            finishForcedGeneration(server, job);
            return;
        }
        RegionCandidate candidate = job.regions.get(job.regionIndex);
        BattlefieldSavedData1211.RegionState existing = data.region(ChunkPos.asLong(candidate.regionX, candidate.regionZ));
        if (existing != null && existing.status() == BattlefieldSavedData1211.Status.ACTIVE) {
            job.nextRegion();
            return;
        }
        if (job.attemptInRegion == 0) job.attemptedRegions++;
        long seed = level.getSeed() ^ ChunkPos.asLong(candidate.regionX, candidate.regionZ)
                ^ job.origin.asLong() ^ (long)job.attemptInRegion * 0x9E3779B97F4A7C15L;
        RandomSource random = RandomSource.create(seed);
        ChunkPos chunk = new ChunkPos(candidate.regionX * BattlefieldSavedData1211.REGION_CHUNKS
                + random.nextInt(BattlefieldSavedData1211.REGION_CHUNKS),
                candidate.regionZ * BattlefieldSavedData1211.REGION_CHUNKS + random.nextInt(BattlefieldSavedData1211.REGION_CHUNKS));
        activeAttempt = new GenerationAttempt(level, chunk, job.origin, 0, job.maximumDistance,
                random, null, job, level.getGameTime());
    }

    private static void finishForcedAttempt(MinecraftServer server, ServerLevel level, BattlefieldSavedData1211 data,
                                            ForcedGenerationJob job, Placement placement) {
        job.attemptInRegion++;
        if (placement != null) {
            activateForcedPlacement(level, data, placement);
            job.generated.add(placement.center);
            job.nextRegion();
            EchoWarrior1211.LOGGER.info(
                    "Force-generated 1.21.1 battlefield ruin at {} with guaranteed relic block at {}.",
                    placement.center, placement.relic);
            ServerPlayer requester = server.getPlayerList().getPlayer(job.requester);
            if (requester != null) requester.sendSystemMessage(Component.literal("战场遗迹生成进度："
                    + job.generated.size() + "/" + job.requested + "，中心 " + placement.center.toShortString() + "。"));
        } else if (job.attemptInRegion >= FORCED_ATTEMPTS_PER_REGION) {
            job.nextRegion();
        }
        if (job.generated.size() >= job.requested || job.regionIndex >= job.regions.size()) finishForcedGeneration(server, job);
    }

    private static void activateForcedPlacement(ServerLevel level, BattlefieldSavedData1211 data,
                                                Placement placement) {
        ChunkPos centerChunk = new ChunkPos(Math.floorDiv(placement.center.getX(), 16),
                Math.floorDiv(placement.center.getZ(), 16));
        BattlefieldSavedData1211.RegionState prepared = data.prepareForcedRegion(level, centerChunk);
        data.activate(prepared.key(), placement.center, placement.relic, placement.culture.id(), placement.brushables);
        data.markPlaced(level.getGameTime());
        PENDING_REGIONS.remove(prepared.key());
        LOADED_REGION_CHUNKS.remove(prepared.key());
    }

    private static void finishForcedGeneration(MinecraftServer server, ForcedGenerationJob job) {
        FORCED_JOBS.remove(job.requester);
        String positions = job.generated.stream().map(BlockPos::toShortString)
                .reduce((first, second) -> first + "；" + second).orElse("无");
        Component message = Component.literal("战场遗迹生成完成：" + job.generated.size() + "/" + job.requested
                + "（检查 " + job.attemptedRegions + " 个区域），中心：" + positions + "。"
                + (job.generated.size() < job.requested ? " 未满足的数量没有绕过安全检查。" : ""));
        ServerPlayer requester = server.getPlayerList().getPlayer(job.requester);
        if (requester != null) requester.sendSystemMessage(message);
        EchoWarrior1211.LOGGER.info("1.21.1 battlefield generation job completed: {}/{} sites across {} checked regions.",
                job.generated.size(), job.requested, job.attemptedRegions);
    }

    private static void reconcileLoadedChunk(ServerLevel level, LevelChunk chunk) {
        BattlefieldSavedData1211 data = BattlefieldSavedData1211.get(level);
        for (BlockPos pos : data.trackedBrushablesInChunk(chunk.getPos())) {
            com.yuriscat.echowarrior.compat.integration.LootrArchaeology1211.restoreTrackedBlock(level, chunk, pos);
            if (isBrushable(chunk.getBlockState(pos))) continue;
            notifyBrushableRemoved(level, data, pos);
        }
    }

    /** Called only after the block type changed; brushing-stage updates preserve the site. */
    public static void onBrushableRemoved(ServerLevel level, BlockPos pos, BlockState removed, BlockState replacement) {
        if (!level.dimension().equals(Level.OVERWORLD) || !isBrushable(removed) || isBrushable(replacement)) return;
        notifyBrushableRemoved(level, BattlefieldSavedData1211.get(level), pos);
    }

    private static boolean isBrushable(BlockState state) {
        return state.getBlock() instanceof BrushableBlock || state.is(ModTags1211.BATTLEFIELD_BRUSHABLES);
    }

    private static void notifyBrushableRemoved(ServerLevel level, BattlefieldSavedData1211 data, BlockPos pos) {
        BattlefieldSavedData1211.RemovalResult result = data.removeBrushableAt(pos, level.getGameTime());
        if (result != null) EchoCompassSystem1211.onBattlefieldBlockRemoved(level, result);
    }

    private static ChunkPos chooseLoadedCandidate(ServerLevel level, long regionKey,
                                                   BattlefieldSavedData1211.RegionState state, long now) {
        Set<Long> loaded = LOADED_REGION_CHUNKS.get(regionKey);
        if (loaded == null || loaded.isEmpty()) {
            ChunkPos saved = new ChunkPos(state.candidateChunk());
            return level.getChunkSource().getChunkNow(saved.x, saved.z) != null ? saved : null;
        }
        Long[] candidates = loaded.toArray(Long[]::new);
        int start = Math.floorMod(Long.hashCode(state.seed() ^ Math.floorDiv(now, 200L)), candidates.length);
        for (int offset = 0; offset < candidates.length; offset++) {
            ChunkPos candidate = new ChunkPos(candidates[(start + offset) % candidates.length]);
            if (level.getChunkSource().getChunkNow(candidate.x, candidate.z) != null) return candidate;
        }
        return null;
    }

    private static Placement findAndPlace(ServerLevel level, BattlefieldSavedData1211 data,
                                          BattlefieldSavedData1211.RegionState state, ChunkPos chunk) {
        if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return null;
        RandomSource random = RandomSource.create(state.seed() ^ chunk.toLong() ^ level.getGameTime());
        for (int attempt = 0; attempt < 8; attempt++) {
            int x = chunk.getMinBlockX() + 2 + random.nextInt(12);
            int z = chunk.getMinBlockZ() + 2 + random.nextInt(12);
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            BlockPos center = new BlockPos(x, surface, z);
            int radius = 7 + random.nextInt(4);
            if (!isSafeSite(level, data, center, radius)) continue;
            Placement placement = placeSite(level, center, radius, random, anchor -> validAnchor(level, data, center, anchor));
            if (placement != null) return placement;
        }
        return null;
    }

    private static boolean isSafeSite(ServerLevel level, BattlefieldSavedData1211 data, BlockPos center, int radius) {
        int minChunkX = Math.floorDiv(center.getX() - radius - 1, 16);
        int maxChunkX = Math.floorDiv(center.getX() + radius + 1, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - radius - 1, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + radius + 1, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk loaded = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (loaded == null || !loaded.getAllReferences().isEmpty()
                        || data.isPlayerModified(new ChunkPos(chunkX, chunkZ))) return false;
            }
        }
        // Check readiness before any Level read: hasChunk only promises a holder, not a ready FULL chunk.
        if (!eligibleBiome(level.getBiome(center))
                || !data.isFarEnoughFromKnownSites(center, 512.0)) return false;
        return true;
    }

    static boolean eligibleBiome(Holder<Biome> biome) {
        if (biome.is(ModTags1211.HAS_BATTLEFIELD_RUIN)) return true;
        // Keep the vanilla allowlist, but let tagged modded Overworld land use the same terrain checks.
        return biome.unwrapKey().map(key -> BattlefieldBiomePolicy.additionalLand(key.location().getNamespace(),
                biome.is(BiomeTags.IS_OVERWORLD), biome.is(BiomeTags.IS_OCEAN), biome.is(BiomeTags.IS_RIVER))).orElse(false);
    }

    private static boolean validAnchor(ServerLevel level, BattlefieldSavedData1211 data, BlockPos center, BlockPos anchor) {
        int size = BattlefieldSavedData1211.REGION_CHUNKS * 16;
        return Math.floorDiv(center.getX(), size) == Math.floorDiv(anchor.getX(), size)
                && Math.floorDiv(center.getZ(), size) == Math.floorDiv(anchor.getZ(), size)
                && eligibleBiome(level.getBiome(anchor))
                && (horizontalDistanceSqr(center, anchor) == 0 || data.isFarEnoughFromKnownSites(anchor, 512.0));
    }

    private record Column(BlockPos floor, boolean stepClear, boolean candidate) {}

    private static Placement placeSite(ServerLevel level, BlockPos center, int radius, RandomSource random,
            Predicate<BlockPos> validCenter) {
        BattlefieldCulture1211 culture = BattlefieldCulture1211.random(random);
        Map<BlockPos, Column> surface = new HashMap<>();
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double edge = radius + (random.nextDouble() * 2.4 - 1.2);
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > radius + 1.2) continue;
                BlockPos floor = naturalSurface(level, center.getX() + dx, center.getZ() + dz);
                BlockState ground = level.getBlockState(floor);
                BlockState cover = level.getBlockState(floor.above());
                BlockState head = level.getBlockState(floor.above(2));
                if (ground.hasBlockEntity() || cover.hasBlockEntity() || head.hasBlockEntity()) return null;
                boolean soil = isNaturalFloor(ground);
                if ((!soil && !ground.is(BlockTags.BASE_STONE_OVERWORLD) && !ground.is(Blocks.STONE))
                        || !ground.isFaceSturdy(level, floor, Direction.UP) || !ground.getFluidState().isEmpty()
                        || !canWalkThrough(level, floor.above(), cover) || !canWalkThrough(level, floor.above(2), head)) continue;
                boolean loose = ground.is(BlockTags.SAND) || ground.is(Blocks.GRAVEL);
                boolean diggable = soil && (cover.isAir() || cover.is(Blocks.SNOW))
                        && (!loose || level.getBlockState(floor.below()).isFaceSturdy(level, floor.below(), Direction.UP));
                BlockPos key = new BlockPos(dx, 0, dz);
                boolean candidate = diggable && distance <= edge;
                surface.put(key, new Column(floor, canWalkThrough(level, floor.above(3), level.getBlockState(floor.above(3))), candidate));
                if (candidate) candidates.add(key);
            }
        }
        if (candidates.size() < 6) return null;
        Set<BlockPos> best = Set.of();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos seed : candidates) {
            if (!visited.add(seed)) continue;
            Set<BlockPos> component = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(seed);
            while (!queue.isEmpty()) {
                BlockPos key = queue.removeFirst();
                if (surface.get(key).candidate) component.add(key);
                Column here = surface.get(key);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbor = key.relative(direction);
                    Column there = surface.get(neighbor);
                    if (there == null) continue;
                    int rise = there.floor.getY() - here.floor.getY();
                    if (Math.abs(rise) > 1 || rise > 0 && !here.stepClear || rise < 0 && !there.stepClear) continue;
                    if (visited.add(neighbor)) queue.addLast(neighbor);
                }
            }
            if (component.size() > best.size()) best = component;
        }
        if (best.size() < 6) return null;
        List<BlockPos> floorPositions = new ArrayList<>();
        // Keep the historic column order before the seeded shuffle.
        for (BlockPos key : candidates) if (best.contains(key)) floorPositions.add(surface.get(key).floor);
        BlockPos anchor = floorPositions.stream().min(Comparator.comparingDouble(pos -> horizontalDistanceSqr(pos, center))).orElseThrow();
        if (!validCenter.test(anchor)) return null;
        Collections.shuffle(floorPositions, new java.util.Random(random.nextLong()));
        int count = Math.min(floorPositions.size(), 6 + random.nextInt(4));
        List<BlockPos> brushables = List.copyOf(floorPositions.subList(0, count));
        BlockPos guaranteed = brushables.get(random.nextInt(count));
        for (BlockPos pos : brushables) {
            Block block = suspiciousFor(level.getBlockState(pos));
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof BrushableBlockEntity brushable) {
                brushable.setLootTable(pos.equals(guaranteed) ? culture.guaranteedLoot() : culture.commonLoot(),
                        random.nextLong());
            }
        }
        return new Placement(anchor, guaranteed, culture, brushables);
    }

    // Thick snow layers can enter the heightmap; they are cover, never an excavation floor.
    private static BlockPos naturalSurface(ServerLevel level, int x, int z) {
        BlockPos surface = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        return level.getBlockState(surface).is(Blocks.SNOW) ? surface.below() : surface;
    }

    private static boolean canWalkThrough(ServerLevel level, BlockPos pos, BlockState state) {
        return state.getFluidState().isEmpty() && (state.is(Blocks.SNOW) || state.getCollisionShape(level, pos).isEmpty());
    }

    private static boolean isNaturalFloor(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL);
    }

    private static Block suspiciousFor(BlockState floor) {
        if (floor.is(Blocks.GRASS_BLOCK)) return ModContent1211.SUSPICIOUS_GRASS_BLOCK;
        if (floor.is(Blocks.RED_SAND)) return ModContent1211.SUSPICIOUS_RED_SAND;
        if (floor.is(BlockTags.SAND)) return Blocks.SUSPICIOUS_SAND;
        if (floor.is(Blocks.GRAVEL)) return Blocks.SUSPICIOUS_GRAVEL;
        return ModContent1211.SUSPICIOUS_DIRT;
    }

    private static double horizontalDistanceSqr(BlockPos first, BlockPos second) {
        double dx = first.getX() - second.getX();
        double dz = first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    private static final class GenerationAttempt {
        private final ServerLevel level;
        private final ChunkPos candidate;
        private final BlockPos origin;
        private final double minimumSqr;
        private final double maximumSqr;
        private final RandomSource random;
        private final BattlefieldSavedData1211.ReplacementJob replacement;
        private final ForcedGenerationJob forced;
        private final BattlefieldChunkPreparation1211 chunks;

        private GenerationAttempt(ServerLevel level, ChunkPos candidate, BlockPos origin, int minimum, int maximum,
                                  RandomSource random, BattlefieldSavedData1211.ReplacementJob replacement,
                                  ForcedGenerationJob forced, long now) {
            this.level = level;
            this.candidate = candidate;
            this.origin = origin;
            this.minimumSqr = (double)minimum * minimum;
            this.maximumSqr = (double)maximum * maximum;
            this.random = random;
            this.replacement = replacement;
            this.forced = forced;
            List<Long> footprint = new ArrayList<>();
            footprint.add(candidate.toLong());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) footprint.add(ChunkPos.asLong(candidate.x + dx, candidate.z + dz));
                }
            }
            this.chunks = new BattlefieldChunkPreparation1211(new BattlefieldChunkPreparation1211.Backend() {
                public void retain(long packed) {
                    ChunkPos chunk = new ChunkPos(packed);
                    level.getChunkSource().addRegionTicket(GENERATION_TICKET, chunk, 0, chunk);
                }
                public boolean ready(long packed) {
                    ChunkPos chunk = new ChunkPos(packed);
                    return level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
                }
                public void release(long packed) {
                    ChunkPos chunk = new ChunkPos(packed);
                    level.getChunkSource().removeRegionTicket(GENERATION_TICKET, chunk, 0, chunk);
                }
            }, footprint, now);
        }
    }

    private record ReplacementDistance(int minimum, int maximum) {
    }

    private record RegionCandidate(int regionX, int regionZ, double distanceSqr) {
    }

    private static final class ForcedGenerationJob {
        private final UUID requester;
        private final BlockPos origin;
        private final int requested;
        private final int maximumDistance;
        private final List<RegionCandidate> regions;
        private final List<BlockPos> generated = new ArrayList<>();
        private int regionIndex;
        private int attemptInRegion;
        private int attemptedRegions;

        private ForcedGenerationJob(UUID requester, BlockPos origin, int requested, int maximumDistance,
                                    List<RegionCandidate> regions) {
            this.requester = requester;
            this.origin = origin;
            this.requested = requested;
            this.maximumDistance = maximumDistance;
            this.regions = regions;
        }

        private void nextRegion() {
            this.regionIndex++;
            this.attemptInRegion = 0;
        }
    }

    private record Placement(BlockPos center, BlockPos relic, BattlefieldCulture1211 culture,
                             List<BlockPos> brushables) {
    }
}
