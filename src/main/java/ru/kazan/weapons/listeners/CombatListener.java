package ru.kazan.weapons.listeners;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.items.ItemService;
import ru.kazan.weapons.items.WeaponDef;

/** Удары оружием ближнего боя и защита от «ванильного» урона оружием плагина. */
public final class CombatListener implements Listener {
    private final KazanWeapons plugin;

    public CombatListener(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    private static boolean maybeWeapon(ItemStack item) {
        return item != null && (item.getType() == ItemService.MELEE_BASE || item.getType() == ItemService.GUN_BASE);
    }

    /** Весь удар обрабатывается плагином: ванильная атака отменяется. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPreAttack(PrePlayerAttackEntityEvent e) {
        Player p = e.getPlayer();
        ItemStack held = p.getInventory().getItemInMainHand();
        if (!maybeWeapon(held)) return;
        WeaponDef def = plugin.items().weapon(held);
        if (def == null) return;
        e.setCancelled(true);
        if (def.isGun()) return;
        if (!(e.getAttacked() instanceof LivingEntity target) || target instanceof ArmorStand) return;
        plugin.combat().meleeAttack(p, target, def, held);
    }

    /** Страховка: любой ванильный удар оружием плагина (минуя наш обработчик) отменяется. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamageGuard(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(e.getDamager() instanceof Player p)) return;
        if (plugin.combat().isInternal()) return;
        ItemStack held = p.getInventory().getItemInMainHand();
        if (!maybeWeapon(held)) return;
        if (plugin.items().weapon(held) != null) e.setCancelled(true);
    }

    /** Ванильный износ не должен «дублировать» износ плагина. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemDamage(PlayerItemDamageEvent e) {
        if (maybeWeapon(e.getItem()) && plugin.items().weapon(e.getItem()) != null) e.setCancelled(true);
    }

    /** Удар «в воздух» оружием с дальностью больше ванильной (катана). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSwing(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_AIR || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held.getType() != ItemService.MELEE_BASE) return;
        WeaponDef def = plugin.items().weapon(held);
        if (def == null || def.isGun() || def.reach <= 3.0) return;
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(),
                def.reach + 0.3, 0.2, ent -> isTarget(p, ent));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity target)) return;
        plugin.combat().meleeAttack(p, target, def, held);
    }

    private static boolean isTarget(Player p, Entity ent) {
        return ent != p && ent instanceof LivingEntity && !(ent instanceof ArmorStand) && ent.isValid();
    }
}
