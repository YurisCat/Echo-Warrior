package com.yuriscat.echowarrior.fabric.client;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModBlockEntities;
import com.yuriscat.echowarrior.ModBlocks;
import com.yuriscat.echowarrior.ModEntities;
import com.yuriscat.echowarrior.ModMenus;
import com.yuriscat.echowarrior.client.AztecWarriorEchoRenderer;
import com.yuriscat.echowarrior.client.AutomatedTestPauseController;
import com.yuriscat.echowarrior.client.EchoCompassClientState;
import com.yuriscat.echowarrior.client.EchoCompassAngleProperty;
import com.yuriscat.echowarrior.client.EchoCompassGoldFrameProperty;
import com.yuriscat.echowarrior.client.EchoCompassIronFrameProperty;
import com.yuriscat.echowarrior.client.EchoCompassPointerTintSource;
import com.yuriscat.echowarrior.client.EchoCompassPulseHud;
import com.yuriscat.echowarrior.client.EchoWarriorClient;
import com.yuriscat.echowarrior.client.EgyptianArcherArrowRenderer;
import com.yuriscat.echowarrior.client.EgyptianArcherEchoRenderer;
import com.yuriscat.echowarrior.client.GuandaoWarriorEchoRenderer;
import com.yuriscat.echowarrior.client.JapaneseSamuraiEchoRenderer;
import com.yuriscat.echowarrior.client.VikingBerserkerEchoRenderer;
import com.yuriscat.echowarrior.client.KnowledgeReaderScreen;
import com.yuriscat.echowarrior.client.RecyclerChestRenderer;
import com.yuriscat.echowarrior.client.RecyclerScreen;
import com.yuriscat.echowarrior.client.RomanLegionaryEchoRenderer;
import com.yuriscat.echowarrior.client.SummonerPreviewScreen;
import com.yuriscat.echowarrior.client.SummonerRelicIconProperty;
import com.yuriscat.echowarrior.client.tuner.TunerEffects;
import com.yuriscat.echowarrior.client.tuner.EchoTunerScreen;
import com.yuriscat.echowarrior.client.tuner.TunerSession;
import net.minecraft.client.multiplayer.ClientPacketListener;
import com.yuriscat.echowarrior.network.TunerPackets;
import com.yuriscat.echowarrior.client.tuner.TunerTiltProperty;
import com.yuriscat.echowarrior.client.TutorialManualScreen;
import com.yuriscat.echowarrior.network.CreativeSummonerDestroyPayload;
import com.yuriscat.echowarrior.network.EchoCompassMessagePayload;
import com.yuriscat.echowarrior.network.EchoCompassPulsePayload;
import com.yuriscat.echowarrior.network.EchoCompassStatePayload;
import com.yuriscat.echowarrior.platform.ClientPlatformServices;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperties;

import java.util.List;

