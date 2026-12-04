package ru.kazan.weapons.items;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

public final class ItemKeys {
    public final NamespacedKey id;
    public final NamespacedKey uid;
    public final NamespacedKey sig;
    public final NamespacedKey mag;

    public ItemKeys(Plugin plugin) {
        this.id = new NamespacedKey(plugin, "kw_id");
        this.uid = new NamespacedKey(plugin, "kw_uid");
        this.sig = new NamespacedKey(plugin, "kw_sig");
        this.mag = new NamespacedKey(plugin, "kw_mag");
    }
}
