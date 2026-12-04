package dev.fx.vaultopener.vault;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class VaultScanner {
    private VaultScanner() {}

    /** All readable vaults within radius of the eye position, nearest first. */
    public static List<VaultInfo> scan(Level level, double ex, double ey, double ez, int radius) {
        List<VaultInfo> out = new ArrayList<>();
        int cx = (int) Math.floor(ex), cy = (int) Math.floor(ey), cz = (int) Math.floor(ez);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        double r2 = (double) radius * radius;
        for (int x = cx - radius; x <= cx + radius; x++)
            for (int y = cy - radius; y <= cy + radius; y++)
                for (int z = cz - radius; z <= cz + radius; z++) {
                    m.set(x, y, z);
                    if (!level.getBlockState(m).is(Blocks.VAULT)) continue;
                    double dx = x + 0.5 - ex, dy = y + 0.5 - ey, dz = z + 0.5 - ez;
                    double d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > r2) continue;
                    VaultReader.read(level, m.immutable()).ifPresent(v ->
                            out.add(new VaultInfo(v.pos(), v.type(), v.active(), v.stateName(), v.preview(), d2)));
                }
        out.sort(Comparator.comparingDouble(VaultInfo::distSq));
        return out;
    }
}
