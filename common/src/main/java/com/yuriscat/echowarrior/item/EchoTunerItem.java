package com.yuriscat.echowarrior.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Item use opens the local screen. The server checks permission on every configuration request. */
public final class EchoTunerItem extends Item {
	private static final int CONTROL_HINT_COLOR = 0x82999B;
	private static Runnable openPreview = () -> {};

	public EchoTunerItem(Properties properties) {
		super(properties);
	}

	public static void setClientOpener(Runnable opener) {
		openPreview = opener;
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable(getDescriptionId()).withStyle(ChatFormatting.GOLD);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) openPreview.run();
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag) {
		// The copy editor keeps one multiline translation. Vanilla needs one component per row.
		Component.translatable("item.echo_warrior.echo_tuner.hint").getString().lines().forEach(line -> {
			if (!line.startsWith("+")) {
				builder.accept(Component.literal(line).withStyle(style -> style.withColor(KnowledgeTooltip.KNOWLEDGE_COLOR)));
				return;
			}
			int open = line.indexOf('[');
			int end = line.indexOf(']', open + 1);
			if (open < 0 || end <= open + 1) {
				builder.accept(Component.literal(line).withStyle(ChatFormatting.GRAY));
				return;
			}
			builder.accept(Component.literal(line.substring(0, open)).withStyle(ChatFormatting.GRAY)
					.append(Component.literal(line.substring(open, end + 1)).withStyle(style -> style.withColor(CONTROL_HINT_COLOR)))
					.append(line.substring(end + 1)));
		});
	}
}
