package ru.kazan.weapons.items;

import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** Звук из конфига: "ключ, громкость, тон". */
public record SoundSpec(String key, float volume, float pitch) {

    public static SoundSpec parse(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] p = raw.split(",");
        String key = p[0].trim().toLowerCase();
        if (key.isEmpty()) return null;
        if (!key.contains(":")) key = "minecraft:" + key;
        float vol = 1.0f;
        float pitch = 1.0f;
        try {
            if (p.length > 1) vol = Float.parseFloat(p[1].trim());
            if (p.length > 2) pitch = Float.parseFloat(p[2].trim());
        } catch (NumberFormatException ignored) {
            // оставляем значения по умолчанию
        }
        return new SoundSpec(key, vol, pitch);
    }

    public void play(World world, Location at) {
        world.playSound(at, key, SoundCategory.PLAYERS, volume, pitch);
    }

    public void playTo(Player player) {
        player.playSound(player.getLocation(), key, SoundCategory.PLAYERS, volume, pitch);
    }
}
