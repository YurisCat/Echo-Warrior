package com.yuriscat.echowarrior.compat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Disposable single-player Quick Play fixture. Runs only with -Decho_warrior.gear_client_test=true. */
final class LegacyGearClientAcceptance {
    private static final boolean ENABLED = Boolean.getBoolean("echo_warrior.gear_client_test");
    private static final boolean RELOAD = Boolean.getBoolean("echo_warrior.gear_reload_test");
    private static final Logger LOG = LoggerFactory.getLogger("echo_warrior");
    private static final String[] OPTIONAL = {"fantasy_armor:ornstein_helmet", "fantasy_armor:ornstein_chestplate",
            "fantasy_armor:ornstein_leggings", "fantasy_armor:ornstein_boots", "fantasy_weapons:weapon_golden_halberd"};
    private enum Step { START, INSTALL, OPEN, INSERT, RENAME, SUMMON, FIND, A, B, HIDDEN, RESTORE_LOOK, REOPEN, WORLD, RELOADING, CLEANUP, DONE }
    private static Step step = Step.START;
    private static int ticks, inserted;
    private static long deadline;
    private static boolean failed;
    private static volatile boolean reading;
    private static CompletableFuture<Fixture> prepared;
    private static CompletableFuture<UUID> spawned;
    private static CompletableFuture<Void> restored;
    private static LivingEntity warrior;
    private static Object oldRenderer, oldTexture;
    private static CompletableFuture<Void> reload;
    private static Item[] items;
    private static float yaw, pitch;
    private static ResourceLocation appearanceA;
    private LegacyGearClientAcceptance() {}

    static boolean tick(Minecraft client) {
        if (!ENABLED) return false;
        if (step == Step.DONE || client.player == null || client.level == null) return true;
        var server = client.getSingleplayerServer();
        if (server == null) return false;
        try {
            if (step != Step.START && System.nanoTime() > deadline) throw new IllegalStateException("timeout in " + step);
            if (!reading) advance(client, server);
        } catch (Throwable error) {
            failed = true;
            LOG.error("GEAR ACCEPTANCE FAILED phase={} inserted={}", step, inserted, error);
            if (step == Step.CLEANUP || prepared == null) stop(client);
            else cleanup(client, server);
        }
        return true;
    }

