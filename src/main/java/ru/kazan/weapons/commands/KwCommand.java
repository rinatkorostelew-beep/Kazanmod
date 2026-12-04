package ru.kazan.weapons.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.StringUtil;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.items.AmmoDef;
import ru.kazan.weapons.items.WeaponDef;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** /kw help | give | reload | list | ammo | version */
public final class KwCommand implements TabExecutor {
    private final KazanWeapons plugin;

    public KwCommand(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            plugin.messages().sendList(s, "help");
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "help" -> plugin.messages().sendList(s, "help");
            case "give" -> give(s, a);
            case "reload" -> reload(s);
            case "list" -> list(s);
            case "ammo" -> ammo(s);
            case "version" -> plugin.messages().send(s, "version",
                    Placeholder.unparsed("version", plugin.getPluginMeta().getVersion()));
            default -> plugin.messages().send(s, "unknown-command");
        }
        return true;
    }

    // ------------------------------------------------------------------ give

    private void give(CommandSender s, String[] a) {
        if (!s.hasPermission("kazanweapons.give")) {
            plugin.messages().send(s, "no-permission");
            return;
        }
        if (a.length < 3) {
            plugin.messages().send(s, "usage-give");
            return;
        }
        Player target = Bukkit.getPlayerExact(a[1]);
        if (target == null) {
            plugin.messages().send(s, "player-not-found", Placeholder.unparsed("player", a[1]));
            return;
        }
        String id = a[2].toLowerCase(Locale.ROOT);
        int max = plugin.cfg().settings().giveMaxAmount;

        WeaponDef weapon = plugin.cfg().weapon(id);
        AmmoDef ammo = id.startsWith("ammo_") ? plugin.cfg().ammo(id.substring(5)) : null;
        if (weapon == null && ammo == null) {
            plugin.messages().send(s, "weapon-not-found", Placeholder.unparsed("id", a[2]));
            return;
        }
        if (weapon != null && !weapon.enabled) {
            plugin.messages().send(s, "weapon-disabled-give", Placeholder.unparsed("id", id));
            return;
        }

        int amount = weapon != null ? 1 : ammo.packSize;
        if (a.length >= 4) {
            try {
                amount = Integer.parseInt(a[3]);
            } catch (NumberFormatException ex) {
                amount = -1;
            }
            if (amount < 1 || amount > max) {
                plugin.messages().send(s, "invalid-amount", Placeholder.unparsed("max", Integer.toString(max)));
                return;
            }
        }

        Component itemName;
        if (weapon != null) {
            itemName = plugin.items().name(weapon);
            for (int i = 0; i < amount; i++) {
                giveStack(target, plugin.items().createWeapon(weapon));
            }
        } else {
            itemName = plugin.items().name(ammo);
            int left = amount;
            while (left > 0) {
                int n = Math.min(64, left);
                giveStack(target, plugin.items().createAmmo(ammo, n));
                left -= n;
            }
        }

        plugin.messages().send(s, "given",
                Placeholder.component("item", itemName),
                Placeholder.unparsed("amount", Integer.toString(amount)),
                Placeholder.unparsed("player", target.getName()));
        if (s != target) {
            plugin.messages().send(target, "received",
                    Placeholder.component("item", itemName),
                    Placeholder.unparsed("amount", Integer.toString(amount)));
        }
    }

    private void giveStack(Player target, ItemStack stack) {
        Map<Integer, ItemStack> left = target.getInventory().addItem(stack);
        for (ItemStack rest : left.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
    }

    // ------------------------------------------------------------------ reload / list / ammo

    private void reload(CommandSender s) {
        if (!s.hasPermission("kazanweapons.admin")) {
            plugin.messages().send(s, "no-permission");
            return;
        }
        plugin.reloadAll();
        plugin.messages().send(s, "config-reloaded",
                Placeholder.unparsed("weapons", Integer.toString(plugin.cfg().weapons().size())),
                Placeholder.unparsed("ammo", Integer.toString(plugin.cfg().ammoTypes().size())));
    }

    private void list(CommandSender s) {
        plugin.messages().sendPlain(s, "list.header");
        plugin.messages().sendPlain(s, "list.melee-title");
        for (WeaponDef d : plugin.cfg().weapons()) if (!d.isGun()) listEntry(s, d);
        plugin.messages().sendPlain(s, "list.gun-title");
        for (WeaponDef d : plugin.cfg().weapons()) if (d.isGun()) listEntry(s, d);
        plugin.messages().sendPlain(s, "list.ammo-title");
        for (AmmoDef d : plugin.cfg().ammoTypes()) {
            s.sendMessage(plugin.messages().component("list.entry",
                    Placeholder.component("name", plugin.items().name(d)),
                    Placeholder.unparsed("id", d.itemId()),
                    Placeholder.parsed("status", "<gray>×" + d.packSize)));
        }
    }

    private void listEntry(CommandSender s, WeaponDef d) {
        s.sendMessage(plugin.messages().component("list.entry",
                Placeholder.component("name", plugin.items().name(d)),
                Placeholder.unparsed("id", d.id),
                Placeholder.parsed("status", d.enabled ? "<green>вкл" : "<red>выкл")));
    }

    private void ammo(CommandSender s) {
        plugin.messages().sendPlain(s, "ammo.header");
        if (s instanceof Player p) {
            ItemStack held = p.getInventory().getItemInMainHand();
            WeaponDef def = plugin.items().weapon(held);
            if (def != null && def.isGun()) {
                plugin.messages().sendPlain(s, "ammo.held",
                        Placeholder.component("weapon", plugin.items().name(def)),
                        Placeholder.unparsed("mag", Integer.toString(plugin.items().magazine(held))),
                        Placeholder.unparsed("size", Integer.toString(def.magazineSize)),
                        Placeholder.unparsed("reserve", Integer.toString(plugin.ammo().count(p, def.ammoType))));
            } else {
                plugin.messages().sendPlain(s, "ammo.not-holding");
            }
        }
        for (AmmoDef d : plugin.cfg().ammoTypes()) {
            String users = plugin.cfg().weapons().stream()
                    .filter(w -> w.isGun() && w.ammoType.equals(d.type))
                    .map(w -> w.id)
                    .collect(Collectors.joining(", "));
            s.sendMessage(plugin.messages().component("ammo.entry",
                    Placeholder.component("name", plugin.items().name(d)),
                    Placeholder.unparsed("id", d.itemId()),
                    Placeholder.unparsed("users", users.isEmpty() ? "—" : users)));
        }
        if (s.hasPermission("kazanweapons.give")) plugin.messages().sendPlain(s, "ammo.how-to");
    }

    // ------------------------------------------------------------------ подсказки

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            List<String> subs = new ArrayList<>(List.of("help", "list", "ammo", "version"));
            if (s.hasPermission("kazanweapons.give")) subs.add("give");
            if (s.hasPermission("kazanweapons.admin")) subs.add("reload");
            StringUtil.copyPartialMatches(a[0], subs, out);
        } else if (a[0].equalsIgnoreCase("give") && s.hasPermission("kazanweapons.give")) {
            if (a.length == 2) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                StringUtil.copyPartialMatches(a[1], names, out);
            } else if (a.length == 3) {
                List<String> ids = new ArrayList<>();
                for (WeaponDef d : plugin.cfg().weapons()) if (d.enabled) ids.add(d.id);
                for (AmmoDef d : plugin.cfg().ammoTypes()) ids.add(d.itemId());
                StringUtil.copyPartialMatches(a[2], ids, out);
            } else if (a.length == 4) {
                StringUtil.copyPartialMatches(a[3], List.of("1", "5", "10", "24", "30"), out);
            }
        }
        return out;
    }
}
