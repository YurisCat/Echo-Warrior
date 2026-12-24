package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.item.EchoRelicState1201;
import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import com.yuriscat.echowarrior.compat.item.EchoGear1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.menu.SummonerMenu1201;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Small bridge between the shared legacy renderer and the version-specific item/entity APIs. */
final class LegacyGearPlatform {
    private LegacyGearPlatform() {}

    static final EquipmentSlot[] SLOTS = EchoGear1201.SLOTS;
    static final int START = EchoGear1201.START;
    static final int WEAPON = EchoGear1201.WEAPON;

    static ResourceLocation id(String path) { return ModContent1201.id(path); }
    static boolean ranged(ItemStack stack) { return EchoGear1201.ranged(stack); }
    static void previewLook(LivingEntity entity, int look) { ((EchoWarriorEntity1201) entity).previewLook(look); }

    static int tint(ItemStack item) {
        var display = item.getTagElement("display");
        return display != null && display.contains("color", 99) ? display.getInt("color") & 0xffffff : -1;
    }

    static LivingEntity preview(EchoHeroType1201 hero, ClientLevel level) {
        return switch (hero) {
            case ROMAN_LEGIONARY -> ModContent1201.ROMAN_LEGIONARY_ECHO.create(level);
            case AZTEC_WARRIOR -> ModContent1201.AZTEC_WARRIOR_ECHO.create(level);
            case EGYPTIAN_ARCHER -> ModContent1201.EGYPTIAN_ARCHER_ECHO.create(level);
            case GUANDAO_WARRIOR -> ModContent1201.GUANDAO_WARRIOR_ECHO.create(level);
            case JAPANESE_SAMURAI -> ModContent1201.JAPANESE_SAMURAI_ECHO.create(level);
            case VIKING_BERSERKER -> ModContent1201.VIKING_BERSERKER_ECHO.create(level);
        };
    }

    static void checkRendering(Minecraft client) {
        LegacyGearClientSelfTest.run(client, new SummonerMenu1201(-1, client.player.getInventory()),
                java.util.Arrays.stream(EchoHeroType1201.values()).map(hero -> LegacyGearPlatform.preview(hero, client.level)).toList(), rgb -> {
                    ItemStack boots = new ItemStack(net.minecraft.world.item.Items.LEATHER_BOOTS);
                    boots.getOrCreateTagElement("display").putInt("color", rgb);
                    return boots;
                });
    }

    static UUID installFixture(ServerPlayer player) {
        ItemStack summoner = new ItemStack(ModContent1201.ECHO_SUMMONER);
        player.getInventory().setItem(0, summoner);
        player.getInventory().setItem(9, new ItemStack(ModContent1201.relic(EchoHeroType1201.ROMAN_LEGIONARY)));
        var binding = EchoBindingSystem1201.synchronize(player.serverLevel(), summoner);
        binding.setFuel(1000);
        binding.mirrorTo(summoner);
        return binding.summonerId();
    }

    static boolean holdsFixture(Minecraft client) {
        return client.player.getInventory().getItem(0).is(ModContent1201.ECHO_SUMMONER)
                && client.player.getInventory().getItem(9).is(ModContent1201.relic(EchoHeroType1201.ROMAN_LEGIONARY));
    }

    static UUID activeFixture(MinecraftServer server, UUID id) {
        return EchoBindingSavedData1201.get(server).get(id).spiritId();
    }

    static void removeFixture(MinecraftServer server, UUID id) {
        EchoBindingSystem1201.dismiss(server, id);
        EchoBindingSavedData1201.get(server).remove(id);
    }

    static int nameEditorX(AbstractContainerMenu menu) {
        return LegacyGearPanel.WIDTH + 144 - 11 * Integer.bitCount(((SummonerMenu1201)menu).traitMask()) + 15;
    }

    static String menuName(AbstractContainerMenu menu) {
        return EchoRelicState1201.customName(((SummonerMenu1201)menu).relicStackForProgress());
    }

    static int menuLook(AbstractContainerMenu menu) {
        return menu instanceof SummonerMenu1201 m && m.relicLevel() > 0 ? m.gearLook() : -1;
    }

    static int entityLook(LivingEntity entity) { return ((EchoWarriorEntity1201)entity).gearLook(); }
    static boolean summoned(AbstractContainerMenu menu) { return ((SummonerMenu1201)menu).spiritPresent(); }
    static boolean menuOpen(Minecraft client) { return client.screen instanceof SummonerScreen1201; }
}
