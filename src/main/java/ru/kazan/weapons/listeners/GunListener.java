package ru.kazan.weapons.listeners;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.items.ItemService;
import ru.kazan.weapons.items.WeaponDef;

/** ПКМ — выстрел, F — перезарядка. */
public final class GunListener implements Listener {
    private final KazanWeapons plugin;

    public GunListener(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.useItemInHand() == Event.Result.DENY) return;
        Player p = e.getPlayer();
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held.getType() != ItemService.GUN_BASE) return;

        Block clicked = e.getClickedBlock();
        if (clicked != null && !p.isSneaking() && clicked.getType().isInteractable()) return;

        if (plugin.items().weapon(held) == null) return;
        plugin.guns().onTrigger(p);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held.getType() != ItemService.GUN_BASE) return;
        WeaponDef def = plugin.items().weapon(held);
        if (def == null || !def.isGun()) return;
        e.setCancelled(true);
        plugin.guns().requestReload(p);
    }
}
