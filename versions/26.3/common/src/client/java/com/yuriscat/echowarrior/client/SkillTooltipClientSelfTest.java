package com.yuriscat.echowarrior.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.geckolib.constant.dataticket.DataTicket;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.particle.GlowParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModParticles;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import net.minecraft.client.Minecraft;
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
        checkSummonerGear();
        checkEquipmentScreen();
        check(text(EchoSkillTooltips.descriptions(base + "egyptian.cone_arrow", 200, 1, false)).contains("135%*"),
                "tooltip preserves penetration above 100%");
        EchoWarrior.LOGGER.info("SKILL TOOLTIP CLIENT SELFTEST PASSED current-values=true styles=gray-red-green short-full=9 inline-formulas=true resource-locales=8 accessory-wrap=true locale={}",
                net.minecraft.client.Minecraft.getInstance().options.languageCode);
    }
    private static void checkVikingSweeps(VikingBerserkerEchoEntity entity, VikingBerserkerEchoRenderer renderer) {
        var state = renderer.createRenderState(entity, 1);
        var model = renderer.getGeoModel();
        state.addGeckolibData(VikingBerserkerEchoRenderer.IN_WORLD, true);
        float previousTravel = 0;
        record Frame(double time, int ribbons, int alpha) {}
        var normal = List.of(new Frame(0.25, 0, 0), new Frame(0.40, 1, 128), new Frame(0.58, 1, 60), new Frame(0.72, 0, 0));
        record Action(String clip, List<Frame> frames) {}
        for (var action : List.of(new Action("attack_right", normal), new Action("attack_left", normal),
                new Action("hook_axe", List.of(new Frame(0.18, 0, 0), new Frame(0.42, 1, 128),
                        new Frame(0.68, 1, 128), new Frame(0.89, 0, 0), new Frame(1.04, 1, 128), new Frame(1.3, 0, 0))),
                new Action("jump_slash", List.of(new Frame(0.24, 0, 0), new Frame(0.42, 2, 128),
                        new Frame(0.64, 0, 0), new Frame(0.80, 2, 128), new Frame(1.0, 0, 0))),
                new Action("blessing", List.of(new Frame(0.40, 0, 0))))) {
            var animation = model.getBakedAnimation(entity, "animation.viking_berserker." + action.clip);
            for (Frame frame : action.frames) {
                double time = frame.time;
                var point = com.geckolib.animation.state.AnimationPoint.createFor(animation, null, animation.loopType(), time);
                var controller = new com.geckolib.animation.state.ControllerState(point, null, -1, 0, false, null, state,
                        new it.unimi.dsi.fastutil.objects.Reference2DoubleOpenHashMap<>());
                state.addGeckolibData(com.geckolib.constant.DataTickets.ANIMATION_CONTROLLER_STATES,
                        new com.geckolib.animation.state.ControllerState[]{controller});
                int[] draws = {0};
                float[] travel = {0};
                var collector = new SubmitNodeStorage() {
                    @Override public void submitCustomGeometry(PoseStack stack, RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
                        if (type != VikingAxeSweepLayer.SWEEP) return;
                        try (var buffer = new ByteBufferBuilder(4096)) {
                            var vertices = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                            draw.render(stack.last(), vertices);
                            try (var ribbon = vertices.buildOrThrow()) {
                                int count = ribbon.drawState().vertexCount();
                                check(count >= 4, "visible axe ribbon");
                                var data = ribbon.vertexBuffer();
                                var format = DefaultVertexFormat.ENTITY;
                                int stride = format.getVertexSize();
                                int alphaOffset = format.getElement(DefaultVertexFormat.COLOR_SEMANTIC_NAME).offset() + 3;
                                for (int i = 0; i < count; i++)
                                    check(Byte.toUnsignedInt(data.get(i * stride + alphaOffset)) == frame.alpha, "axe trail opacity");
                                int x = format.getElement(DefaultVertexFormat.POSITION_SEMANTIC_NAME).offset();
                                travel[0] = data.getFloat((count - 3) * stride + x) - data.getFloat(x);
                            }
                        }
                        draws[0]++;
                    }
                };
                renderer.performRenderPass(state, new PoseStack(), collector, new CameraRenderState());
                check(draws[0] == frame.ribbons, "axe sweep window for " + action.clip + " at " + time);
                if (action.clip.startsWith("attack_") && time == 0.40) {
                    check(Math.abs(travel[0]) > 0.1 && (previousTravel == 0 || travel[0] * previousTravel < 0), "opposite blade trajectories");
                    previousTravel = travel[0];
                }
            }
        }
        EchoWarrior.LOGGER.info("VIKING AXE SWEEP CLIENT SELFTEST PASSED alpha=128 normal=opposite hook=cast,pull,chop jump=two-axes");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void checkSummonerGear() {
        var client = Minecraft.getInstance();
        checkReferenceDye("hawkeye_lens", 0xBE820A, 0x5D83B4);
        checkReferenceDye("fractured_crystal_blade", 0xAE0EE0, 0xD37FEA);
        checkReferenceDye("viking_tortoise_brooch", 0x86836E, 0xBEBCAF);
        var items = List.of(net.minecraft.world.item.Items.DIAMOND_HELMET, net.minecraft.world.item.Items.GOLDEN_CHESTPLATE,
                net.minecraft.world.item.Items.IRON_LEGGINGS, net.minecraft.world.item.Items.NETHERITE_BOOTS,
                net.minecraft.world.item.Items.DIAMOND_SWORD);
        for (var hero : com.yuriscat.echowarrior.item.EchoHeroType.values()) {
            var entity = (com.yuriscat.echowarrior.entity.EquippedEchoMob)EchoPreviewFactory.create(client.level, hero);
            var renderer = (com.geckolib.renderer.GeoEntityRenderer)client.getEntityRenderDispatcher().getRenderer(entity);
            var state = new net.minecraft.client.renderer.entity.state.EntityRenderState();
            var model = renderer.getGeoModel();
            for (int i = 0; i < 5; i++) entity.setItemSlot(com.yuriscat.echowarrior.item.EchoGear.SLOTS[i], new net.minecraft.world.item.ItemStack(items.get(i)));
            Identifier previous = null;
            for (int look = 0; look < 3; look++) {
                entity.previewLook(look);
                renderer.captureDefaultRenderState(entity, null, state, 0);
                Identifier texture = model.getTextureResource(state);
                check(!texture.equals(previous), "gear style switch " + hero + "/" + look);
                if (look == 2) check(texture.getPath().endsWith(hero.id() + "_echo.png"), "hidden gear " + hero);
                else {
                    check(texture.getPath().startsWith("dynamic/gear/"), "gear texture " + hero);
                    var dyn = (net.minecraft.client.renderer.texture.DynamicTexture)client.getTextureManager().getTexture(texture);
                    check(dyn.getPixels() != null && dyn.getPixels().getWidth() == 128, "uploaded gear " + hero);
                }
                previous = texture;
            }
        }
        EchoWarrior.LOGGER.info("SUMMONER GEAR CLIENT SELFTEST PASSED heroes=6 textures=12 hidden=6 referenceDyes=3");
    }

    private static void checkReferenceDye(String name, int main, int accent) {
        var path = EchoWarrior.id("textures/item/" + name + "_accessory.png");
        try (var input = Minecraft.getInstance().getResourceManager().open(path);
             var image = com.mojang.blaze3d.platform.NativeImage.read(input)) {
            int w = image.getWidth(), h = image.getHeight();
            int[] pixels = new int[w * h];
            for (int i = 0; i < pixels.length; i++) pixels[i] = image.getPixel(i % w, i / w);
            check(new EchoDye.Palette(main, accent).equals(EchoDye.extract(pixels, w, h)), "original preview palette " + name);
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Missing reference icon " + name, error);
        }
    }

    private static void checkSavedLayoutOffsets() {
        var layout = com.yuriscat.echowarrior.layout.SummonerLayout.get();
        var saved = layout.snapshot();
        try {
            // A new profile skips setOffset. Loading a saved zero must produce the same coordinates.
            for (var part : com.yuriscat.echowarrior.layout.SummonerLayout.Element.values()) {
                layout.setOffset(part, 0, 0);
                check(layout.offsetX(part) == 0 && layout.offsetY(part) == 0, "saved zero offset for " + part);
                layout.setOffset(part, 1000, 0);
                check(part.baseX + layout.offsetX(part) + part.width == 261, "v7 right bound for " + part);
                layout.setOffset(part, -1000, 0);
                check(part.baseX + layout.offsetX(part) == 20, "v7 left bound for " + part);
            }
        } finally {
            layout.restore(saved);
        }
    }

    private static void checkEquipmentScreen() {
        checkSavedLayoutOffsets();
        var client = Minecraft.getInstance();
        var stack = new net.minecraft.world.item.ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
        var relic = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                EchoWarrior.id("roman_legionary_relic")));
        com.yuriscat.echowarrior.item.EchoRelicState.ensureInitialized(relic, net.minecraft.util.RandomSource.create(29), 0);
        com.yuriscat.echowarrior.item.EchoIdentity.rename(relic, "小猫 Echo");
        com.yuriscat.echowarrior.item.TestEchoSummonerItem.setRelicStack(stack, relic);
        var menu = new com.yuriscat.echowarrior.menu.SummonerMenu(99, client.player.getInventory(), 0, stack);
        check(menu.getSlot(8).x == 6 && menu.getSlot(8).y == 20 && menu.getSlot(12).y == 94
                  && menu.getSlot(13).x == 28 && menu.getSlot(6).x == 199 && menu.getSlot(7).x == 237,
                "v7 20px shift, fuel, relic and new slots");
        var screen = new SummonerPreviewScreen(menu, client.player.getInventory(), Component.empty());
        try {
            var sync = menu.getClass().getDeclaredField("relicSyncToken");
            sync.setAccessible(true);
            ((net.minecraft.world.inventory.DataSlot)sync.get(menu)).set(com.yuriscat.echowarrior.menu.SummonerMenu.relicSyncToken(relic));
            var mask = menu.getClass().getDeclaredField("traitMaskLow");
            mask.setAccessible(true);
            var editor = screen.getClass().getDeclaredField("nameEditor");
            editor.setAccessible(true);
            screen.init(401, 251);
            for (int traits = 2; traits <= 4; traits++) {
                ((net.minecraft.world.inventory.DataSlot)mask.get(menu)).set((1 << traits) - 1);
                int editX = 70 + 188 - traits * 11 - 4 - 9;
                var event = new net.minecraft.client.input.MouseButtonEvent(editX + 2, 25 + 10,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                screen.mouseClicked(event, false);
                screen.mouseReleased(event);
                var input = (net.minecraft.client.gui.components.EditBox)editor.get(screen);
                check(input.isFocused() && input.getValue().equals("小猫 Echo"), "edit rect for " + traits + " traits");
                screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
                check(!input.isFocused(), "Esc cancels");
            }
            menu.summonerContainer().setItem(12, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
            var display = new net.minecraft.client.renderer.state.gui.GuiRenderState();
            var graphics = new net.minecraft.client.gui.GuiGraphicsExtractor(client, display, 88, 121);
            screen.extractRenderStateWithTooltipAndSubtitles(graphics, 88, 121, 0);
            var warning = screen.getClass().getDeclaredField("warningOpacity");
            warning.setAccessible(true);
            check(warning.getFloat(screen) == 1, "bow on melee warning");
            menu.summonerContainer().setItem(12, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            screen.extractRenderStateWithTooltipAndSubtitles(new net.minecraft.client.gui.GuiGraphicsExtractor(client,
                    new net.minecraft.client.renderer.state.gui.GuiRenderState(), 0, 0), 0, 0, 0);
            check(warning.getFloat(screen) == 0, "warning clears on replacement");
            EchoWarrior.LOGGER.info("SUMMONER SCREEN SELFTEST PASSED shift=20 traits=2,3,4 edit=true escape=true warning=true");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Summoner screen fixture", error);
        }
    }

    private static void checkVikingPresentation() {
        var client = net.minecraft.client.Minecraft.getInstance();
        var entity = (VikingBerserkerEchoEntity)EchoPreviewFactory.create(client.level,
                com.yuriscat.echowarrior.item.EchoHeroType.VIKING_BERSERKER);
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
            checkVikingSweeps(entity, renderer);
            checkVikingRageParticles(client, entity);
            checkVikingPupils(client, entity, renderer);
            checkRageCounter(client);
            for (var type : List.of(com.yuriscat.echowarrior.ModParticles.VIKING_RAGE_WAVE, com.yuriscat.echowarrior.ModParticles.VIKING_HOOK_BITE)) {
                var particle = client.particleEngine.createParticle(type, 0, 160, 0, 2, 0, 1);
                check(particle instanceof VikingFxParticle, "Viking particle provider registration");
                checkPixelPitch((VikingFxParticle)particle, type == ModParticles.VIKING_RAGE_WAVE ? "viking_rage_wave" : "viking_hook_bite");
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
            start.invoke(entity, 3, client.level.getGameTime(), 34, 16, null, 1F);
            var castYaw = entity.getClass().getDeclaredField("CAST_YAW");
            castYaw.setAccessible(true);
            @SuppressWarnings("unchecked")
            var yawKey = (net.minecraft.network.syncher.EntityDataAccessor<Float>)castYaw.get(null);
            entity.getEntityData().set(yawKey, 131F);
            for (int t = 0; t < 4; t++) entity.tick();
            renderer.captureDefaultRenderState(entity, null, state, 1);
            check(Math.abs(net.minecraft.util.Mth.wrapDegrees(state.getGeckolibData(com.geckolib.constant.DataTickets.ENTITY_BODY_YAW) - 131F)) < 0.01,
                    "actual GeckoLib model follows the committed server hook direction");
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
            checkVikingSkillCopy();
            EchoWarrior.LOGGER.info("VIKING CLIENT SELFTEST PASSED baked=7 eye-anchors=2 skins=2 hook-speeds=1,1.5 rage-color=true live-formula=true pixelfx=10,7 anger=vanilla-head-rise ember=anger-mark-full-bright mote-density=scaled mote-frenzy=live skill-world-texel=0.0375 body-world-texel=potion-range eye-trail=glow-cross");
        } catch (ReflectiveOperationException | java.io.IOException error) {
            throw new IllegalStateException("Could not present the test Viking's hook action", error);
        } finally {
            entity.discard();
        }
    }

    private static void checkVikingSkillCopy() {
        for (var skill : List.of("coastal_raider", "hook_axe", "blood_rush", "ullrs_ship", "berserkers_rage")) {
            String key = "gui.echo_warrior.summoner.skill.viking." + skill;
            var normal = EchoSkillTooltips.descriptions(key, 1, 7, false);
            var alt = EchoSkillTooltips.descriptions(key, 1, 7, true);
            boolean hasNote = switch (skill) {
                case "coastal_raider", "hook_axe", "blood_rush" -> true;
                default -> false;
            };
            check(alt.size() == normal.size() + (hasNote ? 1 : 0) && normal.equals(alt.subList(0, normal.size())),
                    "Alt retains the short description and reveals only its note: " + skill);
            int normalLines = switch (skill) {
                case "hook_axe", "blood_rush" -> 1;
                default -> 2;
            };
            for (int i = 0; i < alt.size(); i++) {
                int color = i < normalLines ? 0xFFFFFF : i < normal.size() ? 0xAA0000 : 0xAAAAAA;
                var colors = new HashSet<Integer>();
                alt.get(i).visit((style, part) -> {
                    if (!part.isEmpty()) colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
                    return Optional.empty();
                }, Style.EMPTY);
                var expected = skill.equals("hook_axe") && i == normal.size() ? java.util.Set.of(color, 0xFF5555) : java.util.Set.of(color);
                check(colors.equals(expected), "Viking tooltip color: " + skill);
            }
            if (hasNote) check(alt.getLast().getString().startsWith("-"), "Alt note uses the shared dash format");
            if (skill.equals("hook_axe")) {
                check(alt.getLast().getString().contains("4")
                                && EchoSkillTooltips.descriptions(key, 30, 14, true).getLast().getString().contains("6"),
                        "armor reduction in the Alt note follows current Attack");
            }
        }
    }

    private static Object textField(net.minecraft.client.renderer.state.gui.GuiTextRenderState state, String name) throws ReflectiveOperationException {
        var field = state.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(state);
    }

    private static void checkRageCounter(Minecraft client) throws ReflectiveOperationException {
        for (int rage : new int[]{0, 5, 95, 100}) {
            for (boolean enraged : new boolean[]{false, true}) {
                var state = new net.minecraft.client.renderer.state.gui.GuiRenderState();
                var graphics = new net.minecraft.client.gui.GuiGraphicsExtractor(client, state, 0, 0);
                SummonerPreviewScreen.renderVikingRage(graphics, client.font, 40, 30, rage, enraged);
                var labels = new java.util.ArrayList<net.minecraft.client.renderer.state.gui.GuiTextRenderState>();
                state.forEachText(labels::add);
                check(labels.size() == (rage == 0 ? 0 : 1), "rage counter hides at zero");
                if (labels.isEmpty()) continue;
                var label = labels.getFirst();
                var text = new StringBuilder();
                var glyphs = (net.minecraft.util.FormattedCharSequence)textField(label, "text");
                glyphs.accept((i, style, codePoint) -> { text.appendCodePoint(codePoint); return true; });
                int width = client.font.width(glyphs);
                var right = label.pose.transformPosition((int)textField(label, "x") + width, (int)textField(label, "y"), new org.joml.Vector2f());
                check(text.toString().equals(Integer.toString(rage)) && (int)textField(label, "color") == (enraged ? 0xFFFF5050 : 0xFFFFAA33)
                                && right.x == 56 && right.y == 38 && label.pose.m00() == 1 && label.pose.m11() == 1 && (boolean)textField(label, "dropShadow"),
                        "every rage value ends at the same bottom-right edge at full charge-count size");
            }
        }
    }

    private static void checkVikingRageParticles(Minecraft client, VikingBerserkerEchoEntity entity) throws ReflectiveOperationException, java.io.IOException {
        var pos = client.player.position().add(0, 12, 0);
        entity.setPos(pos);
        client.level.addEntity(entity);
        for (var type : List.of(ModParticles.VIKING_ANGER, ModParticles.VIKING_HURT_ANGER)) {
            boolean hurt = type == ModParticles.VIKING_HURT_ANGER;
            var icon = client.particleEngine.createParticle(type, pos.x, pos.y + 64, pos.z, 0, 0, 0);
            check(icon instanceof net.minecraft.client.particle.HeartParticle, "rage gain uses vanilla angry-villager particle");
            int lifetime = icon.getLifetime();
            check(lifetime >= (hurt ? 4 : 5) && lifetime <= (hurt ? 6 : 7), "double previous lifetime");
            check(Math.abs(icon.getBoundingBox().minY - (pos.y + 64)) < 1e-5, "angry-villager origin is at the requested height");
            var start = icon.getBoundingBox().getCenter();
            double previousY = start.y;
            for (int t = 0; t < lifetime; t++) {
                icon.tick();
                var point = icon.getBoundingBox().getCenter();
                check(point.y > previousY && Math.hypot(point.x - start.x, point.z - start.z) < 0.05,
                        "the villager feedback rises above its origin throughout its visible life");
                previousY = point.y;
            }
        }

        var emission = entity.getClass().getDeclaredMethod("shouldEmitRageMote");
        emission.setAccessible(true);
        for (int rage : new int[]{0, 10, 50, 100}) {
            var state = new net.minecraft.nbt.CompoundTag();
            state.putInt("Rage", rage);
            entity.readMigrationState(state);
            int emitted = 0;
            for (int t = 0; t < 280; t++) if ((boolean)emission.invoke(entity)) emitted++;
            check(emitted == (rage == 0 ? 0 : 5 + rage), "mote density at " + rage + " rage");
        }
        var dark = net.minecraft.core.BlockPos.containing(pos.x, client.level.getMinY() + 1, pos.z);
        var mote = (VikingRageMoteParticle)client.particleEngine.createParticle(new ModParticles.RageMote(entity.getId()),
                pos.x, dark.getY(), pos.z, 0, 0, 0);
        check(mote != null && client.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, dark) == 0
                && client.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, dark) == 0
                && mote.getLightCoords(0) == net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, "ember renders full-bright in darkness");
        var potion = new MobEffectInstance(MobEffects.SPEED, 200).getParticleOptions();
        check(potion.getType() == ParticleTypes.ENTITY_EFFECT, "body-size reference is the potion swirl on a living entity");
        checkPotionPixelPitch(client, pos, potion, Identifier.withDefaultNamespace("textures/particle/effect_7.png"));
        var angerSprite = Identifier.withDefaultNamespace("textures/particle/angry.png");
        checkPotionPixelPitch(client, pos, ModParticles.VIKING_ANGER, angerSprite);
        checkPotionPixelPitch(client, pos, ModParticles.VIKING_HURT_ANGER, angerSprite);
        checkPotionPixelPitch(client, pos, new ModParticles.RageMote(entity.getId()), EchoWarrior.id("textures/particle/viking_rage_mote/00.png"));
        checkPotionPixelPitch(client, pos, ParticleTypes.SOUL, Identifier.withDefaultNamespace("textures/particle/soul_0.png"));
        mote.tick();
        double calmRise = mote.getBoundingBox().minY - dark.getY();
        double before = mote.getBoundingBox().minY;
        entity.setPreviewEnraged(true);
        mote.tick();
        check(calmRise > 0 && mote.getBoundingBox().minY - before > 2.7 * calmRise, "existing mote accelerates as the owner enters frenzy");
        for (int i = 0; i < 12; i++) mote.tick();
        check(!mote.isAlive(), "frenzied mote burns out sooner");
        entity.setPreviewEnraged(false);
    }

    private static void checkPotionPixelPitch(Minecraft client, Vec3 pos, ParticleOptions options, Identifier texture) throws java.io.IOException {
        try (var file = client.getResourceManager().open(texture); var image = NativeImage.read(file)) {
            check(image.getWidth() == image.getHeight(), "square body particle sprite " + texture);
            float min = Float.POSITIVE_INFINITY, max = 0F;
            for (int i = 0; i < 16; i++) {
                var particle = (SingleQuadParticle)client.particleEngine.createParticle(options, pos.x, pos.y, pos.z, 0, 0, 0);
                check(particle != null, "body particle provider " + texture);
                float pitch = 2 * particle.getQuadSize(1) / image.getWidth();
                check(pitch >= 0.01875F - 1e-6F && pitch <= 0.0375F + 1e-6F, "potion world pixel size " + texture);
                min = Math.min(min, pitch);
                max = Math.max(max, pitch);
                particle.remove();
            }
            check(max > min, "potion-sized particles retain natural size variation " + texture);
        }
    }

    private static void checkPixelPitch(net.minecraft.client.particle.SingleQuadParticle particle, String name) throws java.io.IOException {
        var manager = Minecraft.getInstance().getResourceManager();
        try (var file = manager.open(EchoWarrior.id("textures/particle/" + name + "/00.png")); var image = NativeImage.read(file)) {
            check(particle != null && image.getWidth() == image.getHeight()
                    && Math.abs(2 * particle.getQuadSize(1) / image.getWidth() - 0.0375) < 1e-6, "vanilla world texel size: " + name);
        }
    }

    private static void checkVikingPupils(Minecraft client, VikingBerserkerEchoEntity entity, VikingBerserkerEchoRenderer renderer) throws java.io.IOException, ReflectiveOperationException {
        var manager = client.getResourceManager();
        try (var file = manager.open(Identifier.withDefaultNamespace("textures/particle/angry.png")); var image = NativeImage.read(file)) {
            var vanilla = (net.minecraft.client.particle.SingleQuadParticle)client.particleEngine.createParticle(
                    net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, 0, 160, 0, 0, 0, 0);
            check(image.getWidth() == 8 && vanilla != null && vanilla.getQuadSize(1) >= 0.15F && vanilla.getQuadSize(1) <= 0.30F,
                    "fully opened vanilla angry villager reference");
        }
        var skin = EchoWarrior.id("textures/entity/viking_berserker_echo_enraged.png");
        try (var file = manager.open(skin); var image = NativeImage.read(file)) {
            for (int x = 65; x < 67; x++) check(image.getPixel(x, 56) == 0xffb21222 && image.getPixel(x, 57) == 0xffff4e46,
                    "enraged pupil has its two authored reds");
        }
        var queueField = ParticleEngine.class.getDeclaredField("particlesToAdd");
        queueField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var queue = (java.util.Queue<Particle>)queueField.get(client.particleEngine);
        var timeField = VikingBerserkerEchoRenderer.class.getDeclaredField("GAME_TIME");
        timeField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var time = (DataTicket<Long>)timeField.get(null);
        Vec3 start = client.gameRenderer.mainCamera().position().add(0, 0, 3);
        entity.snapTo(start);
        long now = client.level.getGameTime();
        // Consume the model's draw task so GeckoLib reaches both eye-anchor callbacks.
        try (var buffer = new ByteBufferBuilder(65536)) {
            var collector = new SubmitNodeStorage() {
                @Override public void submitCustomGeometry(PoseStack stack, RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
                    var vertices = new BufferBuilder(buffer, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                    draw.render(stack.last(), vertices);
                    try (var mesh = vertices.buildOrThrow()) { check(mesh.drawState().vertexCount() > 0, "Viking model geometry"); }
                }
            };
            for (int frame = 0; frame < 6; frame++) {
                entity.setPreviewEnraged(frame >= 1 && frame <= 4);
                if (frame == 3) entity.setPos(start.add(0.3, 0, 0));
                if (frame == 4) entity.snapTo(start.add(3, 0, 0));
                var state = renderer.createRenderState(entity, 1);
                state.addGeckolibData(time, now + Math.max(0, frame - 2));
                int before = queue.size();
                renderer.performRenderPass(state, new PoseStack(), collector, new CameraRenderState());
                var sparks = queue.stream().skip(before).filter(GlowParticle.class::isInstance).map(GlowParticle.class::cast).toList();
                switch (frame) {
                    case 1, 4 -> {
                        check(sparks.size() == 2, "one cross per eye on first sample or teleport");
                        double separation = sparks.getFirst().getBoundingBox().getCenter().distanceTo(sparks.getLast().getBoundingBox().getCenter());
                        check(separation > 0.12 && separation < 0.4, "separate red crosses at the two pupils");
                    }
                    case 3 -> check(sparks.size() > 2 && sparks.size() <= 16, "movement fills the short eye trails");
                    default -> check(sparks.isEmpty(), "no duplicate crosses in one tick or outside frenzy");
                }
                for (var spark : sparks) {
                    check(spark.getLifetime() == 4 && spark.getQuadSize(1) >= 0.024F - 1e-6F && spark.getQuadSize(1) <= 0.048F + 1e-6F,
                            "original glow-cross lifetime and scale");
                    var position = spark.getBoundingBox().getCenter();
                    check(position.distanceToSqr(entity.getEyePosition()) < 1, "world particle is near its Viking's eyes");
                    spark.tick();
                    check(position.distanceToSqr(spark.getBoundingBox().getCenter()) < 1e-10, "glow cross stays at the sampled world position");
                }
            }
        }
    }

    private static void checkTranslations(String base) {
        var client = net.minecraft.client.Minecraft.getInstance();
        for (String locale : List.of("en_us", "zh_cn", "zh_tw", "ja_jp", "ru_ru", "pt_br", "es_es", "es_mx")) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("echo_warrior", "lang/" + locale + ".json");
            try (var reader = new java.io.InputStreamReader(
                    client.getResourceManager().getResource(id).orElseThrow().open(), java.nio.charset.StandardCharsets.UTF_8)) {
                var entries = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                for (var page : com.yuriscat.echowarrior.knowledge.KnowledgeCatalog.entriesForCulture("viking")) {
                    var body = Component.literal(entries.get(page.bodyKey()).getAsString());
                    var layout = KnowledgeReaderScreen.layoutBody(client.font, body, !page.illustrations().isEmpty());
                    check(layout.fits(), "Viking knowledge text fits on the page: " + locale + " " + page.id());
                }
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
        EchoWarrior.LOGGER.info("VIKING KNOWLEDGE LAYOUT PASSED pages=5 locales=8");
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
