package net.syrupstudios.colorfularmorbar.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.syrupstudios.colorfularmorbar.ArmorBarRenderer;
//? if fabric && <1.21.11
import net.syrupstudios.colorfularmorbar.ArmorRenderState;
import org.spongepowered.asm.mixin.Mixin;
//? if neoforge
/*import org.spongepowered.asm.mixin.Shadow;*/
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if fabric && <1.21
/*import org.spongepowered.asm.mixin.injection.ModifyVariable;*/
//? if fabric && <1.21
/*import org.spongepowered.asm.mixin.Unique;*/
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class InGameHudArmorMixin {

    //? if neoforge {
    /*@Redirect(method = "renderArmor", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getArmorValue()I"))
    private static int colorfulArmorBar$skipVanillaArmor(Player instance) {
        return 0;
    }
    *///?} elif <1.21 {
    /*@Redirect(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getArmorValue()I"))
    private int colorfulArmorBar$skipVanillaArmor(Player instance) {
        return 0;
    }
    *///?}

    // NeoForge splits the HUD into independent layers and tracks their vertical
    // position with leftHeight. Hook its armor layer after health has advanced it.
    //? if neoforge {
    /*@Shadow
    private int leftHeight;

    @Inject(method = "renderArmorLevel", at = @At("HEAD"))
    private void colorfulArmorBar$renderNeoForgeArmor(GuiGraphics guiGraphics, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (ArmorBarRenderer.render(guiGraphics, guiGraphics.guiHeight() - leftHeight)
                && player != null && player.getArmorValue() <= 0) {
            leftHeight += 10;
        }
    }
    *///?} elif fabric && <1.21 {
    /*@Unique private int colorfulArmorBar$armorTop;
    @Unique private boolean colorfulArmorBar$hasArmorTop;

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"))
    private void colorfulArmorBar$beginArmorRender(GuiGraphics guiGraphics, CallbackInfo ci) {
        ArmorRenderState.rendered = false;
        colorfulArmorBar$hasArmorTop = false;
    }

    @ModifyVariable(method = "renderPlayerHealth", at = @At("STORE"), ordinal = 9)
    private int colorfulArmorBar$recordArmorTop(int armorTop) {
        colorfulArmorBar$armorTop = armorTop;
        colorfulArmorBar$hasArmorTop = true;
        return armorTop;
    }

    @Inject(method = "renderPlayerHealth", at = @At("TAIL"))
    private void colorfulArmorBar$renderVanillaArmor(GuiGraphics guiGraphics, CallbackInfo ci) {
        if (!ArmorRenderState.rendered && colorfulArmorBar$hasArmorTop) {
            ArmorBarRenderer.render(guiGraphics, colorfulArmorBar$armorTop);
        }
    }
    *///?} elif fabric && >=1.21 {
    @Inject(method = "renderPlayerHealth", at = @At("TAIL"))
    private void colorfulArmorBar$endArmorRender(GuiGraphics guiGraphics, CallbackInfo ci) {
        ArmorRenderState.rendered = false;
    }

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void colorfulArmorBar$renderVanillaArmor(GuiGraphics guiGraphics, Player player,
                                                             int healthTop, int healthRows, int rowSpacing,
                                                             int left, CallbackInfo ci) {
        if (!ArmorRenderState.rendered) {
            ArmorBarRenderer.render(guiGraphics, healthTop - (healthRows - 1) * rowSpacing - 10);
        }
        ci.cancel();
    }
    //?}
}
