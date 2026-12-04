package dev.fx.vaultopener.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.fx.vaultopener.FxVaultClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent settings, stored as JSON in the Fabric config directory. */
public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance = new ModConfig();

    public String targetItem = "";          // registry id, e.g. "minecraft:diamond"
    public boolean autoMode = false;        // OFF by default for safety
    public boolean normalVaults = true;
    public boolean ominousVaults = true;
    public int scanRadius = 4;              // blocks (vanilla reach is 4.5)
    public int scanIntervalTicks = 5;
    public int requiredMatches = 1;         // consecutive scans the preview must match
    public boolean switchHotbarSlot = true; // select the key's hotbar slot (never moves items)
    public boolean restoreSlot = true;      // go back to the previous hotbar slot afterwards
    public boolean debugLogging = true;

    public static ModConfig get() { return instance; }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("fx_smart_vault_auto_opener.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                ModConfig c = GSON.fromJson(Files.readString(f), ModConfig.class);
                if (c != null) instance = c;
            }
        } catch (Exception e) {
            FxVaultClient.LOGGER.error("Could not read config, using defaults", e);
        }
        save();
    }

    public static void save() {
        try {
            instance.clamp();
            Files.writeString(file(), GSON.toJson(instance));
        } catch (Exception e) {
            FxVaultClient.LOGGER.error("Could not save config", e);
        }
    }

    private void clamp() {
        if (targetItem == null) targetItem = "";
        scanRadius = Math.max(1, Math.min(4, scanRadius));
        scanIntervalTicks = Math.max(1, Math.min(40, scanIntervalTicks));
        requiredMatches = Math.max(1, Math.min(10, requiredMatches));
    }
}
