# FX Smart Vault Auto Opener (Fabric, Minecraft 26.3)

Client-side mod. It uses a Vault key **only** when the item you picked is shown in that Vault's loot preview.

## Build
Requirements: **JDK 25**, internet access for Gradle (first build downloads Minecraft, Loom, Fabric API).

1. Install Gradle 9.6+ (or copy `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` from the official Fabric example mod).
2. In this folder run `gradle wrapper` (skip if you copied the wrapper), then `./gradlew build` (Windows: `gradlew build`).
3. The jar is `build/libs/fx-smart-vault-auto-opener-1.0.0.jar` (ignore the `-sources` jar).

Versions are in `gradle.properties` (Loader 0.19.5, Loom 1.17-SNAPSHOT, Fabric API 0.165.0+26.3). If something
doesn't resolve, take current values from https://fabricmc.net/develop/.

## Install
Put the jar and **Fabric API** into `.minecraft/mods` with Fabric Loader 0.19.5+ on Minecraft 26.3 (Java 25).

## Use
- **P** opens the GUI (rebindable in Controls). P closes it again unless the search box is focused (Esc always works).
- Pick a target item in *Target Item*, turn **Auto Mode** ON (it is OFF by default), stand within 4 blocks of a Vault
  with the matching key in your hotbar.
- Settings are saved to `config/fx_smart_vault_auto_opener.json`; changing the target needs no restart.

## How detection works
- **Vault type**: the Vault block state's `ominous` property. If it can't be read, the Vault is ignored.
- **Loot preview**: not a block state. It is the `displayItem` in the Vault block entity's synced shared data,
  which the server sends to clients. It is read through reflection; if unreadable, the mod does nothing.
- **Interaction**: `MultiPlayerGameMode.useItemOn` with the key in the main hand, exactly like a right-click.
  The preview is re-read right before the click. Each Vault is used once until it leaves the ACTIVE state.

## Limitations
- The preview cycles on the server. A match seen on the client can change before the server handles the click
  (ping dependent). Raise "Confirm matches" to reduce this; it cannot be made airtight.
- Matching is by item type only (enchantments/components are not compared).
- The key must be in the hotbar (the mod never moves inventory items). It can switch the selected slot and restore it.
- Many multiplayer servers ban automation mods. Use only where allowed.
- Built against 26.3 names from Fabric docs and community ports, but **not compiled or run by the author**. See
  "Likely fix points" if the build errors.

## Likely fix points if compilation fails
- `GuiGraphicsExtractor` methods `text(...)` / `item(...)` and `Screen.extractRenderState` (VaultScreen.java)
- `KeyMapping.Category.register`, `KeyMappingHelper` (FxVaultClient.java)
- `Inventory.getSelectedSlot/setSelectedSlot`, `MultiPlayerGameMode.useItemOn` signature (AutoOpener.java)
