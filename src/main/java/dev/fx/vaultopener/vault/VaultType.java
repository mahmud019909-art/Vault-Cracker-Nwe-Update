package dev.fx.vaultopener.vault;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum VaultType {
    NORMAL("Normal Vault", "Trial Key"),
    OMINOUS("Ominous Vault", "Ominous Trial Key");

    public final String label;
    public final String keyName;

    VaultType(String label, String keyName) {
        this.label = label;
        this.keyName = keyName;
    }

    /** The only key item that may ever be used on this vault type. */
    public Item key() {
        return this == NORMAL ? Items.TRIAL_KEY : Items.OMINOUS_TRIAL_KEY;
    }
}
