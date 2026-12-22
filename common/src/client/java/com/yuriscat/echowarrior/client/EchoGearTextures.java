package com.yuriscat.echowarrior.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.mojang.blaze3d.platform.NativeImage;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.entity.EquippedEchoMob;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import com.yuriscat.echowarrior.item.EchoGear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.util.*;

/** Per-renderer caches are rebuilt by the model reload. Reuse a bounded set of texture IDs per hero. */
final class EchoGearTextures {
    private static final DataTicket<Identifier> SKIN = DataTickets.create("echo_warrior_gear_skin", Identifier.class);
    private record Skin(Identifier base, int look, List<EchoDye.Palette> colors) {}
    private record Icon(Identifier sprite, int tint) {}
    private final Map<Icon, Optional<EchoDye.Palette>> colors = new LinkedHashMap<>(128, .75F, true);
    private final Map<Skin, Identifier> textures = new LinkedHashMap<>(32, .75F, true);
    private final Map<Identifier, int[]> images = new HashMap<>();
    private final Set<Identifier> missing = new HashSet<>();
    private final RandomSource random = RandomSource.create(1);
    private final ItemStackRenderState model = new ItemStackRenderState();
    private final Map<EquippedEchoMob, Snapshot> last = new WeakHashMap<>();
    private int sequence;

    private static final class Snapshot {
        final ItemStack[] gear = new ItemStack[5];
        final EchoDye.Palette[] palette = new EchoDye.Palette[5];
        Skin key;
    }

    static Identifier texture(GeoRenderState state, Identifier base) {
        return state.getOrDefaultGeckolibData(SKIN, base);
    }

    void capture(EquippedEchoMob entity, EntityRenderState state, boolean rage) {
        int look = entity.gearLook();
        String hero = ((EchoWarriorEntity)entity).heroType().id() + "_echo";
        Identifier base = EchoWarrior.id("textures/entity/" + hero + (rage ? "_enraged" : "") + ".png");
        state.addGeckolibData(SKIN, base);
        if (look == 2) return;
        Snapshot prior = last.computeIfAbsent(entity, k -> new Snapshot());
        boolean changed = prior.key == null || prior.key.look != look || !prior.key.base.equals(base);
        boolean any = false;
        for (int i = 0; i < 5; i++) {
            var item = entity.getItemBySlot(EchoGear.SLOTS[i]);
            if (prior.gear[i] == null || !ItemStack.matches(prior.gear[i], item)) {
                prior.gear[i] = item.copy();
                prior.palette[i] = item.isEmpty() ? null : palette(item, entity);
                changed = true;
            }
            any |= prior.palette[i] != null;
        }
        if (!any) {
            prior.key = null;
            return;
        }
        if (changed) prior.key = new Skin(base, look, Arrays.asList(prior.palette.clone()));
        Identifier id = textures.get(prior.key);
        if (id == null) {
            int[] pixels = resource(base);
            int[] mask = resource(EchoWarrior.id("textures/entity/gear/" + hero + (look == 0 ? "_a" : "_b") + ".png"));
            if (pixels == null || mask == null) return;
            int[] mapped = EchoDye.map(pixels, mask, prior.key.colors);
            var image = new NativeImage(128, 128, false);
            for (int i = 0; i < mapped.length; i++) image.setPixel(i % 128, i / 128, mapped[i]);
            // Reusing an ID replaces and closes its old DynamicTexture. No per-frame texture uploads.
            if (textures.size() >= 32) id = textures.remove(textures.keySet().iterator().next());
            else id = EchoWarrior.id("dynamic/gear/" + hero + "/" + sequence++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Echo gear " + hero, image));
            textures.put(prior.key, id);
        }
        state.addGeckolibData(SKIN, id);
    }

    private int[] resource(Identifier id) {
        if (missing.contains(id)) return null;
        if (images.containsKey(id)) return images.get(id);
        try (var stream = Minecraft.getInstance().getResourceManager().open(id); var image = NativeImage.read(stream)) {
            if (image.getWidth() != 128 || image.getHeight() != 128) throw new IOException("Expected 128x128");
            int[] data = pixels(image, 128, 128);
            images.put(id, data);
            return data;
        } catch (IOException ex) {
            if (missing.add(id)) EchoWarrior.LOGGER.warn("Using original Echo skin, could not read {}: {}", id, ex.getMessage());
            return null;
        }
    }

    private EchoDye.Palette palette(ItemStack item, EquippedEchoMob owner) {
        var mc = Minecraft.getInstance();
        Identifier sprite = BuiltInRegistries.ITEM.getKey(item.getItem()).withPrefix("item/");
        var dye = item.get(DataComponents.DYED_COLOR);
        int tint = dye == null ? -1 : dye.rgb() & 0xffffff;
        try {
            mc.getItemModelResolver().updateForLiving(model, item, ItemDisplayContext.GUI, owner);
            random.setSeed(1);
            var material = model.pickParticleMaterial(random);
            if (material != null && !material.sprite().contents().name().getPath().equals("missingno"))
                sprite = material.sprite().contents().name();
        } catch (RuntimeException ignored) {
            // Some custom renderers have no usable GUI sprite. Try the conventional item path below.
        } finally {
            model.clear();
        }
        Icon key = new Icon(sprite, tint);
        if (colors.containsKey(key)) return colors.get(key).orElse(null);
        EchoDye.Palette result = null;
        var texture = sprite.withPrefix("textures/").withSuffix(".png");
        try (var input = mc.getResourceManager().open(texture); var icon = NativeImage.read(input)) {
            int width = icon.getWidth(), height = Math.min(width, icon.getHeight());
            int[] data = pixels(icon, width, height);
            if (tint >= 0) {
                for (int i = 0; i < data.length; i++) data[i] = (data[i] & 0xff000000) | tint;
            }
            result = EchoDye.extract(data, width, height);
        } catch (IOException ignored) {
            // Preserve the original pixels for a missing sprite instead of dyeing them magenta.
        }
        if (colors.size() >= 512) colors.remove(colors.keySet().iterator().next());
        colors.put(key, Optional.ofNullable(result));
        return result;
    }

    private static int[] pixels(NativeImage image, int width, int height) {
        int[] result = new int[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) result[y * width + x] = image.getPixel(x, y);
        return result;
    }
}
