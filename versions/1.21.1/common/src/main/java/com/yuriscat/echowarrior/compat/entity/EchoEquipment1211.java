package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211.GearChange;
import com.yuriscat.echowarrior.compat.item.*;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.compat.integration.EchoArmorPowers1211;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.SimpleContainer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import com.yuriscat.echowarrior.entity.EchoGearWear;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.DiggerItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The binding owns the five stacks. Living equipment views participate in combat and
 * synchronization but are never stored in the mob's physical armor/hand lists. */
public final class EchoEquipment1211 {
    private final Mob mob;
    private final EntityDataAccessor<Integer> look;
    private static final List<Holder<Attribute>> ARMOR_STATS = List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
            Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE);
    private final ItemStack[] original = new ItemStack[5], views = new ItemStack[5], before = new ItemStack[5];
    private long inspectedRevision = Long.MIN_VALUE;
    private int trackedViewSlots;
    private float savedHealth, clampedHealth;
    private double attackRate = 1;
    private boolean viewEnchantments = true;
    private boolean struck, inWeaponHook;
    private final EchoArmorPowers1211 powers = new EchoArmorPowers1211();

    EchoEquipment1211(Mob mob, EntityDataAccessor<Integer> look) {
        this.mob = mob;
        this.look = look;
        Arrays.fill(original, ItemStack.EMPTY);
        Arrays.fill(views, ItemStack.EMPTY);
        Arrays.fill(before, ItemStack.EMPTY);
        for (var slot : EchoGear1211.SLOTS) mob.setDropChance(slot, 0);
    }

    int gearLook() { return mob.getEntityData().get(look); }
    void previewLook(int mode) { if (mob.level().isClientSide()) mob.getEntityData().set(look, mode); }
    double weaponRate() { return attackRate; }
    private EchoWarriorEntity1211 echo() { return (EchoWarriorEntity1211)mob; }

    ItemStack view(EquipmentSlot slot) {
        int i = EchoGear1211.index(slot);
        return i >= 0 ? views[i] : ItemStack.EMPTY;
    }

    /** Mirror the provenance of vanilla's last equipment snapshot, which stores copies. */
    public final boolean trackSummonerView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear1211.index(slot);
        if (i < 0) return false;
        boolean view = views[i] == stack;
        if (view) trackedViewSlots |= 1 << i;
        else trackedViewSlots &= ~(1 << i);
        return view;
    }

    public final boolean wasSummonerView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear1211.index(slot);
        return i >= 0 && (views[i] == stack || (trackedViewSlots & (1 << i)) != 0);
    }

    /** 1.21.1 runs location effects inside the vanilla modifier callback. If a bound view
     * has no enchantment modifiers, the Mixin must still run those effects once. */
    public boolean applyEnchantedModifiers(ItemStack stack, EquipmentSlot slot,
                                           java.util.function.BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        if (!stack.isEnchanted()) return false;
        boolean[] applied = {false};
        EnchantmentHelper.forEachModifier(stack, slot, (attribute, modifier) -> {
            applied[0] = true;
            consumer.accept(attribute, modifier);
        });
        return applied[0];
    }

    void onRead(float health) {
        // LivingEntity loads only permanent attributes and clamps health before the gear
        // or accessories are known. Resolve the authoritative binding on the server thread.
        clampedHealth = mob.getHealth();
        savedHealth = Float.isFinite(health) && clampedHealth > 0 && clampedHealth == mob.getMaxHealth()
                && health > clampedHealth ? health : 0;
        inspectedRevision = Long.MIN_VALUE;
    }

    void prepare() {
        if (mob.level() instanceof ServerLevel server && echo().getSummonerUuid() != null && mob.isAlive()) {
            if (savedHealth > 0) {
                var binding = EchoBindingSavedData1211.get(server.getServer()).get(echo().getSummonerUuid());
                if (binding != null && binding.active() && mob.getUUID().equals(binding.spiritId())
                        && echo().getBindingGeneration() == binding.generation() && mob.getHealth() == clampedHealth) {
                    EchoAccessorySystem1211.apply(echo(), binding.accessories());
                    refreshGear();
                    mob.setHealth(Math.min(savedHealth, mob.getMaxHealth()));
                }
                savedHealth = 0;
            }
            long revision = EchoBindingSystem1211.stateRevision(server, echo().getSummonerUuid());
            if (inspectedRevision != revision) refreshGear();
        }
    }

    void tick() {
        if (mob.level() instanceof ServerLevel server && mob.isAlive() && !mob.isRemoved() && echo().getSummonerUuid() != null) {
            powers.tick(server, echo());
            for (int i = 0; i < views.length; i++) {
                if (!views[i].isEmpty() && EchoGearConfig.get().modSpecialEffects)
                    views[i].inventoryTick(server, mob, EchoGear1211.SLOTS[i].getIndex(), i == 4);
            }
            flushGear();
        }
    }

    public void refreshGear() {
        if (!(mob.level() instanceof ServerLevel server) || echo().getSummonerUuid() == null) return;
        var uuid = echo().getSummonerUuid();
        inspectedRevision = EchoBindingSystem1211.stateRevision(server, uuid);
        var gear = EchoBindingSystem1211.gear(server, uuid);
        var bag = new SimpleContainer(EchoGear1211.END);
        for (int i = 0; i < views.length; i++) bag.setItem(EchoGear1211.START + i, gear.get(i));
        mob.getEntityData().set(look, EchoBindingSystem1211.gearLook(server, uuid));
        boolean archer = EchoGear1211.archer(echo().heroType());
        boolean inherit = EchoGearConfig.get().equipmentEnchantments;
        boolean rebuild = viewEnchantments != inherit;
        viewEnchantments = inherit;
        for (int i = 0; i < views.length; i++) {
            ItemStack stack = bag.getItem(EchoGear1211.START + i);
            if (i == 4 && !archer && EchoGear1211.ranged(stack)) stack = ItemStack.EMPTY;
            if (!rebuild && ItemStack.matches(stack, original[i])) continue;
            original[i] = stack.copy();
            ItemStack view = stack.copy();
            if (!view.isEmpty() && !inherit) {
                view.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            }
            views[i] = view;
            before[i] = view.copy();
            mob.setDropChance(EchoGear1211.SLOTS[i], 0);
        }
        attackRate = EchoGear1211.speed(original[4]);
        powers.refresh(echo(), server);
        for (var attribute : ARMOR_STATS) {
            var instance = mob.getAttribute(attribute);
            if (instance == null) continue;
            var id = EchoWarrior1211.id("summoner_equipment");
            double bonus = EchoGear1211.armorBonus(bag, attribute, instance.getBaseValue());
            if (attribute == Attributes.ATTACK_DAMAGE && !archer)
                bonus += EchoGear1211.damage(original[4], false, instance.getBaseValue());
            var previous = instance.getModifier(id);
            if (previous != null && previous.amount() == bonus) continue;
            instance.removeModifier(id);
            if (Double.isFinite(bonus) && bonus != 0)
                instance.addTransientModifier(new AttributeModifier(id, bonus, AttributeModifier.Operation.ADD_VALUE));
        }
        if (mob.getHealth() > mob.getMaxHealth()) mob.setHealth(mob.getMaxHealth());
    }

    /** Preserve the original attribute and enchantment components when merging changed durability or energy. */
    public void flushGear() {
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
                next.set(DataComponents.ATTRIBUTE_MODIFIERS, original[i].get(DataComponents.ATTRIBUTE_MODIFIERS));
                if (!viewEnchantments)
                    next.set(DataComponents.ENCHANTMENTS, original[i].get(DataComponents.ENCHANTMENTS));
                // A callback that only rebuilt the view's modifiers did not spend or change the real item.
                if (ItemStack.matches(next, original[i])) {
                    before[i] = views[i].copy();
                    continue;
                }
            }
            if (changes == null) changes = new ArrayList<>(5);
            changes.add(new GearChange(EchoGear1211.START + i, original[i], next));
        }
        if (changes != null) {
            boolean merged = EchoBindingSystem1211.spendGear(server, echo(), changes);
            committed = merged;
            for (var change : changes) {
                int i = change.index() - EchoGear1211.START;
                if (!merged) {
                    views[i] = before[i].copy();
                    refresh = true;
                    continue;
                }
                original[i] = change.after();
                before[i] = views[i].copy();
                if (original[i].isEmpty()) refresh = true;
            }
        }
        if (refresh) refreshGear();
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
        if (!viewEnchantments) refreshGear();
        // A lethal hit may still have a weapon callback on the stack. Keep the same live object.
        return EchoGearWear.mend(xp, views, mob.getRandom(),
                i -> views[i].getEnchantments().keySet().stream().anyMatch(enchantment ->
                        enchantment.value().matchingSlot(EchoGear1211.SLOTS[i])
                        && enchantment.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP)),
                (i, left) -> EnchantmentHelper.modifyDurabilityToRepairFromXp(server, views[i], left), this::commitGear);
    }

    public float absorb(float remaining) {
        if (mob.level() instanceof ServerLevel server && echo().getSummonerUuid() != null) {
            remaining = powers.absorb(server, echo(), remaining);
            flushGear();
        }
        return remaining;
    }

    double archerBonus(boolean ranged) {
        return EchoGear1211.damage(original[4], ranged, mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
    }

    ItemStack equippedBow() { return EchoGear1211.ranged(views[4]) ? views[4] : ItemStack.EMPTY; }

    /** Called once per authored damage phase, including a phase whose collision window spans three ticks. */
    void beginStrike() { struck = false; }

    boolean strike(ServerLevel world, LivingEntity target, DamageSource source, float amount) {
        return strike(world, target, source, amount, EchoGearConfig.get().weaponAreaEffectMode);
    }

    final boolean strike(ServerLevel world, LivingEntity target, DamageSource source, float amount, String mode) {
        ItemStack item = views[4];
        if (item.isEmpty() || EchoGear1211.ranged(item) || inWeaponHook) return target.hurt(source, amount);
        var settings = EchoGearConfig.get();
        boolean primary = !struck;
        boolean party = "party".equals(mode);
        boolean sweep = "restore".equals(mode) && item.is(ItemTags.SWORDS);
        boolean proc = primary || party || sweep;
        if (settings.equipmentEnchantments) {
            float enhanced = EnchantmentHelper.modifyDamage(world, item, target, source, amount);
            amount += (float)((enhanced - amount) * settings.weapon());
        }
        if (settings.modSpecialEffects)
            amount += (float)(item.getItem().getAttackDamageBonus(target, amount, source) * settings.weapon());
        if (!target.hurt(source, amount)) return false;
        struck = true;
        inWeaponHook = true;
        try {
            // In party mode a secondary effect must not spend the same swing's vanilla weapon cost again.
            boolean paidHit = settings.modSpecialEffects && (primary || party)
                    && item.getItem().hurtEnemy(item, target, mob);
            if (proc && settings.equipmentEnchantments) {
                float force = EnchantmentHelper.modifyKnockback(world, item, target, source, 0);
                if (force > 0) target.knockback(force * 0.5, mob.getX() - target.getX(), mob.getZ() - target.getZ());
                EnchantmentHelper.doPostAttackEffectsWithItemSource(world, target, source, item);
            }
            if (primary && !item.isEmpty()) {
                if (paidHit) item.getItem().postHurtEnemy(item, target, mob);
                else if (!settings.modSpecialEffects && item.isDamageableItem())
                    item.hurtAndBreak(item.getItem() instanceof DiggerItem ? 2 : 1, mob, EquipmentSlot.MAINHAND);
            }
        } finally {
            inWeaponHook = false;
            flushGear();
            if (target instanceof EchoWarriorEntity1211 other) other.flushGear();
        }
        return true;
    }
}
