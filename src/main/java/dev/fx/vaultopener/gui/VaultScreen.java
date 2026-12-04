package dev.fx.vaultopener.gui;

import dev.fx.vaultopener.config.ModConfig;
import dev.fx.vaultopener.opener.AutoOpener;
import dev.fx.vaultopener.opener.KeyFinder;
import dev.fx.vaultopener.util.ItemIndex;
import dev.fx.vaultopener.vault.VaultType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Native Minecraft screen with six sections, shown as tabs. */
public class VaultScreen extends Screen {
    private enum Tab {
        DASHBOARD("Dashboard"), TARGET("Target Item"), VAULTS("Vault Settings"),
        KEYS("Key Settings"), AUTO("Auto Opener"), STATUS("Detection Status");
        final String label;
        Tab(String l) { label = l; }
    }

    private static final int ROWS = 6;
    private static Tab currentTab = Tab.DASHBOARD;
    private static String lastQuery = "";

    private EditBox search;
    private final List<Button> rowButtons = new ArrayList<>();
    private List<ItemIndex.Entry> results = new ArrayList<>();
    private int page;
    private boolean prevP = true;   // P is still held from opening; don't close instantly
    private int left;

    public VaultScreen() { super(Component.literal("FX Smart Vault Auto Opener")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        left = this.width / 2 - 150;
        rowButtons.clear();
        search = null;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            Button b = Button.builder(Component.literal(t.label), btn -> { currentTab = t; rebuildWidgets(); })
                    .bounds(left + (i % 3) * 100, 26 + (i / 3) * 22, 98, 20).build();
            b.active = t != currentTab;
            addRenderableWidget(b);
        }
        ModConfig c = ModConfig.get();
        switch (currentTab) {
            case DASHBOARD -> toggle(left, 190, 300, "Auto Mode", () -> c.autoMode, v -> c.autoMode = v);
            case TARGET -> buildTarget();
            case VAULTS -> {
                toggle(left, 80, 300, "Normal Vaults (Trial Key)", () -> c.normalVaults, v -> c.normalVaults = v);
                toggle(left, 104, 300, "Ominous Vaults (Ominous Trial Key)", () -> c.ominousVaults, v -> c.ominousVaults = v);
            }
            case KEYS -> {
                toggle(left, 150, 300, "Switch hotbar slot to key", () -> c.switchHotbarSlot, v -> c.switchHotbarSlot = v);
                toggle(left, 174, 300, "Restore previous slot after", () -> c.restoreSlot, v -> c.restoreSlot = v);
            }
            case AUTO -> {
                toggle(left, 80, 300, "Auto Mode", () -> c.autoMode, v -> c.autoMode = v);
                stepper(left, 104, "Scan radius (blocks)", () -> c.scanRadius, v -> c.scanRadius = v, 1, 4);
                stepper(left, 128, "Scan interval (ticks)", () -> c.scanIntervalTicks, v -> c.scanIntervalTicks = v, 1, 40);
                stepper(left, 152, "Confirm matches (scans)", () -> c.requiredMatches, v -> c.requiredMatches = v, 1, 10);
                toggle(left, 176, 300, "Debug logging", () -> c.debugLogging, v -> c.debugLogging = v);
            }
            case STATUS -> { }
        }
    }

