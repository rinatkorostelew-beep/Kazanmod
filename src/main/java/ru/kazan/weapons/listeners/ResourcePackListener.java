package ru.kazan.weapons.listeners;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.config.Settings;
import ru.kazan.weapons.utils.Text;

import java.util.HexFormat;

/** Автоматическая отправка ресурспака при входе. */
public final class ResourcePackListener implements Listener {
    private final KazanWeapons plugin;

    public ResourcePackListener(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Settings s = plugin.cfg().settings();
        if (!s.packEnabled || s.packUrl.isEmpty()) return;
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) send(p);
        }, s.packDelayTicks);
    }

    private void send(Player p) {
        Settings s = plugin.cfg().settings();
        byte[] hash = null;
        if (s.packSha1.length() == 40) {
            try {
                hash = HexFormat.of().parseHex(s.packSha1);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("resource-pack.sha1 некорректен — отправка без проверки хеша.");
            }
        }
        Component prompt = s.packPrompt.isEmpty() ? null : Text.mm().deserialize(s.packPrompt);
        p.setResourcePack(s.packUuid, s.packUrl, hash, prompt, s.packForce);
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        Settings s = plugin.cfg().settings();
        if (!s.packEnabled || !e.getID().equals(s.packUuid)) return;
        Player p = e.getPlayer();
        PlayerResourcePackStatusEvent.Status st = e.getStatus();
        if (st == PlayerResourcePackStatusEvent.Status.DECLINED) {
            if (s.packForce) p.kick(plugin.messages().component("pack.kick"));
            else plugin.messages().send(p, "pack.declined");
        } else if (st == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD
                || st == PlayerResourcePackStatusEvent.Status.INVALID_URL
                || st == PlayerResourcePackStatusEvent.Status.FAILED_RELOAD) {
            if (s.packForce) p.kick(plugin.messages().component("pack.kick"));
            else plugin.messages().send(p, "pack.failed");
        }
    }
}
