package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.compat.world.BattlefieldCulture1201;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla consumes the table on the first stroke. Roll additional rewards only on completion. */
@Mixin(BrushableBlockEntity.class)
abstract class BrushableLootMixin1201 {
    @Shadow private ResourceLocation lootTable;
    @Unique private ResourceLocation echoWarrior$source;
    @Unique private static final String ECHO_WARRIOR_SOURCE = "echo_warrior:brush_source";

    @Unique private static ResourceLocation echoWarrior$battlefield(ResourceLocation key) {
        if (key != null) for (var culture : BattlefieldCulture1201.values()) {
            if (key.equals(culture.commonLoot()) || key.equals(culture.guaranteedLoot())) return key;
        }
        return null;
    }

    @Inject(method = "unpackLootTable", at = @At("HEAD"))
    private void echoWarrior$remember(Player user, CallbackInfo ci) {
        if (lootTable != null) echoWarrior$source = echoWarrior$battlefield(lootTable);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void echoWarrior$saveSource(CompoundTag output, CallbackInfo ci) {
        if (echoWarrior$source != null && lootTable == null)
            output.putString(ECHO_WARRIOR_SOURCE, echoWarrior$source.toString());
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void echoWarrior$loadSource(CompoundTag input, CallbackInfo ci) {
        ResourceLocation id = input.contains(ECHO_WARRIOR_SOURCE) ? ResourceLocation.tryParse(input.getString(ECHO_WARRIOR_SOURCE)) : null;
        echoWarrior$source = id == null ? null : echoWarrior$battlefield(id);
    }

    @Inject(method = "dropContent", at = @At("TAIL"))
    private void echoWarrior$share(Player user, CallbackInfo ci) {
        var key = echoWarrior$source;
        echoWarrior$source = null;
        if (key == null || !(user instanceof ServerPlayer) || !TunerConfig.enabled("nearbyLoot")) return;
        ServerLevel level = ((ServerPlayer)user).serverLevel();
        var pos = Vec3.atCenterOf(((BrushableBlockEntity)(Object)this).getBlockPos());
        var table = level.getServer().getLootData().getLootTable(key);
        for (var player : level.players()) {
            if (player == user || !player.isAlive() || player.isSpectator() || player.distanceToSqr(pos) > 16 * 16) continue;
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, pos)
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .withLuck(player.getLuck()).create(LootContextParamSets.CHEST);
            for (ItemStack stack : table.getRandomItems(params, level.getRandom().nextLong())) {
                player.addItem(stack);
                if (stack.isEmpty()) continue;
                var drop = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), stack);
                drop.setTarget(player.getUUID());
                level.addFreshEntity(drop);
            }
        }
    }
}
