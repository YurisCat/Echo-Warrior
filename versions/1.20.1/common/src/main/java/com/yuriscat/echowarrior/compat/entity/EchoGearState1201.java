package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.LegacyAttributes1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201.GearChange;
import com.yuriscat.echowarrior.compat.item.EchoGear1201;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import com.yuriscat.echowarrior.entity.EchoGearWear;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The binding owns the real stacks. These disposable views supply vanilla equipment packets and hooks. */
public final class EchoGearState1201 {
    private static final Attribute[] STATS = {Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.ATTACK_DAMAGE,
            Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE};
    private static final net.minecraft.resources.ResourceLocation BONUS = EchoWarrior1201.id("summoner_equipment");
    private final EchoWarriorEntity1201 echo;
    private final Mob mob;
    private final EntityDataAccessor<Integer> look;
    private final ItemStack[] original = new ItemStack[5], views = new ItemStack[5], before = new ItemStack[5];
    private final double[] base = new double[STATS.length];
    private long revision = Long.MIN_VALUE;
    private float savedHealth = -1, healthAfterRead;
    private EchoGearConfig.Settings settings;
    private int trackedSlots;
    private double attackRate = 1;
    private boolean inheritEnchantments = true, struck, inHook, secondaryHook;

    EchoGearState1201(EchoWarriorEntity1201 echo, EntityDataAccessor<Integer> look) {
        this.echo = echo;
        this.mob = (Mob) echo;
        this.look = look;
        Arrays.fill(original, ItemStack.EMPTY);
        Arrays.fill(views, ItemStack.EMPTY);
        Arrays.fill(before, ItemStack.EMPTY);
        for (var slot : EchoGear1201.SLOTS) mob.setDropChance(slot, 0);
    }

    int look() { return mob.getEntityData().get(look); }
    void previewLook(int value) { if (mob.level().isClientSide()) mob.getEntityData().set(look, value); }
    double weaponRate() { return attackRate; }
    ItemStack view(EquipmentSlot slot) {
        int i = EchoGear1201.index(slot);
        return i < 0 ? ItemStack.EMPTY : views[i];
    }

