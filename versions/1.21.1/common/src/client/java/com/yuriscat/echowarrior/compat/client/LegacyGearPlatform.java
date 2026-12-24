package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.item.EchoGear1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.menu.SummonerMenu1211;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Small bridge between the shared legacy renderer and the version-specific item/entity APIs. */
final class LegacyGearPlatform {
    private LegacyGearPlatform() {}

    static final EquipmentSlot[] SLOTS = EchoGear1211.SLOTS;
    static final int START = EchoGear1211.START;
    static final int WEAPON = EchoGear1211.WEAPON;

    static ResourceLocation id(String path) { return ModContent1211.id(path); }
    static boolean ranged(ItemStack stack) { return EchoGear1211.ranged(stack); }
    static void previewLook(LivingEntity entity, int look) { ((EchoWarriorEntity1211) entity).previewLook(look); }

    static int tint(ItemStack item) {
        var dye = item.get(DataComponents.DYED_COLOR);
        return dye == null ? -1 : dye.rgb() & 0xffffff;
    }

    static LivingEntity preview(EchoHeroType1211 hero, ClientLevel level) {
        return switch (hero) {
            case ROMAN_LEGIONARY -> ModContent1211.ROMAN_LEGIONARY_ECHO.create(level);
            case AZTEC_WARRIOR -> ModContent1211.AZTEC_WARRIOR_ECHO.create(level);
            case EGYPTIAN_ARCHER -> ModContent1211.EGYPTIAN_ARCHER_ECHO.create(level);
            case GUANDAO_WARRIOR -> ModContent1211.GUANDAO_WARRIOR_ECHO.create(level);
            case JAPANESE_SAMURAI -> ModContent1211.JAPANESE_SAMURAI_ECHO.create(level);
            case VIKING_BERSERKER -> ModContent1211.VIKING_BERSERKER_ECHO.create(level);
        };
    }

    static void checkRendering(Minecraft client) {
        LegacyGearClientSelfTest.run(client, new SummonerMenu1211(-1, client.player.getInventory()),
                java.util.Arrays.stream(EchoHeroType1211.values()).map(hero -> LegacyGearPlatform.preview(hero, client.level)).toList(), rgb -> {
                    ItemStack boots = new ItemStack(net.minecraft.world.item.Items.LEATHER_BOOTS);
                    boots.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(rgb, true));
                    return boots;
                });
    }

    static UUID installFixture(ServerPlayer player) {
        ItemStack summoner = new ItemStack(ModContent1211.ECHO_SUMMONER);
        player.getInventory().setItem(0, summoner);
        player.getInventory().setItem(9, new ItemStack(ModContent1211.ROMAN_LEGIONARY_RELIC));
        com.yuriscat.echowarrior.compat.item.SummonerFuel1211.setAmount(summoner, 1000);
        var binding = EchoBindingSystem1211.synchronize(player.serverLevel(), summoner);
        return binding.summonerId();
    }

    static boolean holdsFixture(Minecraft client) {
        return client.player.getInventory().getItem(0).is(ModContent1211.ECHO_SUMMONER)
                && client.player.getInventory().getItem(9).is(ModContent1211.ROMAN_LEGIONARY_RELIC);
    }

    static UUID activeFixture(MinecraftServer server, UUID id) {
        return EchoBindingSavedData1211.get(server).get(id).spiritId();
    }

    static void removeFixture(MinecraftServer server, UUID id) {
        EchoBindingSystem1211.dismiss(server, id);
        EchoBindingSavedData1211.get(server).remove(id);
    }

    static int nameEditorX(AbstractContainerMenu menu) {
        return LegacyGearPanel.WIDTH + 144 - 11 * Integer.bitCount(((SummonerMenu1211)menu).traitMask()) + 15;
    }

    static String menuName(AbstractContainerMenu menu) {
        return EchoRelicState1211.customName(((SummonerMenu1211)menu).relicStackForProgress());
    }

    static int menuLook(AbstractContainerMenu menu) {
        return menu instanceof SummonerMenu1211 m && m.relicLevel() > 0 ? m.gearLook() : -1;
    }

    static int entityLook(LivingEntity entity) { return ((EchoWarriorEntity1211)entity).gearLook(); }
    static boolean summoned(AbstractContainerMenu menu) { return ((SummonerMenu1211)menu).spiritPresent(); }
    static boolean menuOpen(Minecraft client) { return client.screen instanceof SummonerScreen1211; }
}
