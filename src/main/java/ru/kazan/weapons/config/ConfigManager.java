package ru.kazan.weapons.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.items.AmmoDef;
import ru.kazan.weapons.items.WeaponDef;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Загрузка config.yml и weapons.yml. Ошибка в одном оружии не ломает остальные. */
public final class ConfigManager {
    private final KazanWeapons plugin;
    private final Map<String, WeaponDef> weapons = new LinkedHashMap<>();
    private final Map<String, AmmoDef> ammo = new LinkedHashMap<>();
    private Settings settings;

    public ConfigManager(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        settings = new Settings(plugin.getConfig());

        YamlConfiguration w = yaml("weapons.yml");
        Map<String, WeaponDef> newWeapons = new LinkedHashMap<>();
        Map<String, AmmoDef> newAmmo = new LinkedHashMap<>();

        ConfigurationSection as = w.getConfigurationSection("ammo");
        if (as != null) {
            for (String type : as.getKeys(false)) {
                ConfigurationSection s = as.getConfigurationSection(type);
                if (s == null) continue;
                String key = type.toLowerCase(Locale.ROOT);
                try {
                    newAmmo.put(key, AmmoDef.parse(key, s));
                } catch (Exception ex) {
                    plugin.getLogger().warning("Боеприпас '" + type + "' пропущен: " + ex.getMessage());
                }
            }
        }

        ConfigurationSection ws = w.getConfigurationSection("weapons");
        if (ws != null) {
            for (String id : ws.getKeys(false)) {
                ConfigurationSection s = ws.getConfigurationSection(id);
                if (s == null) continue;
                String key = id.toLowerCase(Locale.ROOT);
                try {
                    WeaponDef def = WeaponDef.parse(key, s);
                    if (def.isGun() && !newAmmo.containsKey(def.ammoType)) {
                        plugin.getLogger().warning("Оружие '" + id + "' пропущено: неизвестный ammo-type '" + def.ammoType + "'");
                        continue;
                    }
                    newWeapons.put(key, def);
                } catch (Exception ex) {
                    plugin.getLogger().warning("Оружие '" + id + "' пропущено: " + ex.getMessage());
                }
            }
        }
        weapons.clear();
        weapons.putAll(newWeapons);
        ammo.clear();
        ammo.putAll(newAmmo);
    }

    /** Читает yml из папки плагина; недостающие ключи берутся из встроенного файла. */
    public YamlConfiguration yaml(String name) {
        File f = new File(plugin.getDataFolder(), name);
        if (!f.exists()) plugin.saveResource(name, false);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        InputStream in = plugin.getResource(name);
        if (in != null) {
            y.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        }
        return y;
    }

    public Settings settings() {
        return settings;
    }

    public WeaponDef weapon(String id) {
        return id == null ? null : weapons.get(id.toLowerCase(Locale.ROOT));
    }

    public AmmoDef ammo(String type) {
        return type == null ? null : ammo.get(type.toLowerCase(Locale.ROOT));
    }

    public Collection<WeaponDef> weapons() {
        return Collections.unmodifiableCollection(weapons.values());
    }

    public Collection<AmmoDef> ammoTypes() {
        return Collections.unmodifiableCollection(ammo.values());
    }
}
