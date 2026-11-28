package com.yuriscat.echowarrior.client;

import com.yuriscat.echowarrior.EchoWarrior;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

public final class SkillTooltipClientSelfTest {
    private SkillTooltipClientSelfTest() { }
    public static void run() {
        String base = "gui.echo_warrior.summoner.skill.";
        List<Component> shortEndures = EchoSkillTooltips.descriptions(base + "roman.endures", 100, 26.48, false);
        List<Component> fullEndures = EchoSkillTooltips.descriptions(base + "roman.endures", 100, 26.48, true);
        check(shortEndures.size() == 1 && fullEndures.size() == 2, "held Alt expands; released uses short copy");
        check(text(shortEndures).contains("22*") && text(shortEndures).contains("200%*"), "current level-100 values");
        check(!text(EchoSkillTooltips.descriptions(base + "roman.formation", 100, 26.48, false)).contains("*"), "fixed aura has no star");
        var colors = new HashSet<Integer>();
        for (Component line : fullEndures) line.visit((style, part) -> {
            if (style.getColor() != null) colors.add(style.getColor().getValue());
            return Optional.empty();
        }, Style.EMPTY);
        check(colors.contains(0xAAAAAA) && colors.contains(0x55FF55), "gray formula and green level");
        var wound = EchoSkillTooltips.descriptions(base + "aztec.obsidian_wound", 100, 35.3103448276, true);
        check(text(wound).matches("(?s).*[)）]\\s*[=＝]\\s*4\\.53.*") && !text(wound).contains("*"),
                "full formula immediately precedes rounded current value without a star");
        colors.clear();
        for (Component line : wound) line.visit((style, part) -> {
            if (style.getColor() != null) colors.add(style.getColor().getValue());
            return Optional.empty();
        }, Style.EMPTY);
        check(colors.contains(0xFF5555), "attack term red");
        for (String skill : List.of("roman.formation", "roman.endures", "aztec.quetzalcoatls_curse",
                "aztec.obsidian_wound", "aztec.macuahuitl", "egyptian.cat_god",
                "egyptian.leaf_arrow", "egyptian.cone_arrow", "guandao.combo")) {
            for (boolean full : new boolean[]{false, true}) {
                var lines = EchoSkillTooltips.descriptions(base + skill, 100, 35.3103448276, full);
                String text = text(lines);
                check(!full || !text.contains("*"), "expanded copy never retains stars: " + skill);
                for (int width : new int[]{160, 240, 320, 480}) {
                    var font = net.minecraft.client.Minecraft.getInstance().font;
                    var wrapped = EchoSkillTooltips.wrap(font, lines, width);
                    check(!wrapped.isEmpty() && wrapped.stream().allMatch(line -> font.width(line) <= Math.min(320, width - 16)),
                            "real-font wrapping stays on screen: " + skill + " width=" + width);
                }
                check(!lines.isEmpty() && !text.contains("{") && !text.contains("<") && !text.contains("gui.echo_warrior"),
                        "all copy resolves without placeholders: " + skill);
            }
        }
        check(EchoSkillTooltips.descriptions(base + "guandao.combo", 100, 30.9, false).size() == 1,
                "combo simple copy stays short");
        check(EchoSkillTooltips.descriptions(base + "guandao.combo", 100, 30.9, true).size() == 6,
                "combo has three damage lines plus two notes");
        checkTranslations(base);
        checkVikingPresentation();
        check(text(EchoSkillTooltips.descriptions(base + "egyptian.cone_arrow", 200, 1, false)).contains("135%*"),
                "tooltip preserves penetration above 100%");
        EchoWarrior.LOGGER.info("SKILL TOOLTIP CLIENT SELFTEST PASSED current-values=true styles=gray-red-green short-full=9 inline-formulas=true resource-locales=8 accessory-wrap=true locale={}",
                net.minecraft.client.Minecraft.getInstance().options.languageCode);
    }
    private static void checkVikingPresentation() {
        var client = net.minecraft.client.Minecraft.getInstance();
        var entity = com.yuriscat.echowarrior.ModEntities.VIKING_BERSERKER_ECHO.create(client.level,
                net.minecraft.world.entity.EntitySpawnReason.LOAD);
        check(entity != null, "Viking preview factory");
        try {
            var renderer = (VikingBerserkerEchoRenderer)client.getEntityRenderDispatcher().getRenderer(entity);
            var model = renderer.getGeoModel();
            var state = new net.minecraft.client.renderer.entity.state.EntityRenderState();
            var mesh = model.getBakedModel(model.getModelResource(state));
            for (var bone : List.of("Eyes_Left", "Eyes_Right", "Eyes_Left_Glow", "Eyes_Right_Glow"))
                check(mesh.getBone(bone).isPresent(), "missing Viking eye bone " + bone);
            for (var clip : List.of("idle", "walk", "attack_left", "attack_right", "hook_axe", "blessing", "jump_slash"))
                check(model.getBakedAnimation(entity, "animation.viking_berserker." + clip) != null, "missing Viking clip " + clip);
            for (var type : List.of(com.yuriscat.echowarrior.ModParticles.VIKING_RAGE_WAVE, com.yuriscat.echowarrior.ModParticles.VIKING_HOOK_BITE)) {
                var particle = client.particleEngine.createParticle(type, 0, 160, 0, 2, 0, 1);
                check(particle instanceof VikingFxParticle, "Viking particle provider registration");
                int frames = type == com.yuriscat.echowarrior.ModParticles.VIKING_RAGE_WAVE ? 10 : 7;
                for (int i = 0; i < frames; i++) {
                    check(particle.isAlive(), "Viking sprite animation lifetime");
                    particle.tick();
                }
                check(!particle.isAlive(), "Viking effect completes");
            }
            for (boolean rage : new boolean[]{false, true}) {
                entity.setPreviewEnraged(rage);
                renderer.captureDefaultRenderState(entity, null, state, 0);
                var skin = model.getTextureResource(state);
                check(skin.getPath().endsWith(rage ? "_enraged.png" : "viking_berserker_echo.png")
                        && client.getResourceManager().getResource(skin).isPresent(), "Viking renderer resolves the correct skin");
            }
            var start = entity.getClass().getDeclaredMethod("start", int.class, long.class, int.class, int.class,
                    net.minecraft.world.entity.LivingEntity.class, float.class);
            start.setAccessible(true);
            var manager = entity.getAnimatableInstanceCache().getManagerForId(entity.getId());
            var controller = manager.getAnimationControllers().get("action");
            for (float speed : new float[]{1F, 1.5F}) {
                start.invoke(entity, 3, 0L, 34, 16, null, speed);
                for (int frame = 0; frame < 3; frame++) {
                    state.ageInTicks = ++entity.tickCount;
                    state.addGeckolibData(com.geckolib.constant.DataTickets.PARTIAL_TICK, 0F);
                    state.addGeckolibData(com.geckolib.constant.DataTickets.ANIMATABLE_MANAGER, manager);
                    state.addGeckolibData(com.geckolib.constant.DataTickets.IS_MOVING, false);
                    com.geckolib.animation.AnimationProcessor.extractControllerStates(entity, state, model);
                }
                check(controller.getAnimationSpeed() == speed && controller.getCurrentRawAnimation() != null,
                        "hook animation processor reads live normal and rage speeds");
            }
            var lines = EchoSkillTooltips.descriptions("gui.echo_warrior.summoner.skill.viking.berserkers_rage", 30, 14, 64, true);
            check(text(lines).contains("0.64"), "rage health formula reads preview max HP");
            var colors = new HashSet<Integer>();
            for (var line : lines) line.visit((style, part) -> {
                if (style.getColor() != null) colors.add(style.getColor().getValue());
                return Optional.empty();
            }, Style.EMPTY);
            check(colors.contains(0xAA0000), "rage description is dark red");
            EchoWarrior.LOGGER.info("VIKING CLIENT SELFTEST PASSED baked=7 eye-anchors=2 skins=2 hook-speeds=1,1.5 rage-color=true live-formula=true pixelfx=10,7");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not present the test Viking's hook action", error);
        } finally {
            entity.discard();
        }
    }

