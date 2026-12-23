package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.binding.EchoBindingSystem.GearChange;
import com.yuriscat.echowarrior.item.*;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import com.yuriscat.echowarrior.integration.EchoArmorPowers;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The summoner owns the items. Mob equipment queries see working views for vanilla enchantments
 * and passive hooks, but EntityEquipment never stores or drops a second inventory on the server.
 */
public abstract class EquippedEchoMob extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(
            EquippedEchoMob.class, EntityDataSerializers.INT);
    private static final List<Holder<Attribute>> ARMOR_STATS = List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
            Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE);
    private final ItemStack[] original = new ItemStack[5], views = new ItemStack[5], before = new ItemStack[5];
    private long inspectedRevision = Long.MIN_VALUE;
    private int trackedViewSlots;
    private double attackRate = 1;
    private boolean viewEnchantments = true;
    private boolean struck, inWeaponHook;
    private final EchoArmorPowers powers = new EchoArmorPowers();

    protected EquippedEchoMob(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        Arrays.fill(original, ItemStack.EMPTY);
        Arrays.fill(views, ItemStack.EMPTY);
        Arrays.fill(before, ItemStack.EMPTY);
        for (var slot : EchoGear.SLOTS) setDropChance(slot, 0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }
    public int gearLook() { return entityData.get(LOOK); }
    public void previewLook(int look) { if (level().isClientSide()) entityData.set(LOOK, look); }
    public double weaponRate() { return attackRate; }
    private EchoWarriorEntity echo() { return (EchoWarriorEntity)this; }

    // Pursuit must close the same gap as the hero's attack checks, especially at reduced reach.
    @Override protected net.minecraft.world.phys.AABB getAttackBoundingBox(double horizontalExpansion) {
        return super.getAttackBoundingBox(echo().heroType().attackReach(horizontalExpansion));
    }

    protected final boolean reducedMeleeReach() {
        return echo().heroType().attackReach(1.0) < 1.0;
    }

    // Close-range multipliers may put the desired centre distance inside the two bodies.
    // Allow only horizontal contact (plus a small rounding allowance), never a vertical gap.
    protected static final double CONTACT_MARGIN = 1.0 / 32.0;
    protected final boolean inMeleeContact(LivingEntity target) {
        return reducedMeleeReach() && getBoundingBox().inflate(CONTACT_MARGIN, 0, CONTACT_MARGIN)
                .intersects(target.getBoundingBox());
    }

    // A committed contact swing can be pushed apart by collision during its windup.
    // Only the original primary target gets this allowance, never pursuit or sweep targets.
    protected final boolean withinContactSwing(LivingEntity target, double startReach) {
        if (!reducedMeleeReach() || startReach > (getBbWidth() + target.getBbWidth()) * 0.5 + CONTACT_MARGIN) {
            return false;
        }
        var own = getBoundingBox();
        var other = target.getBoundingBox();
        if (own.maxY <= other.minY || own.minY >= other.maxY) return false;
        double dx = Math.max(0, Math.max(own.minX - other.maxX, other.minX - own.maxX));
        double dz = Math.max(0, Math.max(own.minZ - other.maxZ, other.minZ - own.maxZ));
        return dx * dx + dz * dz <= 0.25 * 0.25;
    }

    @Override public ItemStack getItemBySlot(EquipmentSlot slot) {
        int i = EchoGear.index(slot);
        if (views != null && i >= 0 && views[i] != null && !views[i].isEmpty()) return views[i];
        return super.getItemBySlot(slot);
    }

    /** Mirror the provenance of vanilla's last equipment snapshot, which stores copies. */
    public final boolean trackSummonerView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear.index(slot);
        if (i < 0) return false;
        boolean view = views[i] == stack;
        if (view) trackedViewSlots |= 1 << i;
        else trackedViewSlots &= ~(1 << i);
        return view;
    }

    public final boolean wasSummonerView(EquipmentSlot slot, ItemStack stack) {
        int i = EchoGear.index(slot);
        return i >= 0 && (views[i] == stack || (trackedViewSlots & (1 << i)) != 0);
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel server && echo().getSummonerUuid() != null && isAlive()) {
            long revision = EchoBindingSystem.stateRevision(server, echo().getSummonerUuid());
            if (inspectedRevision != revision) refreshGear();
        }
        super.tick();
        if (level() instanceof ServerLevel server && isAlive() && !isRemoved()) {
            powers.tick(server, echo());
            for (int i = 0; i < views.length; i++) {
                if (!views[i].isEmpty() && EchoGearConfig.get().modSpecialEffects)
                    views[i].inventoryTick(level(), this, EchoGear.SLOTS[i]);
            }
            flushGear();
        }
    }

    public void refreshGear() {
        if (!(level() instanceof ServerLevel server) || echo().getSummonerUuid() == null) return;
        var binding = EchoBindingSystem.binding(server, echo().getSummonerUuid());
        if (binding == null) return;
        inspectedRevision = binding.stateRevision();
        ItemStack summoner = binding.summonerState();
        var bag = EchoGear.contents(summoner);
        EchoIdentity.apply(this, bag.getItem(SummonerMenu.RELIC_SLOT));
        entityData.set(LOOK, EchoIdentity.look(summoner));
        boolean archer = EchoGear.archer(echo().heroType());
        boolean inherit = EchoGearConfig.get().equipmentEnchantments;
        boolean rebuild = viewEnchantments != inherit;
        viewEnchantments = inherit;
        for (int i = 0; i < views.length; i++) {
            ItemStack stack = bag.getItem(EchoGear.START + i);
            if (i == 4 && !archer && EchoGear.ranged(stack)) stack = ItemStack.EMPTY;
            if (!rebuild && ItemStack.matches(stack, original[i])) continue;
            original[i] = stack.copy();
            ItemStack view = stack.copy();
            if (!view.isEmpty() && !inherit) {
                view.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            }
            views[i] = view;
            before[i] = view.copy();
            setDropChance(EchoGear.SLOTS[i], 0);
        }
        attackRate = EchoGear.speed(original[4]);
        powers.refresh(echo(), summoner);
        for (var attribute : ARMOR_STATS) {
            var instance = getAttribute(attribute);
            if (instance == null) continue;
            var id = EchoWarrior.id("summoner_equipment");
            double bonus = EchoGear.armorBonus(bag, attribute, instance.getBaseValue());
            if (attribute == Attributes.ATTACK_DAMAGE && !archer)
                bonus += EchoGear.damage(original[4], false, instance.getBaseValue());
            var previous = instance.getModifier(id);
            if (previous != null && previous.amount() == bonus) continue;
            instance.removeModifier(id);
            if (Double.isFinite(bonus) && bonus != 0)
                instance.addTransientModifier(new AttributeModifier(id, bonus, AttributeModifier.Operation.ADD_VALUE));
        }
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    /** Preserve the original attribute and enchantment components when merging changed durability or energy. */
    public void flushGear() {
        commitGear();
    }

    private boolean commitGear() {
        if (!(level() instanceof ServerLevel server)) return false;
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
            changes.add(new GearChange(EchoGear.START + i, original[i], next));
        }
        if (changes != null) {
            boolean merged = EchoBindingSystem.spendGear(server, echo(), changes);
            committed = merged;
            for (var change : changes) {
                int i = change.index() - EchoGear.START;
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
        if (xp <= 0 || !EchoGearConfig.get().equipmentEnchantments || !(level() instanceof ServerLevel server)) return xp;
        if (!viewEnchantments) refreshGear();
        // A lethal hit may still have a weapon callback on the stack. Keep the same live object.
        return EchoGearWear.mend(xp, views, getRandom(),
                i -> views[i].getEnchantments().keySet().stream().anyMatch(enchantment ->
                        enchantment.value().matchingSlot(EchoGear.SLOTS[i])
                        && enchantment.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP)),
                (i, left) -> EnchantmentHelper.modifyDurabilityToRepairFromXp(server, views[i], left), this::commitGear);
    }

    @Override public void hurtArmor(DamageSource source, float damage) {
        doHurtEquipment(source, damage, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        flushGear();
    }

    @Override public void hurtHelmet(DamageSource source, float damage) {
        doHurtEquipment(source, damage, EquipmentSlot.HEAD);
        flushGear();
    }

    final float applyProtection(DamageSource source, float remaining) {
        remaining = EchoTalentSystem.modifyFinalIncomingDamage(this, source, remaining);
        if (level() instanceof ServerLevel server && echo().getSummonerUuid() != null) {
            remaining = powers.absorb(server, echo(), remaining);
            flushGear();
        }
        return applySkillProtection(source, remaining);
    }

    protected float applySkillProtection(DamageSource source, float remaining) { return remaining; }

    protected double archerBonus(boolean ranged) {
        return EchoGear.damage(original[4], ranged, getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
    }

    protected ItemStack equippedBow() { return EchoGear.ranged(views[4]) ? views[4] : ItemStack.EMPTY; }

    /** Called once per authored damage phase, including a phase whose collision window spans three ticks. */
    protected void beginStrike() { struck = false; }

    protected boolean strike(ServerLevel world, LivingEntity target, DamageSource source, float amount) {
        return strike(world, target, source, amount, EchoGearConfig.get().weaponAreaEffectMode);
    }

    final boolean strike(ServerLevel world, LivingEntity target, DamageSource source, float amount, String mode) {
        ItemStack item = views[4];
        if (item.isEmpty() || EchoGear.ranged(item) || inWeaponHook) return target.hurtServer(world, source, amount);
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
        if (!target.hurtServer(world, source, amount)) return false;
        struck = true;
        inWeaponHook = true;
        try {
            // In party mode a secondary effect must not spend the same swing's vanilla weapon cost again.
            if (settings.modSpecialEffects && (primary || party)) item.hurtEnemy(target, this);
            if (proc && settings.equipmentEnchantments) {
                float force = EnchantmentHelper.modifyKnockback(world, item, target, source, 0);
                if (force > 0) target.knockback(force * 0.5, getX() - target.getX(), getZ() - target.getZ(), source, amount, true);
                EnchantmentHelper.doPostAttackEffectsWithItemSource(world, target, source, item);
            }
            if (primary && !item.isEmpty()) {
                if (settings.modSpecialEffects) item.postHurtEnemy(target, this);
                else {
                    var weapon = item.get(DataComponents.WEAPON);
                    if (weapon != null) item.hurtAndBreak(weapon.itemDamagePerAttack(), this, EquipmentSlot.MAINHAND);
                }
            }
        } finally {
            inWeaponHook = false;
            flushGear();
            if (target instanceof EquippedEchoMob other) other.flushGear();
        }
        return true;
    }
}
