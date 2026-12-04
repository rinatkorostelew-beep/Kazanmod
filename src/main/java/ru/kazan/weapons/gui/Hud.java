package ru.kazan.weapons.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.guns.GunService;
import ru.kazan.weapons.items.ItemService;
import ru.kazan.weapons.items.WeaponDef;
import ru.kazan.weapons.utils.MathUtil;
import ru.kazan.weapons.utils.Text;

/** Панель в action bar: оружие, патроны, прогресс перезарядки. */
public final class Hud {
    private final KazanWeapons plugin;

    public Hud(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    /** Периодическое обновление — только для тех, у кого в руке оружие-пушка. */
    public void update(Player p, long now) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (held.getType() != ItemService.GUN_BASE) return;
        WeaponDef def = plugin.items().weapon(held);
        if (def == null || !def.isGun()) return;
        renderGun(p, held, def, now);
    }

    /** Разовый показ при смене слота. */
    public void show(Player p, ItemStack held, long now) {
        if (held == null || held.getType() == Material.AIR) return;
        WeaponDef def = plugin.items().weapon(held);
        if (def == null) return;
        if (def.isGun()) {
            renderGun(p, held, def, now);
        } else {
            Component c = plugin.messages().component("hud.melee",
                    Placeholder.component("name", plugin.items().name(def)),
                    Placeholder.unparsed("dur", Integer.toString(plugin.items().durabilityLeft(held))),
                    Placeholder.unparsed("maxdur", Integer.toString(plugin.items().maxDurability(held))));
            p.sendActionBar(c);
        }
    }

    private void renderGun(Player p, ItemStack held, WeaponDef def, long now) {
        int mag = plugin.items().magazine(held);
        int reserve = plugin.ammo().count(p, def.ammoType);
        Component name = plugin.items().name(def);
        GunService.Reload r = plugin.guns().reloadOf(p);
        Component c;
        if (r != null) {
            long total = Math.max(1L, r.endMs() - r.startMs());
            double ratio = MathUtil.clamp((double) (now - r.startMs()) / (double) total, 0, 1);
            double left = Math.max(0, (r.endMs() - now) / 1000.0);
            c = plugin.messages().component("hud.reload",
                    Placeholder.component("name", name),
                    Placeholder.parsed("bar", Text.bar(ratio, 10)),
                    Placeholder.unparsed("left", Text.num1(left)));
        } else {
            c = plugin.messages().component(mag <= 0 ? "hud.gun-empty" : "hud.gun",
                    Placeholder.component("name", name),
                    Placeholder.unparsed("mag", Integer.toString(mag)),
                    Placeholder.unparsed("reserve", Integer.toString(reserve)));
        }
        p.sendActionBar(c);
    }
}