    private void buildTarget() {
        search = new EditBox(this.font, left, 76, 300, 18, Component.literal("Search items"));
        search.setHint(Component.literal("Search any item by name or id..."));
        search.setMaxLength(64);
        search.setValue(lastQuery);
        search.setResponder(s -> { lastQuery = s; page = 0; refreshResults(); });
        addRenderableWidget(search);

        for (int i = 0; i < ROWS; i++) {
            final int row = i;
            Button b = Button.builder(Component.literal(""), btn -> {
                int idx = page * ROWS + row;
                if (idx < results.size()) {
                    ModConfig.get().targetItem = results.get(idx).id();
                    ModConfig.save();
                    AutoOpener.resetState();
                }
            }).bounds(left + 20, 98 + i * 20, 280, 18).build();
            rowButtons.add(addRenderableWidget(b));
        }
        addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> { if (page > 0) { page--; refreshRows(); } })
                .bounds(left, 98 + ROWS * 20 + 2, 80, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Next >"), b -> {
            if ((page + 1) * ROWS < results.size()) { page++; refreshRows(); }
        }).bounds(left + 220, 98 + ROWS * 20 + 2, 80, 18).build());
        refreshResults();
    }

    private void refreshResults() { results = ItemIndex.search(lastQuery); refreshRows(); }

    private void refreshRows() {
        for (int i = 0; i < rowButtons.size(); i++) {
            Button b = rowButtons.get(i);
            int idx = page * ROWS + i;
            if (idx < results.size()) {
                ItemIndex.Entry e = results.get(idx);
                String t = e.name() + "  (" + e.id() + ")";
                if (t.length() > 46) t = t.substring(0, 45) + "...";
                b.setMessage(Component.literal(t));
                b.visible = true;
            } else {
                b.visible = false;
            }
        }
    }

    private void toggle(int x, int y, int w, String label, BooleanSupplier get, Consumer<Boolean> set) {
        addRenderableWidget(Button.builder(onOff(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            ModConfig.save();
            b.setMessage(onOff(label, get.getAsBoolean()));
        }).bounds(x, y, w, 20).build());
    }

    private static Component onOff(String label, boolean on) {
        return Component.literal(label + ": " + (on ? "ON" : "OFF"));
    }

    private void stepper(int x, int y, String label, IntSupplier get, IntConsumer set, int min, int max) {
        Button[] mid = new Button[1];
        addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            set.accept(Math.max(min, get.getAsInt() - 1)); ModConfig.save();
            mid[0].setMessage(Component.literal(label + ": " + get.getAsInt()));
        }).bounds(x, y, 20, 20).build());
        mid[0] = addRenderableWidget(Button.builder(Component.literal(label + ": " + get.getAsInt()), b -> { })
                .bounds(x + 22, y, 256, 20).build());
        mid[0].active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            set.accept(Math.min(max, get.getAsInt() + 1)); ModConfig.save();
            mid[0].setMessage(Component.literal(label + ": " + get.getAsInt()));
        }).bounds(x + 280, y, 20, 20).build());
    }

    /** Called every client tick: lets the same key (P) close the screen. */
    public void pollCloseKey() {
        boolean down = GLFW.glfwGetKey(GLFW.glfwGetCurrentContext(), GLFW.GLFW_KEY_P) == GLFW.GLFW_PRESS;
        boolean typing = search != null && search.isFocused();
        if (down && !prevP && !typing) { onClose(); return; }
        prevP = down;
    }

    private void line(GuiGraphicsExtractor g, String s, int y, int color) {
        g.text(this.font, Component.literal(s), left, y, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ModConfig c = ModConfig.get();
        AutoOpener.Snapshot s = AutoOpener.snapshot();
        Minecraft mc = Minecraft.getInstance();
        final int W = 0xFFFFFFFF, G = 0xFFAAAAAA, GREEN = 0xFF55FF55, RED = 0xFFFF5555, GOLD = 0xFFFFAA00;

        g.text(this.font, Component.literal("FX Smart Vault Auto Opener"), left + 20, 9, W);
        ItemStack target = itemOf(c.targetItem);
        if (!target.isEmpty()) g.item(target, left, 5);

        switch (currentTab) {
            case DASHBOARD -> {
                line(g, "Selected Target Item: " + ItemIndex.nameOf(c.targetItem), 80, W);
                line(g, "Nearby Vault Type: " + s.vaultType(), 96, W);
                line(g, "Current Loot Preview: " + s.preview(), 112, W);
                line(g, "Required Key: " + s.requiredKey(), 128, W);
                line(g, "Auto Mode Status: " + (c.autoMode ? "ON" : "OFF"), 144, c.autoMode ? GREEN : RED);
                line(g, "Detection Status: " + s.detection(), 160, s.scanning() ? GOLD : G);
                if (!target.isEmpty()) g.item(target, left + 270, 76);
                if (!s.previewStack().isEmpty()) g.item(s.previewStack(), left + 270, 108);
            }
            case TARGET -> {
                for (int i = 0; i < rowButtons.size(); i++) {
                    int idx = page * ROWS + i;
                    if (idx < results.size()) g.item(results.get(idx).item().getDefaultInstance(), left + 2, 98 + i * 20 + 1);
                }
                int pages = Math.max(1, (results.size() + ROWS - 1) / ROWS);
                g.text(this.font, Component.literal((page + 1) + " / " + pages), left + 138, 98 + ROWS * 20 + 7, G);
                line(g, "Target: " + ItemIndex.nameOf(c.targetItem), 98 + ROWS * 20 + 24, GOLD);
                line(g, "Click an item to select it. Takes effect immediately.", 98 + ROWS * 20 + 36, G);
            }
            case VAULTS -> {
                line(g, "Choose which Vault types may be opened.", 134, G);
                line(g, "Normal and Ominous Vaults are detected separately", 148, G);
                line(g, "from the block state - they are never mixed up.", 160, G);
            }
            case KEYS -> {
                line(g, VaultType.NORMAL.keyName + " (Normal Vaults)", 80, W);
                line(g, VaultType.OMINOUS.keyName + " (Ominous Vaults)", 108, W);
                if (mc.player != null) {
                    line(g, "  hotbar: " + KeyFinder.hotbarCount(mc.player, VaultType.NORMAL.key())
                            + "   inventory: " + KeyFinder.inventoryCount(mc.player, VaultType.NORMAL.key()), 92, G);
                    line(g, "  hotbar: " + KeyFinder.hotbarCount(mc.player, VaultType.OMINOUS.key())
                            + "   inventory: " + KeyFinder.inventoryCount(mc.player, VaultType.OMINOUS.key()), 120, G);
                }
                line(g, "Keys must be in the hotbar. Nothing is ever moved.", 136, G);
            }
            case AUTO -> line(g, "Scan radius is capped at 4 (vanilla reach is 4.5).", 202, G);
            case STATUS -> {
                line(g, "Status: " + s.detection(), 80, s.scanning() ? GOLD : G);
                line(g, "Nearest vault: " + s.vaultType() + "   preview: " + s.preview(), 96, W);
                line(g, "Recent actions:", 116, G);
                List<String> log = AutoOpener.recentLog();
                for (int i = 0; i < log.size() && i < 8; i++) {
                    String t = log.get(log.size() - 1 - i);
                    if (t.length() > 58) t = t.substring(0, 57) + "...";
                    line(g, t, 130 + i * 11, W);
                }
            }
        }
    }

    private static ItemStack itemOf(String id) {
        var it = ItemIndex.find(id);
        return it == null ? ItemStack.EMPTY : it.getDefaultInstance();
    }
}
