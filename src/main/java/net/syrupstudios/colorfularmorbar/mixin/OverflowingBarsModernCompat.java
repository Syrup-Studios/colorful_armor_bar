package net.syrupstudios.colorfularmorbar.mixin;

//? if fabric && >=1.21 && <1.21.11 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.syrupstudios.colorfularmorbar.ArmorRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fuzs.overflowingbars.client.gui.BarOverlayRenderer", remap = false)
public class OverflowingBarsModernCompat {
    @Inject(method = "renderArmorLevelBar", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colorfulArmorBar$renderArmor(Minecraft minecraft, GuiGraphics graphics, int leftHeight,
                                                      boolean rowCount, boolean unmodified, CallbackInfo ci) {
        ArmorRenderState.render(graphics, graphics.guiHeight() - leftHeight);
        ci.cancel();
    }
}
//?}
