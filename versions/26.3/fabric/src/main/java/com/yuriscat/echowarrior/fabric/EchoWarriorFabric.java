package com.yuriscat.echowarrior.fabric;

import com.yuriscat.echowarrior.network.RenameEchoPayload;
import com.yuriscat.echowarrior.config.TunerServer;
import com.yuriscat.echowarrior.network.TunerPackets;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModBlockEntities;
import com.yuriscat.echowarrior.ModBlocks;
import com.yuriscat.echowarrior.ModCreativeTabs;
import com.yuriscat.echowarrior.ModEffects;
import com.yuriscat.echowarrior.ModEntities;
import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.ModMenus;
import com.yuriscat.echowarrior.ModRecipes;
import com.yuriscat.echowarrior.ModSounds;
import com.yuriscat.echowarrior.binding.CreativeSummonerDestroyTracker;
import com.yuriscat.echowarrior.block.entity.RecyclerChestBlockEntity;
import com.yuriscat.echowarrior.menu.KnowledgeReaderMenu;
import com.yuriscat.echowarrior.menu.RecyclerMenu;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import com.yuriscat.echowarrior.menu.TutorialManualMenu;
import com.yuriscat.echowarrior.network.CreativeSummonerDestroyPayload;
import com.yuriscat.echowarrior.network.EchoCompassMessagePayload;
import com.yuriscat.echowarrior.network.EchoCompassPulsePayload;
import com.yuriscat.echowarrior.network.EchoCompassStatePayload;
import com.yuriscat.echowarrior.platform.PlatformServices;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class EchoWarriorFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		PlatformServices.install(new FabricPlatformServices());
		registerContent();
		registerNetworking();
		FabricEventRegistrar.register();
		EchoWarrior.initialize();
	}

	private static void registerContent() {
		com.yuriscat.echowarrior.ModParticles.register((id, value) -> Registry.register(BuiltInRegistries.PARTICLE_TYPE, id, value));
		ModEffects.register((id, value) -> Registry.register(BuiltInRegistries.MOB_EFFECT, id, value));
		ModEntities.register((id, value) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, value));
		ModBlocks.registerBlocks((id, value) -> Registry.register(BuiltInRegistries.BLOCK, id, value));
		ModBlockEntities.register(
				(id, value) -> Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, value),
				FabricBlockEntityTypeBuilder.create(RecyclerChestBlockEntity::new, ModBlocks.ECHO_RECYCLER).build()
		);
		ModBlocks.registerItems((id, value) -> Registry.register(BuiltInRegistries.ITEM, id, value));
		ModItems.register((id, value) -> Registry.register(BuiltInRegistries.ITEM, id, value));
		ModSounds.register((id, value) -> Registry.register(BuiltInRegistries.SOUND_EVENT, id, value));
		ModRecipes.register((id, value) -> Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, value));
		ModMenus.register(
				(id, value) -> Registry.register(BuiltInRegistries.MENU, id, value),
				new ExtendedMenuType<SummonerMenu, Integer>(SummonerMenu::new, ByteBufCodecs.VAR_INT),
				new ExtendedMenuType<KnowledgeReaderMenu, Integer>(KnowledgeReaderMenu::new, ByteBufCodecs.VAR_INT),
				new ExtendedMenuType<TutorialManualMenu, Integer>(TutorialManualMenu::new, ByteBufCodecs.VAR_INT),
				new MenuType<RecyclerMenu>(RecyclerMenu::new, FeatureFlags.VANILLA_SET)
		);
		ModCreativeTabs.register(
				(id, value) -> Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, value),
				ignored -> FabricCreativeModeTab.builder()
		);
		ModEntities.registerAttributes(FabricDefaultAttributeRegistry::register);
		net.minecraft.world.level.block.entity.BlockEntityTypes.BRUSHABLE_BLOCK.addValidBlock(ModBlocks.SUSPICIOUS_GRASS_BLOCK);
		net.minecraft.world.level.block.entity.BlockEntityTypes.BRUSHABLE_BLOCK.addValidBlock(ModBlocks.SUSPICIOUS_DIRT);
		net.minecraft.world.level.block.entity.BlockEntityTypes.BRUSHABLE_BLOCK.addValidBlock(ModBlocks.SUSPICIOUS_RED_SAND);
	}

	private static void registerNetworking() {
		PayloadTypeRegistry.clientboundPlay().register(TunerPackets.Reply.TYPE, TunerPackets.Reply.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TunerPackets.Request.TYPE, TunerPackets.Request.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TunerPackets.Request.TYPE, (packet, context) ->
				context.server().execute(() -> TunerServer.handle(context.player(), packet)));
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				TunerServer.sync(handler.getPlayer()));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(handler.getPlayer(), new com.yuriscat.echowarrior.network.EchoProgressionPayload(com.yuriscat.echowarrior.item.EchoProgressionConfig.serverMaxLevel())));
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(com.yuriscat.echowarrior.network.EchoProgressionPayload.TYPE, com.yuriscat.echowarrior.network.EchoProgressionPayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EchoCompassStatePayload.TYPE, EchoCompassStatePayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EchoCompassPulsePayload.TYPE, EchoCompassPulsePayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EchoCompassMessagePayload.TYPE, EchoCompassMessagePayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RenameEchoPayload.TYPE, RenameEchoPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RenameEchoPayload.TYPE, (payload, context) ->
				context.server().execute(() -> payload.handle(context.player())));
		PayloadTypeRegistry.serverboundPlay().register(
				CreativeSummonerDestroyPayload.TYPE, CreativeSummonerDestroyPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CreativeSummonerDestroyPayload.TYPE, (payload, context) ->
				context.server().execute(() -> CreativeSummonerDestroyTracker.requestCreativeTrash(
						context.player(), payload.summonerIds())));
	}
}