public final class EchoWarriorFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		var particles = net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance();
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_RAGE_WAVE, com.yuriscat.echowarrior.client.VikingFxParticle::provider);
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_HOOK_BITE, com.yuriscat.echowarrior.client.VikingFxParticle::provider);
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_HAMMER_ARC, com.yuriscat.echowarrior.client.VikingHammerArcParticle::provider);
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_ANGER, com.yuriscat.echowarrior.client.VikingAngerParticle::provider);
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_HURT_ANGER, com.yuriscat.echowarrior.client.VikingAngerParticle::provider);
		particles.register(com.yuriscat.echowarrior.ModParticles.VIKING_RAGE_MOTE, com.yuriscat.echowarrior.client.VikingRageMoteParticle::provider);
		var session = new TunerSession<ClientPacketListener>(EchoWarriorClient::clearConnectionState);
		ClientPlayConnectionEvents.INIT.register((handler, client) -> session.begin(handler));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> session.end(handler));
		ClientPlayNetworking.registerGlobalReceiver(com.yuriscat.echowarrior.network.EchoProgressionPayload.TYPE,
				(packet, context) -> receive(session, context, packet::apply));
		ClientPlatformServices.install(payload -> {
			if (!ClientPlayNetworking.canSend(payload.type())) return false;
			ClientPlayNetworking.send(payload);
			return true;
		});
		EchoWarriorClient.initialize();
		ClientPlayNetworking.registerGlobalReceiver(TunerPackets.Reply.TYPE,
				(reply, context) -> receive(session, context, () -> EchoTunerScreen.receive(reply)));
		ClientTickEvents.END_CLIENT_TICK.register(AutomatedTestPauseController::tick);
		RangeSelectItemModelProperties.ID_MAPPER.put(
				EchoWarrior.id("echo_compass_angle"), EchoCompassAngleProperty.MAP_CODEC);
		ConditionalItemModelProperties.ID_MAPPER.put(
				EchoWarrior.id("echo_compass_gold_frame"), EchoCompassGoldFrameProperty.MAP_CODEC);
		ConditionalItemModelProperties.ID_MAPPER.put(
				EchoWarrior.id("echo_compass_iron_frame"), EchoCompassIronFrameProperty.MAP_CODEC);
		SelectItemModelProperties.ID_MAPPER.put(
				EchoWarrior.id("summoner_relic_icon"), SummonerRelicIconProperty.TYPE);
		SelectItemModelProperties.ID_MAPPER.put(
				EchoWarrior.id("tuner_tilt"), TunerTiltProperty.TYPE);
		ItemTintSources.ID_MAPPER.put(
				EchoWarrior.id("echo_compass_pointer"), EchoCompassPointerTintSource.MAP_CODEC);
		JapaneseSamuraiEchoRenderer.registerPipelines(RenderPipelines::register);
		RenderPipelines.register(TunerEffects.GLASS);
		ClientPlayNetworking.registerGlobalReceiver(EchoCompassStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> EchoCompassClientState.accept(payload)));
		ClientPlayNetworking.registerGlobalReceiver(EchoCompassPulsePayload.TYPE, (payload, context) ->
				context.client().execute(() -> EchoCompassPulseHud.pulse(
						payload.closeness(), payload.directional())));
		ClientPlayNetworking.registerGlobalReceiver(EchoCompassMessagePayload.TYPE, (payload, context) ->
				context.client().execute(() -> EchoCompassPulseHud.showMessage(payload)));
		HudElementRegistry.attachElementAfter(
				VanillaHudElements.OVERLAY_MESSAGE,
				EchoWarrior.id("echo_compass_message"),
				(graphics, deltaTracker) -> {
					EchoCompassPulseHud.renderMessage(graphics);
					EchoCompassPulseHud.renderDirectionalPulse(graphics);
				});
		BlockColorRegistry.register(List.of(BlockTintSources.grassBlock()), ModBlocks.SUSPICIOUS_GRASS_BLOCK);
		EntityRendererRegistry.register(ModEntities.ROMAN_LEGIONARY_ECHO, RomanLegionaryEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.AZTEC_WARRIOR_ECHO, AztecWarriorEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.EGYPTIAN_ARCHER_ECHO, EgyptianArcherEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.GUANDAO_WARRIOR_ECHO, GuandaoWarriorEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.JAPANESE_SAMURAI_ECHO, JapaneseSamuraiEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.VIKING_BERSERKER_ECHO, VikingBerserkerEchoRenderer::new);
		EntityRendererRegistry.register(ModEntities.EGYPTIAN_ARCHER_ARROW, EgyptianArcherArrowRenderer::new);
		BlockEntityRenderers.register(ModBlockEntities.RECYCLER_CHEST, RecyclerChestRenderer::new);
		MenuScreens.register(ModMenus.SUMMONER, SummonerPreviewScreen::new);
		MenuScreens.register(ModMenus.KNOWLEDGE_READER, KnowledgeReaderScreen::new);
		MenuScreens.register(ModMenus.TUTORIAL_MANUAL, TutorialManualScreen::new);
		MenuScreens.register(ModMenus.RECYCLER, RecyclerScreen::new);
	}

	private static void receive(TunerSession<ClientPacketListener> session, ClientPlayNetworking.Context context, Runnable apply) {
		// Context.player() reads the current player, even for a callback queued by a previous connection.
		context.client().execute(() -> {
			var handler = context.client().getConnection();
			if (handler != null && handler.getConnection().isConnected() && ClientPlayNetworking.getSender() == context.responseSender())
				session.receive(handler, apply);
		});
	}

}
