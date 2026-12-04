package ru.kazan.weapons.core;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.config.Settings;
import ru.kazan.weapons.utils.Time;

/** Единственная повторяющаяся задача плагина (раз в тик). */
public final class GameLoop {
    private final KazanWeapons plugin;
    private BukkitTask task;
    private int tick;

    public GameLoop(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::run, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    private void run() {
        long now = Time.nowMs();
        tick++;
        plugin.combat().tickKnockback();
        plugin.guns().tickReloads(now);
        plugin.guns().tickAuto(now);
        Settings s = plugin.cfg().settings();
        if (s.hudEnabled && tick % s.hudInterval == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) plugin.hud().update(p, now);
        }
    }
}