    private static void checkTranslations(String base) {
        var client = net.minecraft.client.Minecraft.getInstance();
        for (String locale : List.of("en_us", "zh_cn", "zh_tw", "ja_jp", "ru_ru", "pt_br", "es_es", "es_mx")) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("echo_warrior", "lang/" + locale + ".json");
            try (var reader = new java.io.InputStreamReader(
                    client.getResourceManager().getResource(id).orElseThrow().open(), java.nio.charset.StandardCharsets.UTF_8)) {
                var entries = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                for (var entry : entries.entrySet()) {
                    if (locale.equals(client.options.languageCode)
                            && entry.getKey().startsWith("item.echo_warrior.accessory.")
                            && entry.getKey().contains(".effect.")) {
                        checkAccessoryTooltip(entry.getKey(), client);
                    }
                    if (!entry.getKey().startsWith(base)
                            || !(entry.getKey().contains(".simple.") || entry.getKey().contains(".full."))) continue;
                    String raw = entry.getValue().getAsString();
                    if (entry.getKey().contains(".full.")) {
                        check(!raw.contains("*"), "no expanded stars: " + locale + " " + entry.getKey());
                        String plain = raw.replaceAll("</?(gray|attack|level|rage)>", "");
                        var values = java.util.regex.Pattern.compile("\\{[a-z][a-z0-9_]*\\}").matcher(plain);
                        while (values.find()) {
                            check(plain.substring(0, values.start()).matches("(?s).*[)）]\\s*[=＝]\\s*"),
                                    "each full result follows its own formula: " + locale + " " + entry.getKey());
                        }
                    }
                    // A deliberately wide current value exercises wrapping in every shipped base locale.
                    var line = EchoSkillTooltips.colored(entry.getValue().getAsString().replaceAll("\\{[a-z][a-z0-9_]*\\}", "123.45"));
                    for (int width : new int[]{160, 240, 320, 480}) {
                        var restored = new StringBuilder();
                        for (var wrapped : EchoSkillTooltips.wrap(client.font, List.of(line), width)) {
                            check(client.font.width(wrapped) <= Math.min(320, width - 16),
                                    "localized real-font width: " + locale + " " + entry.getKey());
                            wrapped.accept((index, style, codePoint) -> { restored.appendCodePoint(codePoint); return true; });
                        }
                        check(restored.toString().replaceAll("\\s", "").equals(line.getString().replaceAll("\\s", "")),
                                "localized text remains complete: " + locale + " " + entry.getKey());
                    }
                }
            } catch (java.io.IOException failure) {
                throw new IllegalStateException("Cannot check skill locale: " + locale, failure);
            }
        }
    }
    private static void checkAccessoryTooltip(String key, net.minecraft.client.Minecraft client) {
        for (int color : new int[]{0x93CE85, 0xE46D6D}) {
            var original = Component.literal("+").withStyle(style -> style.withColor(color))
                    .append(Component.translatable(key).withStyle(style -> style.withColor(color)));
            for (int width : new int[]{160, 240, 320, 480}) {
                var restored = new StringBuilder();
                for (var line : PetFeedbackLayout.wrapTooltipLines(client.font, List.of(original), width)) {
                    check(client.font.width(line) <= PetFeedbackLayout.availableWidth(width), "accessory tooltip width: " + key);
                    line.visit((style, value) -> {
                        check(value.isEmpty() || style.getColor() != null && style.getColor().getValue() == color,
                                "accessory polarity color: " + key);
                        return Optional.empty();
                    }, line.getStyle());
                    restored.append(line.getString());
                }
                check(restored.toString().replaceAll("\\s", "").equals(original.getString().replaceAll("\\s", "")),
                        "accessory tooltip remains complete: " + key);
            }
        }
    }
    private static String text(List<Component> lines) {
        // Localized percent spacing is typography; keep the numeric assertions unchanged.
        return String.join("\n", lines.stream().map(Component::getString).toList())
                .replace(" %", "%").replace("\u00a0%", "%").replace("\u202f%", "%");
    }
    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException("Skill tooltip: " + message);
    }
}
