package ru.kazan.weapons.items;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Неизменяемое описание оружия, прочитанное из weapons.yml. */
public final class WeaponDef {

    public enum Category { MELEE, GUN }

    public final String id;
    public final boolean enabled;
    public final Category category;
    public final String name;
    public final List<String> description;
    public final Rarity rarity;
    public final int durability;
    public final double damage;
    public final double knockback;

    // ближний бой
    public final double attackSpeed;
    public final double reach;
    public final long cooldownMs;
    public final boolean sweepEffect;

    // огнестрел
    public final String ammoType;
    public final int magazineSize;
    public final int pellets;
    public final int wearPerShot;
    public final double reloadTime;
    public final double fireRate;
    public final double spread;
    public final double range;
    public final double headshotMultiplier;
    public final double falloffMin;
    public final double recoil;
    public final long reloadMs;
    public final long fireIntervalMs;
    public final boolean auto;

    private final Map<String, SoundSpec> sounds;

    private WeaponDef(String id, ConfigurationSection s) {
        this.id = id;
        this.enabled = s.getBoolean("enabled", true);
        try {
            this.category = Category.valueOf(s.getString("type", "MELEE").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("неизвестный type '" + s.getString("type") + "' (MELEE или GUN)");
        }
        this.name = s.getString("name", id);
        this.description = s.getStringList("description");
        try {
            this.rarity = Rarity.valueOf(s.getString("rarity", "COMMON").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("неизвестная редкость '" + s.getString("rarity") + "'");
        }
        this.durability = (int) range(s, "durability", 100, 1, 100000);
        this.damage = range(s, "damage", 5.0, 0.1, 1000);
        this.knockback = range(s, "knockback", 0.2, 0, 5);

        boolean gun = category == Category.GUN;

        this.attackSpeed = range(s, "attack-speed", 1.0, 0.1, 20);
        this.reach = range(s, "reach", 3.0, 0.5, 6.0);
        this.cooldownMs = (long) Math.max(50, 1000.0 / attackSpeed);
        this.sweepEffect = s.getBoolean("sweep-effect", false);

        this.ammoType = s.getString("ammo-type", "").toLowerCase(Locale.ROOT);
        if (gun && ammoType.isEmpty()) {
            throw new IllegalArgumentException("для GUN нужен ammo-type");
        }
        this.magazineSize = (int) range(s, "magazine-size", 10, 1, 500);
        this.pellets = (int) range(s, "pellets", 1, 1, 32);
        this.wearPerShot = (int) range(s, "wear-per-shot", 1, 0, 1000);
        this.reloadTime = range(s, "reload-time", 2.0, 0.2, 60);
        this.fireRate = range(s, "fire-rate", 0.3, 0.05, 30);
        this.spread = range(s, "spread", 2.0, 0, 45);
        this.range = range(s, "range", 40, 1, 200);
        this.headshotMultiplier = range(s, "headshot-multiplier", 1.5, 1, 10);
        this.falloffMin = range(s, "falloff-min", 1.0, 0.05, 1.0);
        this.recoil = range(s, "recoil", 0, 0, 20);
        this.reloadMs = (long) (reloadTime * 1000.0);
        this.fireIntervalMs = (long) (fireRate * 1000.0);
        this.auto = s.getBoolean("auto", false);

        Map<String, SoundSpec> map = new HashMap<>();
        ConfigurationSection ss = s.getConfigurationSection("sounds");
        if (ss != null) {
            for (String k : ss.getKeys(false)) {
                SoundSpec spec = SoundSpec.parse(ss.getString(k));
                if (spec != null) map.put(k, spec);
            }
        }
        this.sounds = map;
    }

    private static double range(ConfigurationSection s, String key, double def, double min, double max) {
        double v = s.getDouble(key, def);
        if (Double.isNaN(v) || v < min || v > max) {
            throw new IllegalArgumentException(key + "=" + v + " вне диапазона [" + min + "; " + max + "]");
        }
        return v;
    }

    public static WeaponDef parse(String id, ConfigurationSection s) {
        return new WeaponDef(id, s);
    }

    public boolean isGun() {
        return category == Category.GUN;
    }

    public Material baseMaterial() {
        return isGun() ? ItemService.GUN_BASE : ItemService.MELEE_BASE;
    }

    /** Звук или null, если не задан. */
    public SoundSpec sound(String key) {
        return sounds.get(key);
    }
}
