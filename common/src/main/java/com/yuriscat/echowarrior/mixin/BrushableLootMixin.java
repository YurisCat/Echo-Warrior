package com.yuriscat.echowarrior.mixin;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.world.BattlefieldCulture;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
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
abstract class BrushableLootMixin {
	@Shadow private ResourceKey<LootTable> lootTable;
	@Unique private ResourceKey<LootTable> echoWarrior$source;
	@Unique private static final String ECHO_WARRIOR_SOURCE = "echo_warrior:brush_source";

	@Unique private static ResourceKey<LootTable> echoWarrior$battlefield(ResourceKey<LootTable> key) {
		if (key != null) for (var culture : BattlefieldCulture.values()) {
			if (key.equals(culture.commonLoot()) || key.equals(culture.guaranteedLoot())) return key;
		}
		return null;
	}

	@Inject(method = "unpackLootTable", at = @At("HEAD"))
	private void echoWarrior$remember(ServerLevel level, LivingEntity user, ItemInstance tool, CallbackInfo ci) {
		if (lootTable != null) echoWarrior$source = echoWarrior$battlefield(lootTable);
	}

	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void echoWarrior$saveSource(ValueOutput output, CallbackInfo ci) {
		if (echoWarrior$source != null && lootTable == null)
			output.store(ECHO_WARRIOR_SOURCE, LootTable.KEY_CODEC, echoWarrior$source);
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void echoWarrior$loadSource(ValueInput input, CallbackInfo ci) {
		echoWarrior$source = echoWarrior$battlefield(input.read(ECHO_WARRIOR_SOURCE, LootTable.KEY_CODEC).orElse(null));
	}

	@Inject(method = "dropContent", at = @At("TAIL"))
	private void echoWarrior$share(ServerLevel level, LivingEntity user, ItemStack tool, CallbackInfo ci) {
		var key = echoWarrior$source;
		echoWarrior$source = null;
		if (key == null || !(user instanceof ServerPlayer) || !TunerConfig.enabled("nearbyLoot")) return;
		var pos = Vec3.atCenterOf(((BrushableBlockEntity)(Object)this).getBlockPos());
		var table = level.getServer().reloadableRegistries().getLootTable(key);
		for (var player : level.players()) {
			if (player == user || !player.isAlive() || player.isSpectator() || player.distanceToSqr(pos) > 16 * 16) continue;
			var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, pos)
					.withParameter(LootContextParams.THIS_ENTITY, player).withParameter(LootContextParams.TOOL, tool)
					.withLuck(player.getLuck()).create(LootContextParamSets.ARCHAEOLOGY);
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
