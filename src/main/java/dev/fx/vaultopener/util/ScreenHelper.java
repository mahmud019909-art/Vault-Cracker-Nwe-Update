package dev.fx.vaultopener.util;

import dev.fx.vaultopener.FxVaultClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

public final class ScreenHelper {
    private ScreenHelper() {}

    /**
     * Since 26.2 the screen lives on Minecraft#gui (setScreen was also renamed setScreenAndShow in some builds).
     * Try the Gui object first, then Minecraft itself, with both method names.
     */
    public static void open(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        Object[] owners = {mc.gui, mc};
        for (Object owner : owners) {
            if (owner == null) continue;
            for (String name : new String[]{"setScreenAndShow", "setScreen"}) {
                try {
                    Method m = owner.getClass().getMethod(name, Screen.class);
                    m.invoke(owner, screen);
                    return;
                } catch (NoSuchMethodException ignored) {
                } catch (Exception e) {
                    FxVaultClient.LOGGER.error("Failed to open screen via {}.{}", owner.getClass().getSimpleName(), name, e);
                    return;
                }
            }
        }
        FxVaultClient.LOGGER.error("No method found to open a screen.");
    }
}
