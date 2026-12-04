package dev.fx.vaultopener.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.*;

/** Searchable index of every registered item (vanilla and modded). */
public final class ItemIndex {
    public record Entry(String id, Item item, String name, String lower) {}

    private static List<Entry> entries;
    private static Map<String, Entry> byId;

    private ItemIndex() {}

    private static synchronized void init() {
        if (entries != null) return;
        List<Entry> l = new ArrayList<>();
        Map<String, Entry> m = new HashMap<>();
        for (Item it : BuiltInRegistries.ITEM) {
            if (it == Items.AIR) continue;
            String id = BuiltInRegistries.ITEM.getKey(it).toString();
            String name = it.getDefaultInstance().getHoverName().getString();
            Entry e = new Entry(id, it, name, name.toLowerCase(Locale.ROOT));
            l.add(e);
            m.put(id, e);
        }
        l.sort(Comparator.comparing(Entry::lower));
        entries = l;
        byId = m;
    }

    public static Item find(String id) {
        if (id == null || id.isEmpty()) return null;
        init();
        Entry e = byId.get(id);
        return e == null ? null : e.item();
    }

    public static String nameOf(String id) {
        if (id == null || id.isEmpty()) return "None";
        init();
        Entry e = byId.get(id);
        return e == null ? id + " (unknown)" : e.name();
    }

    public static List<Entry> search(String query) {
        init();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return entries;
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries) if (e.lower().contains(q) || e.id().contains(q)) out.add(e);
        return out;
    }
}
