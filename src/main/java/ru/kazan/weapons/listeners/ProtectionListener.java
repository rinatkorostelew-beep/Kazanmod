package ru.kazan.weapons.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import ru.kazan.weapons.KazanWeapons;

/** Запрет использовать предметы плагина как ингредиенты (патроны — это железные самородки). */
public final class ProtectionListener implements Listener {
    private final KazanWeapons plugin;

    public ProtectionListener(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        for (ItemStack s : e.getInventory().getMatrix()) {
            if (s != null && plugin.items().isKw(s)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }
}
