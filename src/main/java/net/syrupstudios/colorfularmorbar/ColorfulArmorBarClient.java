package net.syrupstudios.colorfularmorbar;

import net.syrupstudios.syruplibrary.api.client.SyrupClient;
import net.syrupstudios.syruplibrary.api.client.SyrupClientEvents;
import net.syrupstudios.syruplibrary.api.client.SyrupClientPlugin;
import net.syrupstudios.syruplibrary.api.client.SyrupHud;

public final class ColorfulArmorBarClient implements SyrupClientPlugin {
    @Override
    public void onInitializeClient() {
        ColorfulArmorBar.initialize();
        if (!SyrupClient.isSupported()) {
            ColorfulArmorBar.LOGGER.warn("The installed Syrup Library build has no client support. Colorful Armor Bar is inactive.");
            return;
        }
        SyrupClientEvents.RESOURCE_RELOAD.register(ArmorBarRegistry::clearCache);
        SyrupHud.replaceArmorBar(ColorfulArmorBar.MOD_ID, ArmorBarRenderer::render);
    }
}
