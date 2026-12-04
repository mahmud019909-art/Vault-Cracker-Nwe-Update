package dev.fx.vaultopener.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

public record VaultInfo(BlockPos pos, VaultType type, boolean active, String stateName,
                        ItemStack preview, double distSq) {
    public boolean hasPreview() { return preview != null && !preview.isEmpty(); }
}
