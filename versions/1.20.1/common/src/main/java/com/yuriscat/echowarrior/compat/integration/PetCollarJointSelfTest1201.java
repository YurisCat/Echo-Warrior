package com.yuriscat.echowarrior.compat.integration;

import com.yuriscat.echowarrior.compat.binding.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.UUID;

/** Installed-mod integration: the ordinary player interaction dispatch equips real collar items. */
public final class PetCollarJointSelfTest1201 {
    private PetCollarJointSelfTest1201() {}

    public static void run(MinecraftServer server, ServerPlayer player,
                           EchoBindingSavedData1201.Binding binding, ItemStack summoner) {
        if (!PetCollarCompat1201.installed()) return;
        var level = player.serverLevel();
        var oldConnection = player.connection;
        player.connection = new Sink(server, player);
        // TamableAnimal resolves ownership through the level's player list. This fixture does
        // not join a network server or claim to test real multiplayer.
        boolean added = !level.players().contains(player);
        if (added) level.players().add(player);
        var area = new AABB(30, 90, 30, 50, 105, 50);
        var previousDrops = new HashSet<UUID>();
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, area)) previousDrops.add(drop.getUUID());
        try {
            try {
                Class<?> trackerType = Class.forName(modId().equals("pet_home") ? "com.github.yzqdev.pethome.server.misc.CollarTickTracker"
                        : "com.github.alexthe668.domesticationinnovation.server.misc.CollarTickTracker");
                Object tracker = trackerType.getConstructor().newInstance();
                var add = trackerType.getMethod("addBlockedEntityTick", UUID.class, int.class);
                add.invoke(tracker, UUID.randomUUID(), 0);
                add.invoke(tracker, UUID.randomUUID(), 0);
                trackerType.getMethod("tick").invoke(tracker);
                var field = trackerType.getDeclaredField("blockedCollarTagUpdates");
                field.setAccessible(true);
                check(((java.util.Map<?, ?>)field.get(tracker)).isEmpty(), "two collar timers expire safely together");
            } catch (ClassNotFoundException domesticationOnly) { /* no Pet Home tracker */ }
            var first = EchoBindingSystem1201.findLoaded(server, binding.spiritId());
            check(first != null, "initial entity visible");
            LivingEntity living = first.livingEntity();
            double baseMaximum = living.getMaxHealth();
            equip(player, living, "health_boost", 2);
            check(close(living.getMaxHealth(), baseMaximum + 20), "actual equipped health modifier");
            // Pet Home's release confirmation is two real interactions. Stable jars may have no bell.
            var bell = BuiltInRegistries.ITEM.stream().filter(item ->
                    BuiltInRegistries.ITEM.getKey(item).toString().equals("pet_home:freedom_bell")).findFirst();
            if (bell.isPresent()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bell.get()));
                interact(player, living);
                interact(player, living);
                check(player.getMainHandItem().is(bell.get()) && binding.active() && !living.isRemoved()
                        && player.getUUID().equals(PetCollarCompat1201.ownerId(living))
                        && close(living.getMaxHealth(), baseMaximum + 20),
                        "double release cannot consume the bell, clear the collar, or break Echo ownership");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                        "[PetCollarFreedomBellSelfTest] PASS double-use preserved item, owner and collar");
            }
            check(!binding.relic().getOrCreateTag().getCompound(PetCollarCompat1201.KEY)
                    .getCompound(modId()).contains("CollarSwapCooldown"),
                    "write-only upstream marker must not become an ever-extending relic deadline");
            PetCollarDiskSelfTest1201.verify(server, binding.relic(), living.getMaxHealth());
            verifyRequests(player);
            verifyRawPacketAuthority(server, player, living, modId());
            check(binding.relic().getOrCreateTag().contains(PetCollarCompat1201.KEY),
                    "actual item interaction immediately persists collar");
            UUID stable = EchoExternalCompanion1201.entryId(binding);
            var collarItem = BuiltInRegistries.ITEM.get(new ResourceLocation(modId(), "collar_tag"));
            int dropsBeforeRecall = collarDrops(living, collarItem);
            for (int i = 0; i < 25; i++) {
                var old = EchoBindingSystem1201.findLoaded(server, binding.spiritId());
                check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "dismiss " + i);
                binding.setFuel(300);
                check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "resummon " + i);
                living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
                check(close(living.getMaxHealth(), baseMaximum + 20)
                        && close(living.getHealth(), living.getMaxHealth()), "restored health, no modifier stacking " + i);
                check(!PetCollarCompat1201.capture(old.livingEntity()), "old incarnation cannot overwrite relic");
                check(EchoBindingSystem1201.countActive(server, player.getUUID(), null) == 1, "one active binding");
            }
            check(collarDrops(living, collarItem) == dropsBeforeRecall, "dismissal retains collar without returning a duplicate item");
            verifyCompass(server, player, binding, summoner);
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            // Actual death must keep the collar while ending the old binding.
            var dead = living;
            living.hurt(living.damageSources().genericKill(), Float.MAX_VALUE);
            check(!binding.active() && dead.isDeadOrDying(), "actual death ends old binding");
            check(collarDrops(dead, collarItem) == dropsBeforeRecall, "death retains collar without a duplicate drop");
            binding.setFuel(300);
            check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "summon after actual death");
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            check(close(living.getMaxHealth(), baseMaximum + 20), "collar survives actual death");
            check(!PetCollarCompat1201.capture(dead), "dead incarnation cannot write into new generation");
            check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "dismiss before insufficient fuel");
            var preserved = binding.relic().copy();
            binding.setFuel(0);
            check(!EchoExternalCompanion1201.summon(player, stable).succeeded() && !binding.active()
                    && ItemStack.matches(preserved, binding.relic()), "failed summon preserves collar and inactive state");
            binding.setFuel(300);
            check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "retry after insufficient fuel");
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "dismiss before unknown-schema test");
            var validRelic = binding.relic().copy();
            var unsupported = validRelic.copy();
            var unsupportedTag = unsupported.getOrCreateTag();
            unsupportedTag.getCompound(PetCollarCompat1201.KEY).getCompound(modId()).putInt("Schema", 999);
            unsupported.setTag(unsupportedTag);
            EchoBindingSystem1201.persistRelic(level, binding.summonerId(), unsupported);
            binding.setFuel(300);
            check(!EchoExternalCompanion1201.summon(player, stable).succeeded() && !binding.active() && binding.fuel() == 300
                    && ItemStack.matches(unsupported, binding.relic()),
                    "unknown schema refuses creation without consuming fuel or erasing saved collar");
            EchoBindingSystem1201.persistRelic(level, binding.summonerId(), validRelic);
            check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "valid schema recovers after rejected future data");
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            equip(player, living, "speedster", 1);
            check(close(living.getMaxHealth(), baseMaximum), "replacement removes health modifier");
            double speed = living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "dismiss replacement");
            binding.setFuel(300);
            check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "resummon replacement");
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            check(close(living.getMaxHealth(), baseMaximum)
                    && close(living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), speed),
                    "replacement state survives without stale health enchant");
            var utility = Class.forName(modId().equals("pet_home")
                    ? "com.github.yzqdev.pethome.server.entity.TameableUtils"
                    : "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils");
            utility.getMethod("setPsychicWallCooldown", LivingEntity.class, int.class).invoke(null, living, 137);
            check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "dismiss cooldown");
            binding.setFuel(300);
            check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "resummon cooldown");
            living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
            check((Integer)utility.getMethod("getPsychicWallCooldown", LivingEntity.class).invoke(null, living) == 137,
                    "dismiss does not reset earned cooldown");
            utility.getMethod("setPetBedPos", LivingEntity.class, net.minecraft.core.BlockPos.class)
                    .invoke(null, living, living.blockPosition());
            check(utility.getMethod("getPetBedPos", LivingEntity.class).invoke(null, living) == null,
                    "external bed cannot create a separate resurrection path");
            try {
                var netType = Class.forName("com.github.yzqdev.pethome.server.item.NetItem");
                check(Boolean.FALSE.equals(netType.getMethod("canCatchMob", net.minecraft.world.entity.Entity.class)
                        .invoke(null, living)), "actual capture gate protects bound hero");
                var legacy = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("pet_home", "net_has_item")));
                var captured = new net.minecraft.nbt.CompoundTag();
                captured.putString("id", "echo_warrior:roman_legionary_echo");
                Object holder;
                try { holder = Class.forName("com.github.yzqdev.pethome.server.PHDataComponents").getField("ENTITY_HOLDER").get(null); }
                catch (ClassNotFoundException missingSchema) { throw new IllegalStateException("Known net schema missing", missingSchema); }
                legacy.getOrCreateTag().put((String)holder, captured);
                var originalLegacy = legacy.copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, legacy);
                var hit = new net.minecraft.world.phys.BlockHitResult(living.position(), net.minecraft.core.Direction.UP,
                        living.blockPosition(), false);
                var use = new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit);
                check(legacy.getItem().useOn(use) == net.minecraft.world.InteractionResult.FAIL
                        && ItemStack.matches(legacy, originalLegacy), "legacy captured Echo is not reconstructed or consumed");
                Class<?> projectileType = Class.forName("com.github.yzqdev.pethome.server.entity.NetEntity");
                var projectile = (net.minecraft.world.entity.Entity)projectileType.getConstructor(double.class, double.class,
                        double.class, net.minecraft.world.level.Level.class, ItemStack.class)
                        .newInstance(player.getX(), player.getY(), player.getZ(), level, originalLegacy.copy());
                level.addFreshEntity(projectile);
                var collision = java.util.Arrays.stream(projectileType.getDeclaredMethods()).filter(m ->
                        m.getParameterCount() == 1 && m.getParameterTypes()[0] == net.minecraft.world.phys.HitResult.class)
                        .findFirst().orElseThrow();
                collision.setAccessible(true);
                int beforeReturned = level.getEntitiesOfClass(ItemEntity.class, area,
                        e -> ItemStack.matches(e.getItem(), originalLegacy)).size();
                collision.invoke(projectile, hit);
                collision.invoke(projectile, hit);
                check(projectile.isRemoved() && level.getEntitiesOfClass(ItemEntity.class, area,
                        e -> ItemStack.matches(e.getItem(), originalLegacy)).size() == beforeReturned + 1,
                        "legacy net projectile returns its stored item exactly once");
            } catch (ClassNotFoundException domesticationOnly) { /* original mod has no capture net */ }
            // Pet Home's split Forge implementation reads Tags.Blocks.ORES directly. The
            // original Forge build and both Fabric builds still read their own pet_home tag.
            String oreNamespace = "forge";
            if (modId().equals("pet_home")) {
                try { Class.forName(utility.getPackageName() + ".PetEnchantmentBehaviorUtils", false, utility.getClassLoader()); }
                catch (ClassNotFoundException original) { oreNamespace = "pet_home"; }
            }
            var oreTag = net.minecraft.tags.TagKey.create(Registries.BLOCK, new ResourceLocation(oreNamespace, "ores"));
            check(net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState().is(oreTag),
                    "ore scenting resolves actual iron ore tag across loaders");
            var ordinary = net.minecraft.world.entity.EntityType.WOLF.create(level);
            check(ordinary != null, "ordinary wolf fixture");
            try {
                if (bell.isPresent()) check(!PetCollarCompat1201.rejectInteraction(player, ordinary, new ItemStack(bell.get())),
                        "ordinary pets keep their freedom bell interaction");
                utility.getMethod("setPetBedPos", LivingEntity.class, net.minecraft.core.BlockPos.class)
                        .invoke(null, ordinary, living.blockPosition());
                check(living.blockPosition().equals(utility.getMethod("getPetBedPos", LivingEntity.class).invoke(null, ordinary)),
                        "ordinary pets retain their bed binding");
            } finally { ordinary.discard(); }
            int catalogueCount = 0;
            for (var enchantId : BuiltInRegistries.ENCHANTMENT.keySet()) {
                if (!enchantId.getNamespace().equals(modId())) continue;
                equip(player, living, enchantId.getPath(), 1);
                var equipped = (java.util.Map<?, ?>)utility.getMethod("getEnchants", LivingEntity.class).invoke(null, living);
                check(Integer.valueOf(1).equals(equipped.get(enchantId)), "catalogue item applied: " + enchantId);
                check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "catalogue dismissal: " + enchantId);
                binding.setFuel(300);
                check(EchoExternalCompanion1201.summon(player, stable).succeeded(), "catalogue resummon: " + enchantId);
                living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
                var restored = (java.util.Map<?, ?>)utility.getMethod("getEnchants", LivingEntity.class).invoke(null, living);
                check(equipped.equals(restored), "catalogue persisted without loss: " + enchantId);
                int actual = (Integer)utility.getMethod("getEnchantLevel", LivingEntity.class, net.minecraft.world.item.enchantment.Enchantment.class)
                        .invoke(null, living, BuiltInRegistries.ENCHANTMENT.get(enchantId));
                boolean restricted = enchantId.getPath().equals("total_recall") || enchantId.getPath().equals("undead_curse");
                check(actual == (restricted ? 0 : 1), "catalogue effect lookup policy: " + enchantId);
                catalogueCount++;
            }
            check(catalogueCount >= 25, "full installed enchantment catalogue was exercised");
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[PetCollarCatalogueSelfTest] PASS entries={} persistence=actual-interaction restrictions=preserved", catalogueCount);
            // Remove bonuses through the real empty-collar replacement path before the
            // containing lifecycle fixture continues its unrelated assertions.
            equip(player, living, null, 0);
            check(close(living.getMaxHealth(), baseMaximum), "empty collar clears bonuses");
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[PetCollarJointSelfTest] PASS: actual item interaction, 25 resummons, replacement, death, failed summon, cooldown, capture/bed guards, stale-generation guard");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Pet collar installed API test failed", failure);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (added) level.players().remove(player);
            // Vanilla trackers may still hold this test player until the enclosing fixture disposes its entities.
            if (oldConnection != null) player.connection = oldConnection;
            for (var drop : level.getEntitiesOfClass(ItemEntity.class, area))
                if (!previousDrops.contains(drop.getUUID())) drop.discard();
        }
    }

    private static Class<?> petWorldData(String prefix) throws ClassNotFoundException {
        try { return Class.forName(prefix + "PHWorldData"); }
        catch (ClassNotFoundException legacy) { return Class.forName(prefix + "DIWorldData"); }
    }

    @SuppressWarnings("unchecked")
    private static void verifyRequests(ServerPlayer player) throws ReflectiveOperationException {
        String prefix = modId().equals("pet_home") ? "com.github.yzqdev.pethome.server.misc." : "com.github.alexthe668.domesticationinnovation.server.misc.";
        Class<?> worldType = petWorldData(prefix);
        Object world = worldType.getMethod("get", net.minecraft.world.level.Level.class).invoke(null, player.level());
        for (boolean lantern : new boolean[]{false, true}) {
            Class<?> requestType = Class.forName(prefix + (lantern ? "LanternRequest" : "RespawnRequest"));
            var field = worldType.getDeclaredField(lantern ? "lanternRequestList" : "respawnRequestList");
            field.setAccessible(true);
            var stored = (java.util.List<Object>)field.get(world);
            var prior = new java.util.ArrayList<>(stored);
            Object echo = petRequest(requestType, lantern, player, "echo_warrior:roman_legionary_echo");
            Object wolf = petRequest(requestType, lantern, player, "minecraft:wolf");
            var add = worldType.getMethod(lantern ? "addLanternRequest" : "addRespawnRequest", requestType);
            try {
                add.invoke(world, echo);
                check(stored.size() == prior.size(), "no new external Echo resurrection/lantern records accumulate");
                add.invoke(world, wolf);
                check(stored.contains(wolf), "ordinary pet request remains supported");
                // Simulate an old saved request; retrieval filters it without deleting player data.
                stored.add(echo);
                Object results = lantern
                        ? worldType.getMethod("getLanternRequestsFor", UUID.class).invoke(world, player.getUUID())
                        : worldType.getMethod("getRespawnRequestsFor", net.minecraft.world.level.Level.class,
                            net.minecraft.core.BlockPos.class).invoke(world, player.level(), player.blockPosition());
                check(results instanceof java.util.List<?> list && list.contains(wolf) && !list.contains(echo),
                        "old Echo requests cannot spawn independently; ordinary requests still resolve");
            } finally { stored.clear(); stored.addAll(prior); }
        }
        org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[PetCollarRequestSelfTest] PASS new-blocked old-filtered ordinary-preserved");
    }

    private static Object petRequest(Class<?> type, boolean lantern, ServerPlayer player, String entityType)
            throws ReflectiveOperationException {
        if (!lantern) return type.getConstructor(String.class, String.class, net.minecraft.nbt.CompoundTag.class,
                net.minecraft.core.BlockPos.class, long.class, String.class).newInstance(entityType,
                player.level().dimension().toString(), new net.minecraft.nbt.CompoundTag(), player.blockPosition(), 0L, "Collar test");
        for (var constructor : type.getConstructors()) {
            if (constructor.getParameterCount() == 6) return constructor.newInstance(UUID.randomUUID(), entityType,
                    player.getUUID(), player.blockPosition(), 0L, "Collar test");
            if (constructor.getParameterCount() == 7) return constructor.newInstance(UUID.randomUUID(), entityType,
                    player.getUUID(), player.blockPosition(), 0L, "Collar test", "minecraft:overworld");
        }
        throw new NoSuchMethodException("Known lantern request constructor");
    }

    private static void recall(java.lang.reflect.Method method, ServerPlayer player, Object record,
                               boolean feedback, boolean expected) throws ReflectiveOperationException {
        if (method.getParameterCount() == 2) method.invoke(null, player, record);
        else check(Boolean.valueOf(expected).equals(method.invoke(null, player, record, feedback)),
                "compass counts only successful summons, feedback=" + feedback);
    }

    private static void verifyCompass(MinecraftServer server, ServerPlayer player,
            EchoBindingSavedData1201.Binding binding, ItemStack summoner) throws ReflectiveOperationException {
        Class<?> tracker;
        try { tracker = Class.forName("com.github.yzqdev.pethome.server.misc.PetCompassTracker"); }
        catch (ClassNotFoundException originalDomestication) { return; }
        var living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
        tracker.getMethod("updateRecord", LivingEntity.class).invoke(null, living);
        var storage = Class.forName("com.github.yzqdev.pethome.server.entity.CitadelEntityData");
        var data = (net.minecraft.nbt.CompoundTag)storage.getMethod("getCitadelTag", LivingEntity.class).invoke(null, living);
        UUID id = UUID.fromString(data.getString("PetId"));
        var worldType = petWorldData("com.github.yzqdev.pethome.server.misc.");
        Object world = worldType.getMethod("get", net.minecraft.world.level.Level.class).invoke(null, player.serverLevel());
        Object record = worldType.getMethod("getPetRecord", UUID.class).invoke(world, id);
        check(record != null, "committed Echo has a real compass record");
        var teleporter = Class.forName("com.github.yzqdev.pethome.server.misc.PetCompassTeleport");
        java.lang.reflect.Method recall;
        try { recall = teleporter.getDeclaredMethod("teleportPetToPlayer", ServerPlayer.class, record.getClass(), boolean.class); }
        catch (NoSuchMethodException legacy) {
            recall = teleporter.getDeclaredMethod("teleportPetToPlayer", ServerPlayer.class, record.getClass());
        }
        var locate = teleporter.getDeclaredMethod("teleportPlayerToPet", ServerPlayer.class, record.getClass());
        recall.setAccessible(true); locate.setAccessible(true);
        UUID entityId = binding.spiritId();
        int initialFuel = binding.fuel();
        var stranger = new ServerPlayer(server, player.serverLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "CollarStranger"));
        stranger.connection = new Sink(server, stranger);
        var ownership = Class.forName("com.github.yzqdev.pethome.server.entity.TameableUtils");
        var same = ownership.getDeclaredMethod("hasSameOwnerAs", LivingEntity.class, net.minecraft.world.entity.Entity.class);
        same.setAccessible(true);
        check(Boolean.TRUE.equals(same.invoke(null, living, player))
                && Boolean.TRUE.equals(same.invoke(null, player, living))
                && Boolean.FALSE.equals(same.invoke(null, living, stranger)), "current controller comparison in both directions");
        recall(recall, stranger, record, true, false);
        check(entityId.equals(binding.spiritId()) && binding.fuel() == initialFuel, "foreign compass caller cannot change Echo authority");
        record.getClass().getField("entityUuid").set(record, UUID.randomUUID().toString());
        var position = player.position();
        locate.invoke(null, player, record);
        check(player.position().equals(position), "stale compass location cannot teleport its owner");
        recall(recall, player, record, true, true);
        check(entityId.equals(binding.spiritId()) && binding.fuel() == initialFuel, "compass recall uses live binding without charging twice");
        check(EchoBindingSystem1201.dismiss(server, binding.summonerId()), "compass dismissal");
        binding.setFuel(0);
        recall(recall, player, record, false, false);
        check(!binding.active() && binding.fuel() == 0, "compass cannot bypass summon fuel");
        binding.setFuel(300);
        recall(recall, player, record, false, true);
        check(binding.active() && binding.fuel() < 300 && !entityId.equals(binding.spiritId()), "compass uses native charged summon");
        living = EchoBindingSystem1201.findLoaded(server, binding.spiritId()).livingEntity();
        tracker.getMethod("updateRecord", LivingEntity.class).invoke(null, living);
        data = (net.minecraft.nbt.CompoundTag)storage.getMethod("getCitadelTag", LivingEntity.class).invoke(null, living);
        check(id.toString().equals(data.getString("PetId")), "compass identity survives entity recreation");
        org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[PetCollarCompassSelfTest] PASS stable-entry permission fuel stale-location native-recall ownership=both-ways recall-args={}", recall.getParameterCount());
    }

    private static int collarDrops(LivingEntity entity, net.minecraft.world.item.Item item) {
        return entity.level().getEntitiesOfClass(ItemEntity.class, new AABB(30, 90, 30, 50, 105, 50),
                drop -> drop.getItem().is(item)).stream().mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    private static void equip(ServerPlayer player, LivingEntity target, String enchantment, int level) {
        var item = BuiltInRegistries.ITEM.get(new ResourceLocation(modId(), "collar_tag"));
        check(item != net.minecraft.world.item.Items.AIR, "registered collar");
        int dropsBefore = collarDrops(target, item);
        boolean replacing;
        try { replacing = (Boolean)Class.forName(modId().equals("pet_home") ? "com.github.yzqdev.pethome.server.entity.TameableUtils" : "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils").getMethod("hasCollar", LivingEntity.class).invoke(null, target); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Actual collar state", error); }
        ItemStack collar = new ItemStack(item);
        if (enchantment != null) {
            var enchant = BuiltInRegistries.ENCHANTMENT.get(new ResourceLocation(modId(), enchantment));
            collar.enchant(enchant, level);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, collar);
        interact(player, target);
        check(player.getMainHandItem().isEmpty(), "actual interaction consumes one collar");
        check(collarDrops(target, item) == dropsBefore + (replacing ? 1 : 0),
                "actual replacement returns exactly one old collar, first equip returns none");
    }

    private static String modId() {
        return BuiltInRegistries.ITEM.containsKey(new ResourceLocation("pet_home", "collar_tag"))
                ? "pet_home" : "domesticationinnovation";
    }
    private static void interact(ServerPlayer player, LivingEntity target) {
        try {
            Class<?> callback = Class.forName("net.fabricmc.fabric.api.event.player.UseEntityCallback");
            Object event = callback.getField("EVENT").get(null);
            Class<?> eventType = Class.forName("net.fabricmc.fabric.api.event.Event");
            Object invoker = eventType.getMethod("invoker").invoke(event);
            var method = java.util.Arrays.stream(callback.getMethods())
                    .filter(m -> m.getName().equals("interact") && m.getParameterCount() == 5).findFirst().orElseThrow();
            Object result = method.invoke(invoker, player, player.level(), InteractionHand.MAIN_HAND, target, null);
            if (result != net.minecraft.world.InteractionResult.PASS) return;
        } catch (ClassNotFoundException forge) {
            // Forge/NeoForge dispatch the event from Player.interactOn itself.
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Actual Fabric interaction callback failed", error);
        }
        player.interactOn(target, InteractionHand.MAIN_HAND);
    }

    private static void verifyRawPacketAuthority(MinecraftServer server, ServerPlayer player, LivingEntity target,
            String mod) throws ReflectiveOperationException {
        String storageName = mod.equals("pet_home") ? "com.github.yzqdev.pethome.server.entity.CitadelEntityData"
                : "com.github.alexthe666.citadel.server.entity.CitadelEntityData";
        String packetName = mod.equals("pet_home") ? "com.github.yzqdev.pethome.network.PropertiesMessage"
                : "com.github.alexthe666.citadel.server.message.PropertiesMessage";
        Class<?> packet;
        try { packet = Class.forName(packetName); }
        catch (ClassNotFoundException split) {
            if (!mod.equals("pet_home")) throw split;
            packetName = "com.github.yzqdev.pethome.network.EntityDataTagUpdatePacket";
            packet = Class.forName(packetName);
        }
        Class<?> handler;
        try { handler = Class.forName(packetName + "$Handler"); }
        catch (ClassNotFoundException fabric) { handler = packet; }
        var handle = java.util.Arrays.stream(handler.getDeclaredMethods()).filter(m ->
                (m.getName().equals("handleServer") || m.getName().equals("handle")
                        || m.getName().equals("handleEntityTagUpdateFromClient")) && m.getParameterCount() == 2)
                .findFirst().orElseThrow();
        handle.setAccessible(true);
        Object context = handle.getName().equals("handleEntityTagUpdateFromClient") ? player
                : rawPacketContext(handle.getParameterTypes()[1], player, server);
        var getter = Class.forName(storageName).getMethod("getCitadelTag", LivingEntity.class);
        var before = ((net.minecraft.nbt.CompoundTag)getter.invoke(null, target)).copy();
        var forged = before.copy();
        forged.putInt("EchoCollarForgedPacket", 987654);
        String property = mod.equals("pet_home") ? "PetHomeTagUpdate" : "CitadelTagUpdate";
        sendTag(handle, packet, context, property, forged, target.getId());
        drainPacketTasks(server);
        check(before.equals(getter.invoke(null, target)), "owner raw packet cannot overwrite an Echo collar");
        var ordinary = net.minecraft.world.entity.EntityType.WOLF.create(player.level());
        check(ordinary != null, "ordinary packet target");
        ordinary.setOwnerUUID(player.getUUID());
        ordinary.setTame(true);
        ordinary.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        player.level().addFreshEntity(ordinary);
        try {
            var data = ((net.minecraft.nbt.CompoundTag)getter.invoke(null, ordinary)).copy();
            data.putInt("EchoOrdinaryPacketProbe", 123);
            sendTag(handle, packet, context, property, data, ordinary.getId());
            drainPacketTasks(server);
            check(((net.minecraft.nbt.CompoundTag)getter.invoke(null, ordinary)).contains("EchoOrdinaryPacketProbe"),
                    "ordinary owned pet packet still reaches original handler");
        } finally { ordinary.discard(); }
        org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[PetCollarPacketSelfTest] PASS echo=server-owned ordinary=passthrough");
    }

    private static void sendTag(java.lang.reflect.Method handler, Class<?> packet, Object context, String property,
                                net.minecraft.nbt.CompoundTag tag, int entityId) throws ReflectiveOperationException {
        if (handler.getName().equals("handleEntityTagUpdateFromClient")) {
            tag.putInt("EntityId", entityId);
            handler.invoke(null, context, tag);
            return;
        }
        Object message = packet.getName().endsWith(".EntityDataTagUpdatePacket")
                ? packet.getConstructor(int.class, net.minecraft.nbt.CompoundTag.class).newInstance(entityId, tag)
                : packet.getConstructor(String.class, net.minecraft.nbt.CompoundTag.class, int.class)
                        .newInstance(property, tag, entityId);
        handler.invoke(null, message, context);
    }

    private static void drainPacketTasks(MinecraftServer server) {
        // The real handler may enqueue a second task from inside our first server task.
        // A queued barrier exercises that work before assertions or fixture cleanup.
        var completed = new java.util.concurrent.atomic.AtomicBoolean();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> completed.set(true)));
        server.managedBlock(completed::get);
    }

    private static Object rawPacketContext(Class<?> type, ServerPlayer player, MinecraftServer server)
            throws ReflectiveOperationException {
        if (type.isInstance(player)) return player;
        if (java.util.function.Supplier.class.isAssignableFrom(type)) {
            Connection wire = null;
            for (Class<?> parent = player.connection.getClass(); parent != null; parent = parent.getSuperclass()) {
                for (var field : parent.getDeclaredFields()) if (field.getType() == Connection.class) {
                    field.setAccessible(true); wire = (Connection)field.get(player.connection); break;
                }
                if (wire != null) break;
            }
            check(wire != null, "recording Forge connection");
            Class<?> direction = Class.forName("net.minecraftforge.network.NetworkDirection");
            @SuppressWarnings({"rawtypes", "unchecked"}) Object inbound = Enum.valueOf((Class)direction, "PLAY_TO_SERVER");
            var constructor = Class.forName("net.minecraftforge.network.NetworkEvent$Context")
                    .getDeclaredConstructor(Connection.class, direction, int.class);
            constructor.setAccessible(true);
            Object context = constructor.newInstance(wire, inbound, 0);
            return (java.util.function.Supplier<Object>)() -> context;
        }
        if (!type.isInterface()) throw new IllegalStateException("Unsupported packet context " + type);
        return java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "player" -> player;
                case "server" -> server;
                case "enqueueWork" -> { ((Runnable)args[0]).run(); yield java.util.concurrent.CompletableFuture.completedFuture(null); }
                case "toString" -> "Echo collar packet test context";
                default -> throw new UnsupportedOperationException(method.getName());
            };
        });
    }

    private static boolean close(double a, double b) { return Math.abs(a - b) < 0.001; }
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Pet collar joint test: " + message);
    }
    private static final class Sink extends ServerGamePacketListenerImpl {
        Sink(MinecraftServer server, ServerPlayer player) {
            super(server, new Connection(PacketFlow.SERVERBOUND), player);
        }
        @Override public void send(Packet<?> packet) {}
    }
}