    // On removal vanilla passes its detached copy. Remember which slots supplied a view at the last scan.
    public boolean wasView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear1201.index(slot);
        if (i < 0) return false;
        boolean skip = (trackedSlots & 1 << i) != 0 || views[i] == stack;
        trackedSlots &= ~(1 << i);
        return skip;
    }

    public boolean trackView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear1201.index(slot);
        if (i < 0) return false;
        boolean skip = views[i] == stack;
        if (skip) trackedSlots |= 1 << i;
        else trackedSlots &= ~(1 << i);
        return skip;
    }

    /** Vanilla reads Health before transient maximum-health modifiers. Only restore the unclamped
     * value for the authoritative generation and if no damage has happened since deserialization. */
    void afterLoad(net.minecraft.nbt.CompoundTag tag) {
        if (!(mob.level() instanceof ServerLevel server) || echo.getSummonerId() == null) return;
        revision = Long.MIN_VALUE;
        savedHealth = tag.getFloat("Health");
        healthAfterRead = mob.getHealth();
        if (server.getServer().isSameThread()) beforeTick();
    }

    void beforeTick() {
        if (mob.level() instanceof ServerLevel server && mob.isAlive() && echo.getSummonerId() != null
                && (revision != EchoBindingSystem1201.stateRevision(server, echo.getSummonerId())
                || settings != EchoGearConfig.get())) refresh();
    }

    void afterTick() {
        if (!(mob.level() instanceof ServerLevel) || !mob.isAlive() || mob.isRemoved()) return;
        if (EchoGearConfig.get().modSpecialEffects) {
            for (int i = 0; i < views.length; i++) if (!views[i].isEmpty())
                views[i].inventoryTick(mob.level(), mob, EchoGear1201.SLOTS[i].getIndex(), i == 4);
        }
        flush();
    }

    void afterBaseChange() {
        if (!(mob.level() instanceof ServerLevel) || echo.getSummonerId() == null) return;
        beforeTick();
        for (int i = 0; i < STATS.length; i++) {
            var instance = mob.getAttribute(STATS[i]);
            if (instance != null && base[i] != instance.getBaseValue()) { applyStats(); break; }
        }
    }

    void refresh() {
        if (!(mob.level() instanceof ServerLevel server) || echo.getSummonerId() == null) return;
        revision = EchoBindingSystem1201.stateRevision(server, echo.getSummonerId());
        var gear = EchoBindingSystem1201.gear(server, echo.getSummonerId());
        mob.getEntityData().set(look, EchoBindingSystem1201.gearLook(server, echo.getSummonerId()));
        settings = EchoGearConfig.get();
        boolean rebuild = inheritEnchantments != settings.equipmentEnchantments;
        inheritEnchantments = settings.equipmentEnchantments;
        for (int i = 0; i < views.length; i++) {
            ItemStack stack = gear.get(i);
            if (i == 4 && !EchoGear1201.archer(echo.heroType()) && EchoGear1201.ranged(stack)) stack = ItemStack.EMPTY;
            if (!rebuild && ItemStack.matches(stack, original[i])) continue;
            original[i] = stack;
            ItemStack view = stack.copy();
            if (!view.isEmpty() && !inheritEnchantments && view.isEnchanted()) {
                view.removeTagKey("Enchantments");
            }
            views[i] = view;
            before[i] = view.copy();
            mob.setDropChance(EchoGear1201.SLOTS[i], 0);
        }
        attackRate = EchoGear1201.speed(original[4]);
        applyStats();
        if (savedHealth > healthAfterRead && mob.getHealth() == healthAfterRead && mob.isAlive()) {
            var binding = com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201.get(server.getServer()).get(echo.getSummonerId());
            if (binding != null && binding.active() && binding.generation() == echo.getBindingGeneration()
                    && mob.getUUID().equals(binding.spiritId())) mob.setHealth(Math.min(savedHealth, mob.getMaxHealth()));
        }
        savedHealth = -1;
    }

    private void applyStats() {
        for (int i = 0; i < STATS.length; i++) {
            var attribute = STATS[i];
            var instance = mob.getAttribute(attribute);
            if (instance == null) continue;
            base[i] = instance.getBaseValue();
            double bonus = EchoGear1201.armorBonus(j -> original[j], attribute, base[i]);
            if (attribute == Attributes.ATTACK_DAMAGE && !EchoGear1201.archer(echo.heroType()))
                bonus += EchoGear1201.damage(original[4], false, base[i]);
            var id = LegacyAttributes1201.id(BONUS);
            var previous = instance.getModifier(id);
            if (previous != null && previous.getAmount() == bonus) continue;
            if (previous != null) instance.removeModifier(id);
            if (Double.isFinite(bonus) && bonus != 0)
                instance.addTransientModifier(LegacyAttributes1201.create(BONUS, bonus, AttributeModifier.Operation.ADDITION));
        }
        if (mob.getHealth() > mob.getMaxHealth()) mob.setHealth(mob.getMaxHealth());
    }

    private static void preserve(ItemStack real, ItemStack next, String key) {
        var tag = real.getTag();
        if (tag != null && tag.contains(key)) next.getOrCreateTag().put(key, tag.get(key).copy());
        else next.removeTagKey(key);
    }

    /** Merge resource use and breakage atomically. Never serialize view-only modifiers over the source item. */
    void flush() {
        commitGear();
    }

    private boolean commitGear() {
        if (!(mob.level() instanceof ServerLevel server)) return false;
        boolean committed = false;
        boolean refresh = false;
        List<GearChange> changes = null;
        for (int i = 0; i < views.length; i++) {
            if (ItemStack.matches(before[i], views[i])) continue;
            var next = views[i].copy();
            if (!next.isEmpty()) {
                if (!ItemStack.isSameItem(next, original[i])) { views[i] = before[i].copy(); refresh = true; continue; }
                next.setCount(1);
                preserve(original[i], next, "AttributeModifiers");
                if (!inheritEnchantments) preserve(original[i], next, "Enchantments");
                if (ItemStack.matches(next, original[i])) { before[i] = views[i].copy(); continue; }
            }
            if (changes == null) changes = new ArrayList<>(5);
            changes.add(new GearChange(EchoGear1201.START + i, original[i], next));
        }
        if (changes != null) {
            boolean merged = EchoBindingSystem1201.spendGear(server, echo, changes);
            committed = merged;
            for (var change : changes) {
                int i = change.index() - EchoGear1201.START;
                if (!merged) { views[i] = before[i].copy(); refresh = true; continue; }
                original[i] = change.after();
                before[i] = views[i].copy();
                if (original[i].isEmpty()) refresh = true;
            }
        }
        if (refresh) refresh();
        return committed;
    }

    /** Identity is intentional. Copies, e.g. projectiles and menu previews, are not equipment. */
    public int wearSlot(ItemStack stack) {
        if (!stack.isEmpty()) {
            for (int i = 0; i < views.length; i++) if (views[i] == stack) return i;
        }
        return -1;
    }

    public int mendGear(int xp) {
        if (xp <= 0 || !EchoGearConfig.get().equipmentEnchantments || !(mob.level() instanceof ServerLevel server)) return xp;
        if (!inheritEnchantments) refresh();
        // A lethal hit may still have a weapon callback on the stack. Keep the same live object.
        return EchoGearWear.mend(xp, views, mob.getRandom(),
                i -> EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, views[i]) > 0,
                (i, left) -> (int)Math.min(Integer.MAX_VALUE, 2L * left), this::commitGear);
    }

    void hurtArmor(DamageSource source, float amount, boolean helmetOnly) {
        if (!(mob.level() instanceof ServerLevel) || amount <= 0) return;
        int cost = Math.max(1, (int)(amount / 4));
        for (int i = 0; i < (helmetOnly ? 1 : 4); i++) {
            ItemStack stack = views[i];
            if (stack.isEmpty() || source.is(DamageTypeTags.IS_FIRE) && stack.getItem().isFireResistant()) continue;
            var slot = EchoGear1201.SLOTS[i];
            stack.hurtAndBreak(cost, mob, entity -> entity.broadcastBreakEvent(slot));
        }
        flush();
    }

    double archerBonus(boolean ranged) {
        return EchoGear1201.damage(original[4], ranged, mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
    }
    ItemStack equippedBow() {
        // Vanilla equipment packets populate the client's normal slots, never the server-only views.
        ItemStack weapon = mob.level().isClientSide() ? mob.getMainHandItem() : views[4];
        return EchoGear1201.ranged(weapon) ? weapon : ItemStack.EMPTY;
    }
    public boolean waiveExtraDurability(ItemStack stack) { return secondaryHook && stack == views[4]; }
    void beginStrike() { struck = false; }
    boolean strike(LivingEntity target, DamageSource source, float amount) {
        return strike(target, source, amount, EchoGearConfig.get().weaponAreaEffectMode);
    }

    boolean strike(LivingEntity target, DamageSource source, float amount, String mode) {
        ItemStack item = views[4];
        if (item.isEmpty() || EchoGear1201.ranged(item) || inHook) return target.hurt(source, amount);
        var config = EchoGearConfig.get();
        boolean primary = !struck, party = "party".equals(mode);
        boolean proc = primary || party || "restore".equals(mode) && (item.getItem() instanceof SwordItem || item.is(ItemTags.SWORDS));
        if (config.equipmentEnchantments)
            amount += (float)(EnchantmentHelper.getDamageBonus(item, target.getMobType()) * config.weapon());
        if (!target.hurt(source, amount)) return false;
        struck = true;
        inHook = true;
        try {
            if (proc && config.equipmentEnchantments) {
                int fire = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FIRE_ASPECT, item);
                if (fire > 0) target.setSecondsOnFire(4 * fire);
                int knockback = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.KNOCKBACK, item);
                if (knockback > 0) target.knockback(knockback * 0.5, mob.getX() - target.getX(), mob.getZ() - target.getZ());
                EnchantmentHelper.doPostDamageEffects(mob, target);
            }
            EnchantmentHelper.doPostHurtEffects(target, mob);
            if (config.modSpecialEffects && (primary || party)) {
                // 1.20 combines hit callbacks and ordinary durability in Item.hurtEnemy. Additional
                // party targets still pay mod resource costs, but cannot charge wear for the same swing.
                secondaryHook = !primary;
                item.getItem().hurtEnemy(item, target, mob);
            } else if (primary) {
                item.hurtAndBreak(item.getItem() instanceof DiggerItem ? 2 : 1, mob,
                        entity -> entity.broadcastBreakEvent(EquipmentSlot.MAINHAND));
            }
        } finally {
            secondaryHook = inHook = false;
            flush();
            if (target instanceof EchoWarriorEntity1201 other) other.flushGear();
        }
        return true;
    }
}
