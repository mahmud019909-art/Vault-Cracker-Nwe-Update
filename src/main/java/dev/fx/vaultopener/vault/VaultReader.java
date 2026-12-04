package dev.fx.vaultopener.vault;

import dev.fx.vaultopener.FxVaultClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Reads one Vault: type (block state "ominous"), state ("vault_state") and the visible loot preview.
 *
 * Preview source: the Vault block entity's synced "shared data" (display item). The server sends it to
 * clients in the block entity update packet; the vault's item-display renderer draws from the same data.
 * It is NOT a block state property. Access goes through reflection so a visibility/rename change in a
 * Minecraft version degrades to "preview unavailable" (no interaction) instead of a crash.
 */
public final class VaultReader {
    private static Method sharedMethod;
    private static Field sharedField;
    private static Method stackMethod;
    private static Field stackField;
    private static boolean warned;

    private VaultReader() {}

    public static Optional<VaultInfo> read(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!st.is(Blocks.VAULT)) return Optional.empty();

        Boolean ominous = null;
        String stateName = null;
        for (Property<?> p : st.getProperties()) {
            Object v = st.getValue(p);
            if (p.getName().equals("ominous") && v instanceof Boolean b) ominous = b;
            else if (p.getName().equals("vault_state") && v instanceof Enum<?> e) stateName = e.name();
        }
        if (ominous == null || stateName == null) {
            if (!warned) { warned = true; FxVaultClient.LOGGER.warn("Vault block state has no readable 'ominous'/'vault_state' property; ignoring vaults."); }
            return Optional.empty(); // cannot tell Normal from Ominous -> never act
        }
        VaultType type = ominous ? VaultType.OMINOUS : VaultType.NORMAL;
        ItemStack preview = readPreview(level.getBlockEntity(pos));
        return Optional.of(new VaultInfo(pos.immutable(), type, "ACTIVE".equalsIgnoreCase(stateName), stateName, preview, 0));
    }

    private static ItemStack readPreview(BlockEntity be) {
        if (be == null || !be.getClass().getSimpleName().equals("VaultBlockEntity")) return ItemStack.EMPTY;
        try {
            Object shared = sharedData(be);
            if (shared == null) return ItemStack.EMPTY;
            Object s = displayStack(shared);
            return s instanceof ItemStack is ? is : ItemStack.EMPTY;
        } catch (Throwable t) {
            if (!warned) { warned = true; FxVaultClient.LOGGER.warn("Could not read Vault preview: {}", t.toString()); }
            return ItemStack.EMPTY;
        }
    }

    private static Object sharedData(Object be) throws Exception {
        if (sharedMethod == null && sharedField == null) {
            for (Class<?> c = be.getClass(); c != null && sharedMethod == null && sharedField == null; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals("getSharedData") && m.getParameterCount() == 0) { m.setAccessible(true); sharedMethod = m; break; }
                }
                if (sharedMethod != null) break;
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType().getSimpleName().equals("VaultSharedData")) { f.setAccessible(true); sharedField = f; break; }
                }
            }
        }
        if (sharedMethod != null) return sharedMethod.invoke(be);
        if (sharedField != null) return sharedField.get(be);
        return null;
    }

    private static Object displayStack(Object shared) throws Exception {
        if (stackMethod == null && stackField == null) {
            Class<?> c = shared.getClass();
            for (Method m : c.getDeclaredMethods()) {
                if (m.getParameterCount() == 0 && m.getReturnType() == ItemStack.class) {
                    if (stackMethod == null || m.getName().equals("getDisplayItem")) { m.setAccessible(true); stackMethod = m; }
                }
            }
            if (stackMethod == null) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() == ItemStack.class) { f.setAccessible(true); stackField = f; break; }
                }
            }
        }
        if (stackMethod != null) return stackMethod.invoke(shared);
        if (stackField != null) return stackField.get(shared);
        return null;
    }
}
