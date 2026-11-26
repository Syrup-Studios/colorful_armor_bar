package net.syrupstudios.colorfularmorbar;

//? if fabric && <1.21.11 {
import net.minecraft.client.gui.GuiGraphics;

public final class ArmorRenderState {
    public static boolean rendered;

    public static void render(GuiGraphics graphics, int top) {
        rendered = true;
        ArmorBarRenderer.render(graphics, top);
    }
}
//?}
