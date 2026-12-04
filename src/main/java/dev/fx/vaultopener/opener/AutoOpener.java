package dev.fx.vaultopener.opener;

import dev.fx.vaultopener.FxVaultClient;
import dev.fx.vaultopener.config.ModConfig;
import dev.fx.vaultopener.util.ItemIndex;
import dev.fx.vaultopener.vault.VaultInfo;
import dev.fx.vaultopener.vault.VaultReader;
import dev.fx.vaultopener.vault.VaultScanner;
import dev.fx.vaultopener.vault.VaultType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Core loop. A key is only used when ALL hold:
 *  vault readable + ACTIVE + type enabled, preview non-empty and equal to the target item (re-read right
 *  before use), the matching key (and only that key) is in the hotbar, vault not already used this cycle,
 *  global cooldown elapsed, vault within reach.
 */
public final class AutoOpener {
    public record Snapshot(String vaultType, String preview, ItemStack previewStack, String requiredKey,
                           String detection, boolean scanning) {
        static Snapshot idle(String d) { return new Snapshot("None", "None", ItemStack.EMPTY, "None", d, false); }
    }

    private static final double REACH = 4.5;
    private static final int COOLDOWN_TICKS = 10;

    private static volatile Snapshot snapshot = Snapshot.idle("Not in a world");
    private static final Map<BlockPos, Long> used = new HashMap<>();
    private static final Map<BlockPos, Integer> streak = new HashMap<>();
    private static final ArrayDeque<String> log = new ArrayDeque<>();
    private static long tickCount, lastUseTick = -1000, restoreAt;
    private static int restoreSlot = -1;
    private static String lastDebug = "";

    private AutoOpener() {}

    public static Snapshot snapshot() { return snapshot; }
    public static synchronized List<String> recentLog() { return new ArrayList<>(log); }

    public static void resetState() { used.clear(); streak.clear(); }

    private static synchronized void event(String s) {
        log.addLast(s);
        while (log.size() > 8) log.removeFirst();
        FxVaultClient.LOGGER.info(s);
    }

    private static void debug(String s) {
        if (ModConfig.get().debugLogging && !s.equals(lastDebug)) { lastDebug = s; FxVaultClient.LOGGER.info("[debug] {}", s); }
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Level level = mc.level;
        if (p == null || level == null || mc.gameMode == null) {
            if (!used.isEmpty() || !streak.isEmpty()) resetState();
            snapshot = Snapshot.idle("Not in a world");
            return;
        }
        tickCount++;
        Inventory inv = p.getInventory();
        if (restoreSlot >= 0 && tickCount >= restoreAt) {
            if (inv.getSelectedSlot() != restoreSlot) inv.setSelectedSlot(restoreSlot);
            restoreSlot = -1;
        }

        ModConfig cfg = ModConfig.get();
        if (tickCount % Math.max(1, cfg.scanIntervalTicks) != 0) return;

        Item target = ItemIndex.find(cfg.targetItem);
        double ex = p.getX(), ey = p.getEyeY(), ez = p.getZ();
        int radius = Math.max(1, Math.min(4, cfg.scanRadius));
        List<VaultInfo> vaults = VaultScanner.scan(level, ex, ey, ez, radius);

        if (vaults.isEmpty()) {
            snapshot = new Snapshot("None", "None", ItemStack.EMPTY, "None",
                    target == null ? "Waiting: no target item selected" : "Scanning: no Vault in range", true);
            return;
        }

        boolean screenOk = mc.screen == null || mc.screen instanceof dev.fx.vaultopener.gui.VaultScreen;
        String note = null;

        for (VaultInfo v : vaults) {
            BlockPos pos = v.pos();
            if (!v.active()) { used.remove(pos); streak.remove(pos); continue; }
            if (!enabled(cfg, v.type())) continue;

            boolean match = target != null && v.hasPreview() && v.preview().is(target);
            if (!match) { streak.remove(pos); continue; }

            int s = streak.merge(pos, 1, Integer::sum);
            if (used.containsKey(pos)) { if (note == null) note = "Match found - already used this Vault"; continue; }
            if (!cfg.autoMode) { if (note == null) note = "Match found - Auto Mode is OFF"; continue; }
            if (!screenOk) { if (note == null) note = "Match found - another screen is open"; continue; }
            if (s < cfg.requiredMatches) { if (note == null) note = "Match seen (" + s + "/" + cfg.requiredMatches + ") - confirming"; continue; }
            if (tickCount - lastUseTick < COOLDOWN_TICKS) continue;

            Item key = v.type().key();
            int slot = KeyFinder.hotbarSlot(p, key);
            if (slot < 0) {
                int inInv = KeyFinder.inventoryCount(p, key);
                if (note == null) note = "Match found - no " + v.type().keyName + " in hotbar" + (inInv > 0 ? " (move it there)" : "");
                debug("match but missing key " + v.type().keyName);
                continue;
            }
            if (slot != inv.getSelectedSlot() && !cfg.switchHotbarSlot) {
                if (note == null) note = "Match found - hold the " + v.type().keyName;
                continue;
            }

            // Re-read immediately before acting: the preview may have cycled since the scan.
            VaultInfo fresh = VaultReader.read(level, pos).orElse(null);
            if (fresh == null || !fresh.active() || fresh.type() != v.type() || !fresh.hasPreview() || !fresh.preview().is(target)) {
                streak.remove(pos);
                debug("preview changed before use at " + pos + ", aborted");
                continue;
            }

            interact(mc, p, v, slot, cfg);
            event("Used " + v.type().keyName + " on " + v.type().label + " at " + pos.toShortString()
                    + " (preview: " + ItemIndex.nameOf(cfg.targetItem) + ")");
            note = "Opened " + v.type().label + " - target was shown";
            break;
        }

        VaultInfo near = vaults.get(0);
        String previewName = near.hasPreview() ? near.preview().getHoverName().getString() : "Unavailable";
        String det = note != null ? note
                : target == null ? "Waiting: no target item selected"
                : !near.active() ? "Waiting: Vault is " + near.stateName().toLowerCase(Locale.ROOT)
                : !near.hasPreview() ? "Waiting: preview not readable (no action)"
                : "Scanning: preview is not the target";
        debug("nearest " + near.type() + " " + near.pos().toShortString() + " preview=" + previewName + " -> " + det);
        snapshot = new Snapshot(near.type().label, previewName, near.preview() == null ? ItemStack.EMPTY : near.preview().copy(),
                near.type().keyName, det, true);
    }

    private static boolean enabled(ModConfig c, VaultType t) {
        return t == VaultType.NORMAL ? c.normalVaults : c.ominousVaults;
    }

    private static void interact(Minecraft mc, LocalPlayer p, VaultInfo v, int slot, ModConfig cfg) {
        Inventory inv = p.getInventory();
        int prev = inv.getSelectedSlot();
        if (slot != prev) {
            inv.setSelectedSlot(slot);
            if (cfg.restoreSlot) { restoreSlot = prev; restoreAt = tickCount + 4; }
        }
        BlockPos pos = v.pos();
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        Direction face = Direction.getApproximateNearest(p.getX() - cx, p.getEyeY() - cy, p.getZ() - cz);
        Vec3 hit = new Vec3(cx + face.getStepX() * 0.5, cy + face.getStepY() * 0.5, cz + face.getStepZ() * 0.5);
        BlockHitResult bhr = new BlockHitResult(hit, face, pos, false);
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, bhr);   // the normal player interaction
        p.swing(InteractionHand.MAIN_HAND);
        used.put(pos, tickCount);
        lastUseTick = tickCount;
    }
}
