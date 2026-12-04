package dev.fx.vaultopener.util;

import dev.fx.vaultopener.FxVaultClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

public final class ScreenHelper {
    private ScreenHelper() {}

    /** Minecraft.setScreen was renamed setScreenAndShow in 26.2; try the new name first. */
    public static void open(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        for (String name : new String[]{"setScreenAndShow", "setScreen"}) {
            try {
                Method m = Minecraft.class.getMethod(name, Screen.class);
                m.invoke(mc, screen);
                return;
            } catch (NoSuchMethodException ignored) {
            } catch (Exception e) {
                FxVaultClient.LOGGER.error("Failed to open screen via {}", name, e);
                return;
            }
        }
        FxVaultClient.LOGGER.error("No Minecraft method found to open a screen.");
    }
}
