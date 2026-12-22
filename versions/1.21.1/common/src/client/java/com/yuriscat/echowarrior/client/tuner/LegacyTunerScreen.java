package com.yuriscat.echowarrior.client.tuner;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class LegacyTunerScreen extends Screen {
    LegacyTunerScreen(Component title) { super(title); }
    @Override public final boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return scroll(x, y, vertical);
    }
    static void tickEditor(net.minecraft.client.gui.components.EditBox editor) {
        // 1.21.1 EditBox reads the clock during rendering and has no tick method.
    }
    static void clip(net.minecraft.client.gui.GuiGraphics g, EchoTunerScreen screen, int y, int width) {
        // GuiGraphics ignores the pose for scissor rectangles. Include both fractional edge pixels.
        g.enableScissor((int)Math.floor(screen.screenX(244)), (int)Math.floor(screen.screenY(y)),
                (int)Math.ceil(screen.screenX(244 + width)), (int)Math.ceil(screen.screenY(y + 18)));
    }
    static net.minecraft.client.sounds.SoundEventListener listener(java.util.function.Consumer<net.minecraft.client.resources.sounds.SoundInstance> record) {
        return (sound, event, range) -> record.accept(sound);
    }
    abstract boolean scroll(double x, double y, double vertical);
}