    private static void advance(Minecraft client, MinecraftServer server) {
        ticks++;
        AbstractContainerMenu menu = client.player.containerMenu;
        switch (step) {
            case START -> {
                if (client.screen != null || client.gameMode == null || ticks < 25) return;
                LegacyGearPlatform.checkRendering(client);
                items = new Item[]{Items.DIAMOND_HELMET, Items.GOLDEN_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD};
                for (int i = 0; i < items.length; i++) {
                    var optional = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(OPTIONAL[i]));
                    if (optional.isPresent()) items[i] = optional.get();
                }
                LOG.info("GEAR ACCEPTANCE items={}", Arrays.stream(items).map(BuiltInRegistries.ITEM::getKey).toList());
                UUID owner = client.player.getUUID();
                yaw = client.player.getYRot();
                pitch = client.player.getXRot();
                prepared = server.submit(() -> Fixture.install(server.getPlayerList().getPlayer(owner)));
                next(Step.INSTALL);
            }
            case INSTALL -> {
                if (!prepared.isDone()) return;
                prepared.join();
                if (!LegacyGearPlatform.holdsFixture(client) || !client.player.getInventory().getItem(14).is(items[4])) return;
                client.player.getInventory().selected = 0;
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                next(Step.OPEN);
            }
            case OPEN -> {
                if (LegacyGearPlatform.menuOpen(client) && menu.getSlot(13).hasItem() && ticks >= 5) {
                    capture(client, "01-empty");
                    next(Step.INSERT);
                }
            }
            case INSERT -> {
                if (!LegacyGearPlatform.menuOpen(client) || ticks < 5) return;
                if (inserted > 0 && (!menu.getSlot(6 + inserted).hasItem() || menu.getSlot(12 + inserted).hasItem())) return;
                if (inserted < 6) {
                    client.gameMode.handleInventoryMouseClick(menu.containerId, 13 + inserted, 0, ClickType.QUICK_MOVE, client.player);
                    inserted++;
                    next(Step.INSERT);
                } else if (LegacyGearPlatform.menuLook(menu) == 0) {
                    for (int i = 0; i < 5; i++) require(menu.getSlot(8 + i).getItem().is(items[i]), "gear slot " + i);
                    click(client, LegacyGearPlatform.nameEditorX(menu), 11);
                    require(client.screen.charTyped('弃', 0), "draft character");
                    require(client.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0), "cancel draft");
                    require(LegacyGearPlatform.menuOpen(client), "Esc leaves summoner menu open");
                    click(client, LegacyGearPlatform.nameEditorX(menu), 11);
                    for (char c : "小回响".toCharArray()) require(client.screen.charTyped(c, 0), "name input");
                    require(client.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0), "submit name");
                    next(Step.RENAME);
                }
            }
            case RENAME -> {
                if (!"小回响".equals(LegacyGearPlatform.menuName(menu))) return;
                // The editor selects the previous text. Esc must discard the replacement in a live menu.
                click(client, LegacyGearPlatform.nameEditorX(menu), 11);
                require(client.screen.charTyped('错', 0), "replacement character");
                require(client.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0), "cancel replacement");
                click(client, 220, 151);
                next(Step.SUMMON);
            }
            case SUMMON -> {
                if (LegacyGearPlatform.summoned(menu)) {
                    spawned = server.submit(() -> LegacyGearPlatform.activeFixture(server, prepared.join().id));
                    next(Step.FIND);
                }
            }
            case FIND -> {
                if (!spawned.isDone()) return;
                UUID id = spawned.join();
                for (var entity : client.level.entitiesForRendering()) {
                    if (id.equals(entity.getUUID()) && entity instanceof LivingEntity living) warrior = living;
                }
                if (warrior == null || !warrior.isCustomNameVisible() || !"小回响".equals(warrior.getName().getString())) return;
                LOG.info("GEAR NAME CLIENT SELFTEST PASSED edit=chinese submit=enter summoned=visible");
                for (int i = 0; i < 5; i++) if (!warrior.getItemBySlot(LegacyGearPlatform.SLOTS[i]).is(items[i])) return;
                next(Step.A);
            }
            case A, B, HIDDEN, RESTORE_LOOK -> {
                int look = step == Step.B ? 1 : step == Step.HIDDEN ? 2 : 0;
                if (LegacyGearPlatform.menuLook(menu) != look || LegacyGearPlatform.entityLook(warrior) != look || ticks < 10) return;
                var id = client.getEntityRenderDispatcher().getRenderer(warrior).getTextureLocation(warrior);
                require(id.getPath().startsWith("dynamic/gear/") == (look != 2), "world texture for look " + look);
                if (step == Step.A) appearanceA = id;
                if (step == Step.B) require(!appearanceA.equals(id), "world texture switches to B");
                if (step == Step.RESTORE_LOOK) {
                    require(appearanceA.equals(id), "world texture returns to A");
                    client.player.closeContainer();
                    next(Step.REOPEN);
                    return;
                }
                capture(client, switch (step) { case A -> "02-summoner-a"; case B -> "03-summoner-b"; default -> "04-summoner-hidden"; });
                click(client, 34, 26);
                next(step == Step.A ? Step.B : step == Step.B ? Step.HIDDEN : Step.RESTORE_LOOK);
            }
            case REOPEN -> {
                if (ticks == 6) client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (ticks < 12 || !LegacyGearPlatform.menuOpen(client) || LegacyGearPlatform.menuLook(menu) != 0) return;
                require("小回响".equals(LegacyGearPlatform.menuName(menu)), "cancelled draft cannot overwrite name on reopen");
                for (int i = 0; i < 5; i++) require(menu.getSlot(8 + i).getItem().is(items[i]) && !menu.getSlot(14 + i).hasItem(), "reopened gear " + i);
                client.player.closeContainer();
                next(Step.WORLD);
            }
            case WORLD -> {
                require(warrior.isAlive(), "summoned Echo remained alive");
                client.player.lookAt(EntityAnchorArgument.Anchor.EYES, warrior.position().add(0, warrior.getBbHeight() * .55, 0));
                if (ticks == 14) capture(client, "05-world");
                if (ticks > 15) {
                    if (!RELOAD) { cleanup(client, server); return; }
                    oldRenderer = client.getEntityRenderDispatcher().getRenderer(warrior);
                    oldTexture = client.getTextureManager().getTexture(appearanceA);
                    reload = client.reloadResourcePacks();
                    next(Step.RELOADING);
                    deadline = System.nanoTime() + 120_000_000_000L;
                }
            }
            case RELOADING -> {
                if (!reload.isDone() || client.getOverlay() != null) return;
                reload.join();
                var renderer = client.getEntityRenderDispatcher().getRenderer(warrior);
                var id = renderer.getTextureLocation(warrior);
                var texture = client.getTextureManager().getTexture(id);
                require(oldRenderer != renderer && oldTexture != texture && id.getPath().startsWith("dynamic/gear/")
                        && texture instanceof net.minecraft.client.renderer.texture.DynamicTexture dynamic
                        && dynamic.getPixels() != null, "resource reload must rebuild the equipped Echo skin");
                oldRenderer = oldTexture = null;
                LegacyGearPlatform.checkRendering(client);
                LOG.info("GEAR RELOAD PASSED live=true refreshed=true");
                cleanup(client, server);
            }
            case CLEANUP -> {
                if (!restored.isDone()) return;
                restored.join();
                if (!failed) LOG.info("GEAR ACCEPTANCE PASSED slots=5 shift=true live=true cycle=A/B/hidden/A reopen=true inventory=restored screenshots=5");
                stop(client);
            }
            case DONE -> { }
        }
    }

    private static void click(Minecraft client, int x, int y) {
        var screen = client.screen;
        double mx = (screen.width - 261) / 2 + x, my = (screen.height - 201) / 2 + y;
        require(screen.mouseClicked(mx, my, 0), "screen button " + x + "," + y);
        screen.mouseReleased(mx, my, 0);
    }

    private static void capture(Minecraft client, String name) {
        reading = true;
        Screenshot.grab(client.gameDirectory, "gear-" + name + ".png", client.getMainRenderTarget(), message -> {
            LOG.info("GEAR ACCEPTANCE frame {} {}", name, message.getString());
            reading = false;
        });
    }

    private static void cleanup(Minecraft client, MinecraftServer server) {
        if (LegacyGearPlatform.menuOpen(client)) client.player.closeContainer();
        client.player.setYRot(yaw);
        client.player.setXRot(pitch);
        reading = false;
        restored = prepared.thenCompose(f -> server.submit(() -> f.restore(server)));
        next(Step.CLEANUP);
    }

    private static void next(Step target) {
        step = target;
        ticks = 0;
        deadline = System.nanoTime() + 30_000_000_000L;
    }

    private static void stop(Minecraft client) { next(Step.DONE); client.stop(); }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }

    private record Fixture(ServerPlayer player, UUID id, int selected, ItemStack[] original) {
        static Fixture install(ServerPlayer player) {
            require(player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty(), "closed menu and empty cursor required");
            var inv = player.getInventory();
            ItemStack[] previous = new ItemStack[7];
            for (int i = 0; i < previous.length; i++) previous[i] = inv.getItem(i == 0 ? 0 : i + 8).copy();
            int selected = inv.selected;
            UUID id = null;
            try {
                id = LegacyGearPlatform.installFixture(player);
                for (int i = 0; i < 5; i++) inv.setItem(i + 10, new ItemStack(items[i]));
                inv.selected = 0;
                player.inventoryMenu.broadcastChanges();
                return new Fixture(player, id, selected, previous);
            } catch (RuntimeException ex) {
                new Fixture(player, id, selected, previous).restore(player.server);
                throw ex;
            }
        }

        void restore(MinecraftServer server) {
            try {
                if (player.containerMenu != player.inventoryMenu) player.closeContainer();
                if (id != null) LegacyGearPlatform.removeFixture(server, id);
            } finally {
                var inv = player.getInventory();
                for (int i = 0; i < original.length; i++) inv.setItem(i == 0 ? 0 : i + 8, original[i]);
                inv.selected = selected;
                player.connection.send(new ClientboundSetCarriedItemPacket(selected));
                player.inventoryMenu.broadcastChanges();
            }
        }
    }
}
