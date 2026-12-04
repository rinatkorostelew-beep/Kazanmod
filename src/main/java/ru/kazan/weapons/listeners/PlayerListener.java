package ru.kazan.weapons.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.utils.Time;

import java.util.UUID;

/** Состояние игрока: смена слота, выброс, выход, смерть. */
public final class PlayerListener implements Listener {
    private final KazanWeapons plugin;

    public PlayerListener(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        plugin.guns().cancelReload(p, true);
        ItemStack next = p.getInventory().getItem(e.getNewSlot());
        if (next != null) plugin.hud().show(p, next, Time.nowMs());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        plugin.guns().cancelReload(e.getPlayer(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cleanup(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        cleanup(e.getEntity().getUniqueId());
    }

    private void cleanup(UUID id) {
        plugin.guns().cleanup(id);
        plugin.combat().cleanup(id);
    }
}
