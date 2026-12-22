package com.yuriscat.echowarrior.compat.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.*;

/** Gecko recreates the model with its renderer on each reload. IDs are bounded and reused per hero. */
final class EchoGearTextures {
    private final String hero;

    EchoGearTextures(ResourceLocation normal) {
        String path = normal.getPath();
        hero = path.substring("textures/entity/".length(), path.length() - ".png".length());
    }

    private record Skin(ResourceLocation base, int look, List<EchoDye.Palette> colors) {}
    private record Icon(ResourceLocation sprite, int tint) {}
    private final Map<Icon, Optional<EchoDye.Palette>> colors = new LinkedHashMap<>(128, .75F, true);
    private final Map<Skin, ResourceLocation> textures = new LinkedHashMap<>(32, .75F, true);
    private final Map<ResourceLocation, int[]> images = new HashMap<>();
    private final Set<ResourceLocation> missing = new HashSet<>();
    private final Map<LivingEntity, Snapshot> last = new WeakHashMap<>();
    private int sequence;

    private static final class Snapshot {
        final ItemStack[] gear = new ItemStack[5];
        final EchoDye.Palette[] palette = new EchoDye.Palette[5];
        Skin key;
    }

    ResourceLocation texture(LivingEntity entity, int look, ResourceLocation base) {
        if (look == 2) return base;
        Snapshot prior = last.computeIfAbsent(entity, k -> new Snapshot());
        boolean changed = prior.key == null || prior.key.look != look || !prior.key.base.equals(base);
        boolean any = false;
        for (int i = 0; i < 5; i++) {
            var item = entity.getItemBySlot(LegacyGearPlatform.SLOTS[i]);
            if (prior.gear[i] == null || !ItemStack.matches(prior.gear[i], item)) {
                prior.gear[i] = item.copy();
                prior.palette[i] = item.isEmpty() ? null : palette(item, entity);
                changed = true;
            }
            any |= prior.palette[i] != null;
        }
        if (!any) {
            prior.key = null;
            return base;
        }
        if (changed) prior.key = new Skin(base, look, Arrays.asList(prior.palette.clone()));
        ResourceLocation id = textures.get(prior.key);
        if (id == null) {
            int[] pixels = resource(base);
            int[] mask = resource(LegacyGearPlatform.id("textures/entity/gear/" + hero + (look == 0 ? "_a" : "_b") + ".png"));
            if (pixels == null || mask == null) return base;
            int[] mapped = EchoDye.map(pixels, mask, prior.key.colors);
            var image = new NativeImage(128, 128, false);
            for (int i = 0; i < mapped.length; i++) image.setPixelRGBA(i % 128, i / 128, swapRedBlue(mapped[i]));
            // Reusing an ID replaces and closes its old DynamicTexture. No per-frame texture uploads.
            if (textures.size() >= 32) id = textures.remove(textures.keySet().iterator().next());
            else id = LegacyGearPlatform.id("dynamic/gear/" + hero + "/" + sequence++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            textures.put(prior.key, id);
        }
        return id;
    }

    private int[] resource(ResourceLocation id) {
        if (missing.contains(id)) return null;
        if (images.containsKey(id)) return images.get(id);
        try (var stream = Minecraft.getInstance().getResourceManager().open(id); var image = NativeImage.read(stream)) {
            if (image.getWidth() != 128 || image.getHeight() != 128) throw new IOException("Expected 128x128");
            int[] data = pixels(image, 128, 128);
            images.put(id, data);
            return data;
        } catch (IOException ex) {
            if (missing.add(id)) LoggerFactory.getLogger("echo_warrior").warn("Using original Echo skin, could not read {}: {}", id, ex.getMessage());
            return null;
        }
    }

    private EchoDye.Palette palette(ItemStack item, LivingEntity owner) {
        var mc = Minecraft.getInstance();
        ResourceLocation sprite = BuiltInRegistries.ITEM.getKey(item.getItem()).withPrefix("item/");
        int tint = LegacyGearPlatform.tint(item);
        try {
            var model = mc.getItemRenderer().getModel(item, owner.level(), owner, 1);
            var actual = model.getParticleIcon().contents().name();
            if (!actual.getPath().equals("missingno")) sprite = actual;
        } catch (RuntimeException ignored) {
            // Some custom renderers have no GUI sprite. Try the conventional item path below.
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

    // NativeImage in 1.20 and 1.21 exposes ABGR while palettes and mask labels are ARGB.
    static int swapRedBlue(int p) {
        return (p & 0xff00ff00) | ((p & 255) << 16) | ((p >>> 16) & 255);
    }

    private static int[] pixels(NativeImage image, int width, int height) {
        int[] result = new int[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) result[y * width + x] = swapRedBlue(image.getPixelRGBA(x, y));
        return result;
    }
}
