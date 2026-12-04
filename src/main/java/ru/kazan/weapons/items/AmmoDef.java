package ru.kazan.weapons.items;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

public final class AmmoDef {
    public final String type;
    public final String name;
    public final List<String> description;
    public final Rarity rarity;
    public final int packSize;

    private AmmoDef(String type, String name, List<String> description, Rarity rarity, int packSize) {
        this.type = type;
        this.name = name;
        this.description = description;
        this.rarity = rarity;
        this.packSize = packSize;
    }

    /** Идентификатор предмета: ammo_<тип>. */
    public String itemId() {
        return "ammo_" + type;
    }

    public static AmmoDef parse(String type, ConfigurationSection s) {
        Rarity r;
        try {
            r = Rarity.valueOf(s.getString("rarity", "COMMON").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("неизвестная редкость '" + s.getString("rarity") + "'");
        }
        int pack = Math.max(1, Math.min(64, s.getInt("pack-size", 24)));
        return new AmmoDef(type, s.getString("name", type), s.getStringList("description"), r, pack);
    }
}
