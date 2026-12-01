package com.yuriscat.echowarrior.compat.world;

import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.compat.*;
import com.yuriscat.echowarrior.compat.item.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Package-local production entry points, isolated flat-world fixture; no simulated placement algorithm. */
public final class ExplorationIntegrationSelfTest1201 {
    private ExplorationIntegrationSelfTest1201() {}
    public static void run(MinecraftServer server) {
        var level = server.overworld();
        for (int x = 12; x <= 14; x++) for (int z = 12; z <= 14; z++) level.getChunk(x, z);
        var center = new BlockPos(216, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 216, 216) - 1, 216);
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        var clean = new BattlefieldSavedData1201();
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) for (int y = 0; y <= 4; y++) {
            var pos = center.offset(x, y, z);
            check(level.getBlockEntity(pos) == null, "fixture has no existing block entities");
            saved.put(pos, level.getBlockState(pos));
        }
        try {
            check(BattlefieldSystem1201.isSafeSite(level, clean, center, 8), "natural flat site eligible");
            var modified = new BattlefieldSavedData1201(); modified.markPlayerModified(new ChunkPos(center));
            check(!BattlefieldSystem1201.isSafeSite(level, modified, center, 8), "player-edited chunk rejected");
            level.setBlock(center.above(), Blocks.CHEST.defaultBlockState(), 3);
            check(BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(1), anchor -> true) == null,
                    "block entity protects the site");
            level.setBlock(center.above(), saved.get(center.above()), 3);
            check(!BattlefieldSystem1201.isSafeSite(level, clean, center, 64), "unloaded surrounding chunks rejected");
            var placement = BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(0x201201L), anchor -> true);
            check(placement != null && placement.brushables().size() >= 6 && placement.brushables().size() <= 9,
                    "actual placement has six to nine brushables");
            // The six-culture draw consumes the same RNG step as 0.3.1; coordinates and loot seeds stay identical.
            var legacyPoints = List.of(center.offset(4, 0, -4), center.offset(3, 0, -8), center.offset(-1, 0, -1),
                    center.offset(6, 0, 0), center.offset(-7, 0, 4), center.offset(-1, 0, 1), center.offset(0, 0, -4));
            long[] lootSeeds = {8502159485353709049L, -3478783258350229562L, 6371381551647150368L,
                    9053866097377779691L, -164544534280380954L, -3737833227488607951L, 683887275592306599L};
            check(placement.brushables().equals(legacyPoints) && placement.relic().equals(legacyPoints.get(2))
                    && placement.culture() == BattlefieldCulture1201.JAPANESE, "legacy flat coordinates and loot RNG, six-culture draw");
            for (int i = 0; i < lootSeeds.length; i++) {
                check(level.getBlockEntity(legacyPoints.get(i)).saveWithFullMetadata().getLong("LootTableSeed") == lootSeeds[i], "flat loot seed " + i);
            }
            int guaranteed = 0;
            for (var pos : placement.brushables()) {
                check(level.getBlockEntity(pos) instanceof BrushableBlockEntity, "registered brushable created");
                var nbt = level.getBlockEntity(pos).saveWithFullMetadata();
                if (nbt.getString("LootTable").equals(placement.culture().guaranteedLoot().toString())) guaranteed++;
                else check(nbt.getString("LootTable").equals(placement.culture().commonLoot().toString()), "culture-specific common loot");
            }
            check(guaranteed == 1, "one and only one guaranteed relic");
            // Exercise real placement/neighbor updates under all snow-layer thicknesses, not a copy of the algorithm.
            for (int layers = 1; layers <= 8; layers++) {
                saved.forEach((pos, originalState) -> level.setBlock(pos, originalState, 3));
                BlockState snow = Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, layers);
                for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                    level.setBlock(center.offset(x, 1, z), snow, 3);
                }
                check(BattlefieldSystem1201.isSafeSite(level, clean, center, 8), "snow-covered site remains eligible: " + layers);
                var snowyPlacement = BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(0x201201L + layers), anchor -> true);
                check(snowyPlacement != null && snowyPlacement.brushables().size() >= 6, "snowy site still generates archaeology");
                for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                    check(level.getBlockState(center.offset(x, 1, z)).equals(snow), "snow cover/layers preserved: " + layers);
                }
                for (var pos : snowyPlacement.brushables()) {
                    check(pos.getY() == center.getY() && level.getBlockEntity(pos) instanceof BrushableBlockEntity,
                            "archaeology replaces ground below snow, not snow itself");
                }
            }
            saved.forEach((pos, originalState) -> level.setBlock(pos, originalState, 3));
            level.setBlock(center.above(), Blocks.SNOW_BLOCK.defaultBlockState(), 3);
            check(BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(2), anchor -> true) != null, "solid snow beside usable ground");
            check(level.getBlockState(center.above()).is(Blocks.SNOW_BLOCK), "solid snow retained");
            saved.forEach((pos, state) -> level.setBlock(pos, state, 3));
            // Six diggable columns on a stepped bank, three on the far bank. Rock connects the steps.
            for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                int height = x > 0 ? Math.min(3, x / 2) : 0;
                for (int y = 0; y <= height; y++) level.setBlock(center.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
                if (x == 0) level.setBlock(center.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
            }
            List<BlockPos> bank = new ArrayList<>();
            for (int x : new int[]{1, 3, 6}) for (int z : new int[]{-1, 1}) {
                var pos = center.offset(x, x / 2, z);
                bank.add(pos);
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
            }
            for (int z = -1; z <= 1; z++) level.setBlock(center.offset(-2, 0, z), Blocks.DIRT.defaultBlockState(), 2);
            var flower = center.offset(2, 1, 0);
            level.setBlock(flower, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            level.setBlock(flower.above(), Blocks.DANDELION.defaultBlockState(), 2);
            var before = new HashMap<BlockPos, BlockState>();
            saved.keySet().forEach(pos -> before.put(pos, level.getBlockState(pos)));
            var slope = BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(4), anchor -> true);
            check(slope != null && slope.brushables().size() == 6 && bank.containsAll(slope.brushables()) && bank.contains(slope.center()), "connected stepped bank and reachable anchor");
            before.forEach((pos, state) -> check(bank.contains(pos) || level.getBlockState(pos).equals(state), "only excavation blocks change"));
            for (var pos : bank) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
            for (var pos : bank.subList(0, 3)) level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
            check(BattlefieldSystem1201.placeSite(level, center, 8, RandomSource.create(4), anchor -> true) == null, "three sites per bank cannot combine");
            EchoWarrior1201.LOGGER.info("[Compat1201] BATTLEFIELD SNOW SELFTEST PASSED layers=1-8 placement=actual cover=preserved solid-snow=untouched");
        } finally { saved.forEach((pos, state) -> level.setBlock(pos, state, 3)); }

        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "CompassInstanceTest"));
        var original = new ItemStack(ModContent1201.ECHO_COMPASS);
        player.getInventory().setItem(0, original);
        var state = new EchoCompassSystem1201.RenderState(EchoCompassItem1201.MODE_OUTSIDE, center.asLong());
        EchoCompassSystem1201.syncRenderState(player, state); CompoundTag originalTag = original.getTag();
        var newlyCarried = new ItemStack(ModContent1201.ECHO_COMPASS);
        var cursor = new ItemStack(ModContent1201.ECHO_COMPASS);
        var offhand = new ItemStack(ModContent1201.ECHO_COMPASS);
        player.getInventory().setItem(3, newlyCarried); player.getInventory().setItem(40, offhand);
        player.containerMenu.setCarried(cursor);
        var nested = new ItemStack(ModContent1201.ECHO_COMPASS);
        var shulker = new ItemStack(Items.SHULKER_BOX);
        var contents = NonNullList.withSize(27, ItemStack.EMPTY); contents.set(0, nested);
        var container = new CompoundTag(); net.minecraft.world.ContainerHelper.saveAllItems(container, contents);
        shulker.getOrCreateTag().put("BlockEntityTag", container); player.getInventory().setItem(4, shulker);
        var before = shulker.save(new CompoundTag());
        EchoCompassSystem1201.syncRenderState(player, state);
        for (var compass : List.of(original, newlyCarried, cursor, offhand)) {
            check(EchoCompassItem1201.trackingMode(compass) == state.mode()
                    && EchoCompassItem1201.trackingTarget(compass) == state.target(), "same target reaches newly carried instances");
        }
        check(original.getTag() == originalTag && before.equals(shulker.save(new CompoundTag())),
                "unchanged held state and nested compass untouched");
        checkRelayWithPlayers(server, center);
        EchoCompassSystem1201.clear();
        EchoWarrior1201.LOGGER.info("[Compat1201] EXPLORATION INTEGRATION SELFTEST PASSED placement=actual safety=edited-fluid-tree-slope-unloaded compass=new-instances");
    }
    private static void checkRelayWithPlayers(MinecraftServer server, BlockPos center) {
        var level = server.overworld();
        var original = BattlefieldSavedData1201.get(level);
        var data = new BattlefieldSavedData1201();
        var messages = new ArrayList<String>();
        level.getDataStorage().set("echo_warrior_battlefield_sites", data);
        try {
            var region = data.prepareForcedRegion(level, new ChunkPos(center));
            var relic = center.east();
            data.activate(region.key(), center, relic, "roman", List.of(relic));
            List<ServerPlayer> visitors = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                var player = new RelayVisitor(server, new GameProfile(UUID.randomUUID(), "Relay" + i), messages);
                visitors.add(player);
                player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                        new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player);
                player.setPos(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
                EchoCompassSystem1201.tickPlayer(player);
                if (i == 0) check(data.replacementJobCount() == 0, "visitor without compass does not schedule");
                var compass = new ItemStack(ModContent1201.ECHO_COMPASS);
                player.getInventory().setItem(8, compass);
                player.setPos(center.getX() + 25.5, center.getY() + 1, center.getZ() + 0.5);
                EchoCompassSystem1201.tickPlayer(player);
                if (i == 0) check(data.replacementJobCount() == 0, "outside at 25 blocks");
                player.setPos(center.getX() + 24.5, center.getY() + 1, center.getZ() + 0.5);
                EchoCompassSystem1201.tickPlayer(player);
                check(data.replacementJobCount() == 1 && EchoCompassItem1201.trackingTarget(compass) == relic.asLong(),
                        "shared relay at 24 blocks while both compasses still guide the old relic");
            }
            data.removeBrushableAt(relic, level.getGameTime());
            EchoCompassSystem1201.tickPlayer(visitors.get(0));
            EchoCompassSystem1201.tickPlayer(visitors.get(0));
            check(Collections.frequency(messages, "message.echo_warrior.echo_compass.relay_pending") == 1, "associated pending hint exactly once");
            var next = center.offset(700, 0, 0);
            var nextRegion = data.prepareReplacementRegion(level, new ChunkPos(next));
            data.activate(nextRegion.key(), next, next, "roman", List.of(next));
            data.completeReplacement(center.asLong());
            var leaving = visitors.get(1);
            EchoCompassSystem1201.tickPlayer(leaving);
            check(EchoCompassItem1201.trackingTarget(leaving.getInventory().getItem(8)) == next.asLong(), "next registered direction");
        } finally {
            level.getDataStorage().set("echo_warrior_battlefield_sites", original);
            EchoCompassSystem1201.clear();
        }
    }

    private static final class RelayVisitor extends ServerPlayer {
        private final List<String> messages;
        RelayVisitor(MinecraftServer server, GameProfile profile, List<String> messages) {
            super(server, server.overworld(), profile);
            this.messages = messages;
        }
        @Override public void displayClientMessage(net.minecraft.network.chat.Component text, boolean overlay) {
            if (text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr) messages.add(tr.getKey());
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException("Exploration integration: " + message);
    }
}
