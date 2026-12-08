package com.yuriscat.echowarrior.compat.integration;

import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Use the installed Forge interaction event and both actual TBF packet handlers. */
final class MobEnchantRecallSelfTest1201 {
    interface PacketAction { void run() throws ReflectiveOperationException; }
    private static final String PROTECTION = "enchantwithmob:protection";

    static void run(ServerPlayer player, EchoBindingSavedData1201.Binding binding, ItemStack mirror,
                    PacketAction recall, PacketAction summon) throws ReflectiveOperationException {
        if (!MobEnchantRelic1201.enabled()) return;
        binding.mirrorTo(mirror);
        var previous = player.getMainHandItem();
        try {
            float[] losses = new float[2];
            boolean[] retained = new boolean[2];
            var initial = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            float plain = damage(initial);
            float enchanted = 0;
            for (int route = 0; route < 2; route++) {
                var live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
                if (protection(live) == 0) {
                    interact(player, live, book());
                }
                if (protection(live) != 4) throw new IllegalStateException("Protection IV book did not apply");
                enchanted = damage(live);
                binding.setFuel(300);
                binding.mirrorTo(mirror);
                if (route == 0) {
                    if (!EchoBindingSystem1201.dismiss(player.serverLevel(), mirror)
                            || !EchoBindingSystem1201.summonNew(player.serverLevel(), player, mirror).succeeded())
                        throw new IllegalStateException("Ordinary recall cycle failed");
                } else {
                    recall.run();
                    if (binding.active()) throw new IllegalStateException("TBF recall failed");
                    summon.run();
                }
                var fresh = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
                if (fresh == live) throw new IllegalStateException("Expected a new incarnation");
                retained[route] = protection(fresh) == 4;
                losses[route] = damage(fresh);
            }
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[MobEnchantRecall] protectionIV plainDamage={} bookDamage={} summonerRetained={} summonerDamage={} secondRoute={} retained={} damage={}",
                    plain, enchanted, retained[0], losses[0], TbfBridge1201.enabled() ? "TBF" : "summoner", retained[1], losses[1]);
            if (!(enchanted < plain) || !retained[0] || !retained[1]
                    || Math.abs(losses[0]-enchanted) > 0.001F || Math.abs(losses[1]-enchanted) > 0.001F)
                throw new IllegalStateException("Protection IV must keep its actual damage reduction through both recall routes");
            var live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            verifyDisk(player, binding.relic(), enchanted);
            verifyRelicAndSwitch(player, binding, mirror, live);
            addCasterSpeed(live, player);
            recall.run();
            if (binding.active()) throw new IllegalStateException("Mixed enchant recall failed");
            binding.setFuel(300);
            summon.run();
            var old = live;
            live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            MobEnchantRelic1201.clear(old);
            if (level(live,"enchantwithmob:fast") != 0 || protection(live) != 4
                    || binding.relic().getTagElement("EchoWarriorMobEnchantBooks") == null)
                throw new IllegalStateException("Temporary enchant or stale entity crossed generations");
            var caster = new net.minecraft.world.entity.monster.Zombie(live.level());
            caster.setPos(live.position());
            addCasterSpeed(live, caster);
            caster.setPos(live.position().add(64, 0, 0));
            live.tick();
            if (level(live, "enchantwithmob:fast") != 0 || protection(live) != 4)
                throw new IllegalStateException("Natural caster expiry must preserve the ordinary book");
            recall.run();
            if (binding.active()) throw new IllegalStateException("Recall after caster expiry failed");
            binding.setFuel(300);
            summon.run();
            live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            float afterExpiry = damage(live);
            if (protection(live) != 4 || level(live, "enchantwithmob:fast") != 0
                    || Math.abs(afterExpiry - enchanted) > 0.001F)
                throw new IllegalStateException("Caster expiry lost book damage reduction after resummon");
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[MobEnchantRecall] casterExpired=true protectionAfterRecall=4 damage={}", afterExpiry);
            interact(player, live, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("enchantwithmob", "mob_unenchant_book"))));
            recall.run();
            if (binding.active() || protection(live) != 0) throw new IllegalStateException("Remove and recall failed");
            binding.setFuel(300);
            summon.run();
            live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            if (protection(live) != 0 || Math.abs(damage(live)-plain) > 0.001F)
                throw new IllegalStateException("Removed Protection returned");
            interact(player, live, book());
            live.invulnerableTime = 0;
            var killer = new net.minecraft.world.entity.monster.Zombie(live.level());
            live.hurt(live.damageSources().mobAttack(killer), 10000);
            if (live.isAlive() || binding.active()) throw new IllegalStateException("Test death failed");
            binding.setFuel(300);
            summon.run();
            live = EchoBindingSystem1201.findLoaded(player.server, binding.spiritId()).livingEntity();
            float afterDeath = damage(live);
            if (protection(live) != 4 || Math.abs(afterDeath - enchanted) > 0.001F)
                throw new IllegalStateException("Death lost the same relic's Protection IV or its damage reduction");
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[MobEnchantRecall] protectionAfterDeath=4 damage={} plainDamage={}", afterDeath, plain);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[MobEnchantRecall] PASS removal, death, temporary effects, stale entity and both recall routes");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
    }

    private static void addCasterSpeed(LivingEntity target, LivingEntity caster) throws ReflectiveOperationException {
        var cap = Class.forName("baguchan.enchantwithmob.api.IEnchantCap").getMethod("getEnchantCap").invoke(target);
        var utils = Class.forName("baguchan.enchantwithmob.utils.MobEnchantUtils");
        Object fast = utils.getMethod("getEnchantFromString", String.class).invoke(null, "enchantwithmob:fast");
        cap.getClass().getMethod("addMobEnchantFromOwner", LivingEntity.class,
                Class.forName("baguchan.enchantwithmob.mobenchant.MobEnchant"), int.class, LivingEntity.class)
                .invoke(cap, target, fast, 1, caster);
        if (level(target, "enchantwithmob:fast") != 1) throw new IllegalStateException("Temporary enchant setup failed");
    }

    private static ItemStack book() {
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("enchantwithmob", "mob_enchant_book")));
        var entry = new CompoundTag();
        entry.putString("MobEnchant", PROTECTION);
        entry.putInt("EnchantLevel", 4);
        var list = new ListTag();
        list.add(entry);
        stack.getOrCreateTag().put("StoredMobEnchants", list);
        return stack;
    }

    private static void verifyRelicAndSwitch(ServerPlayer player, EchoBindingSavedData1201.Binding binding,
                                             ItemStack summoner, LivingEntity live) throws ReflectiveOperationException {
        // Simulate two restarts with different settings without changing the test server's on-disk config.
        var field = com.yuriscat.echowarrior.compat.binding.EchoBindingConfig1201.class.getDeclaredField("instance");
        field.setAccessible(true);
        var config = (com.yuriscat.echowarrior.compat.binding.EchoBindingConfig1201)field.get(null);
        var donor = binding.relic();
        var other = new ItemStack(donor.getItem());
        com.yuriscat.echowarrior.compat.item.EchoRelicState1201.ensureInitialized(other, player.getRandom(), player.serverLevel().getGameTime());
        var hero = com.yuriscat.echowarrior.compat.ModContent1201.ROMAN_LEGIONARY_ECHO.create(player.serverLevel());
        boolean previous = config.preserveEnchantWithMobBooks;
        try {
            config.preserveEnchantWithMobBooks = false;
            MobEnchantRelic1201.restore(hero, donor);
            if (protection(hero) != 0 || MobEnchantRelic1201.beforeBook(live, book()) >= 0)
                throw new IllegalStateException("Disabled compatibility still restored or captured a book");
            config.preserveEnchantWithMobBooks = true;
            MobEnchantRelic1201.restore(hero, other);
            if (protection(hero) != 0) throw new IllegalStateException("Different relic inherited Protection");
            MobEnchantRelic1201.restore(hero, donor);
            if (protection(hero) != 4 || MobEnchantRelic1201.beforeBook(live, summoner) >= 0)
                throw new IllegalStateException("Stored book did not survive opt-out or accepted a non-book");
        } finally {
            config.preserveEnchantWithMobBooks = previous;
            hero.discard();
        }
    }

    private static void verifyDisk(ServerPlayer player, ItemStack relic, float enchantedDamage) {
        var file = player.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("echo-warrior-mob-enchant-selftest.nbt").toFile();
        try {
            boolean reload = file.isFile();
            if (reload) {
                var record = net.minecraft.nbt.NbtIo.readCompressed(file);
                var stored = ItemStack.of(record.getCompound("Relic"));
                var hero = com.yuriscat.echowarrior.compat.ModContent1201.ROMAN_LEGIONARY_ECHO.create(player.serverLevel());
                try {
                    hero.applyRelicState(stored, false);
                    MobEnchantRelic1201.restore(hero, stored);
                    MobEnchantRelic1201.restore(hero, stored);
                    if (protection(hero) != 4 || Math.abs(damage(hero)-record.getFloat("Damage")) > 0.001F)
                        throw new IllegalStateException("Restart lost or duplicated the enchant");
                } finally { hero.discard(); }
            }
            var record = new CompoundTag();
            record.put("Relic", relic.save(new CompoundTag()));
            record.putFloat("Damage", enchantedDamage);
            net.minecraft.nbt.NbtIo.writeCompressed(record, file);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[MobEnchantRecall] disk={}", reload ? "reloaded" : "written");
        } catch (java.io.IOException ex) { throw new IllegalStateException("Enchanted relic disk fixture failed", ex); }
    }

    private static void interact(ServerPlayer player, LivingEntity target, ItemStack book) throws ReflectiveOperationException {
        player.getCooldowns().removeCooldown(book.getItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        var eventClass = Class.forName("net.minecraftforge.event.entity.player.PlayerInteractEvent$EntityInteract");
        var event = eventClass.getConstructor(Player.class, InteractionHand.class, Entity.class)
                .newInstance(player, InteractionHand.MAIN_HAND, target);
        var bus = Class.forName("net.minecraftforge.common.MinecraftForge").getField("EVENT_BUS").get(null);
        Class.forName("net.minecraftforge.eventbus.api.IEventBus").getMethod("post",
                Class.forName("net.minecraftforge.eventbus.api.Event")).invoke(bus, event);
    }

    private static int protection(LivingEntity entity) {
        return level(entity, PROTECTION);
    }

    private static int level(LivingEntity entity, String id) {
        var nbt = entity.saveWithoutId(new CompoundTag()).getCompound("MobEnchantData");
        int result = 0;
        for (Tag tag : nbt.getList("StoredMobEnchants", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag)tag;
            if (id.equals(entry.getString("MobEnchant"))) {
                if (result != 0) throw new IllegalStateException("Duplicate enchant " + id);
                result = entry.getInt("EnchantLevel");
            }
        }
        return result;
    }

    private static float damage(LivingEntity target) {
        target.invulnerableTime = 0;
        target.setHealth(target.getMaxHealth());
        float before = target.getHealth();
        var zombie = new net.minecraft.world.entity.monster.Zombie(target.level());
        zombie.setPos(target.position().subtract(target.getLookAngle().scale(2)));
        if (!target.hurt(target.damageSources().mobAttack(zombie), 8F)) throw new IllegalStateException("Control hit failed");
        float loss = before - target.getHealth();
        target.setHealth(before);
        return loss;
    }
}
