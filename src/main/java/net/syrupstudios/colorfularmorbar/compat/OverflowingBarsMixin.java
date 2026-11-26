package net.syrupstudios.colorfularmorbar.compat;

//? if !fabric || >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.syrupstudios.colorfularmorbar.ArmorBarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
//? if <1.21 {
@Mixin(targets = "fuzs.overflowingbars.client.handler.BarOverlayRenderer", remap = false)
//?} elif <26 {
@Mixin(targets = "fuzs.overflowingbars.client.gui.BarOverlayRenderer", remap = false)
//?} else {
@Mixin(targets = "fuzs.overflowingbars.common.client.gui.BarOverlayRenderer", remap = false)
//?}
public class OverflowingBarsMixin {
    //? if <1.21 {
    @Inject(method = "renderArmorLevelBar", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colorfulArmorBar$renderArmor(GuiGraphics graphics, int width, int height, Minecraft minecraft,
                                                     int leftHeight, boolean rowCount, boolean unmodified, CallbackInfo ci) {
        ArmorBarRenderer.render(graphics, height - leftHeight);
        ci.cancel();
    }
    //?} elif <1.21.11 {
    @Inject(method = "renderArmorLevelBar", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colorfulArmorBar$renderArmor(Minecraft minecraft, GuiGraphics graphics, int leftHeight,
                                                     boolean rowCount, boolean unmodified, CallbackInfo ci) {
        ArmorBarRenderer.render(graphics, graphics.guiHeight() - leftHeight);
        ci.cancel();
    }
    //?} else {
    @Inject(method = "renderArmorLevelBar", at = @At("HEAD"), cancellable = true, remap = false)
    private static void colorfulArmorBar$renderArmor(GuiGraphics graphics, Player player, int leftHeight,
                                                     boolean rowCount, CallbackInfo ci) {
        ArmorBarRenderer.render(graphics, graphics.guiHeight() - leftHeight);
        ci.cancel();
    }
    //?}
}
*///?}
