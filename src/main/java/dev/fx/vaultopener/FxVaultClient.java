package dev.fx.vaultopener;

import com.mojang.blaze3d.platform.InputConstants;
import dev.fx.vaultopener.config.ModConfig;
import dev.fx.vaultopener.gui.VaultScreen;
import dev.fx.vaultopener.opener.AutoOpener;
import dev.fx.vaultopener.util.ScreenHelper;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FxVaultClient implements ClientModInitializer {
    public static final String MOD_ID = "fxsmartvault";
    public static final Logger LOGGER = LoggerFactory.getLogger("FXSmartVault");
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        ModConfig.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.fxsmartvault.open_gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, category));
        ClientTickEvents.END_CLIENT_TICK.register(FxVaultClient::onTick);
        LOGGER.info("FX Smart Vault Auto Opener loaded (default key: P)");
    }

    private static void onTick(Minecraft mc) {
        // consumeClick only fires while no screen is open, so this opens the GUI...
        while (openKey.consumeClick()) {
            if (mc.screen == null && mc.player != null) ScreenHelper.open(new VaultScreen());
        }
        // ...and this lets the same key close it again.
        if (mc.screen instanceof VaultScreen vs) vs.pollCloseKey();
        AutoOpener.tick(mc);
    }
}
