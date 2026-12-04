package dev.fx.vaultopener.opener;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Read-only inventory lookups. Never moves, drops or modifies items. */
public final class KeyFinder {
    private KeyFinder() {}

    /** Hotbar slot (0-8) holding exactly this key item, or -1. Prefers the currently selected slot. */
    public static int hotbarSlot(Player p, Item key) {
        Inventory inv = p.getInventory();
        int sel = inv.getSelectedSlot();
        if (has(inv.getItem(sel), key)) return sel;
        for (int i = 0; i < 9; i++) if (has(inv.getItem(i), key)) return i;
        return -1;
    }

    public static int hotbarCount(Player p, Item key) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < 9; i++) { ItemStack s = inv.getItem(i); if (has(s, key)) n += s.getCount(); }
        return n;
    }

    public static int inventoryCount(Player p, Item key) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) { ItemStack s = inv.getItem(i); if (has(s, key)) n += s.getCount(); }
        return n;
    }

    private static boolean has(ItemStack s, Item key) { return !s.isEmpty() && s.is(key); }
}
