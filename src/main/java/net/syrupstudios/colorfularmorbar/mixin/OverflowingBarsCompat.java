package net.syrupstudios.colorfularmorbar.mixin;

//? if fabric && <1.21 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.syrupstudios.colorfularmorbar.ArmorRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fuzs.overflowingbars.client.handler.BarOverlayRenderer", remap = false)
public class OverflowingBarsCompat {
    @Inject(method = "renderArmorLevelBar", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colorfulArmorBar$renderArmor(GuiGraphics graphics, int width, int height, Minecraft minecraft,
                                                      int leftHeight, boolean rowCount, boolean unmodified, CallbackInfo ci) {
        ArmorRenderState.render(graphics, height - leftHeight);
        ci.cancel();
    }
}
*///?}
