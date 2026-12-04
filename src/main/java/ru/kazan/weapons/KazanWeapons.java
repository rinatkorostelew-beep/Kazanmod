package ru.kazan.weapons;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import ru.kazan.weapons.ammo.AmmoService;
import ru.kazan.weapons.combat.CombatService;
import ru.kazan.weapons.commands.KwCommand;
import ru.kazan.weapons.config.ConfigManager;
import ru.kazan.weapons.config.Messages;
import ru.kazan.weapons.core.GameLoop;
import ru.kazan.weapons.gui.Hud;
import ru.kazan.weapons.guns.GunService;
import ru.kazan.weapons.items.ItemKeys;
import ru.kazan.weapons.items.ItemService;
import ru.kazan.weapons.listeners.CombatListener;
import ru.kazan.weapons.listeners.GunListener;
import ru.kazan.weapons.listeners.PlayerListener;
import ru.kazan.weapons.listeners.ProtectionListener;
import ru.kazan.weapons.listeners.ResourcePackListener;

/** Kazan Weapons — оружие для RP-сервера (Paper 1.21.11). */
public final class KazanWeapons extends JavaPlugin {
    private ConfigManager configManager;
    private Messages messages;
    private ItemService items;
    private AmmoService ammo;
    private CombatService combat;
    private GunService guns;
    private Hud hud;
    private GameLoop loop;

    @Override
    public void onEnable() {
        getDataFolder().mkdirs();
        configManager = new ConfigManager(this);
        configManager.load();
        messages = new Messages(this);
        messages.load();

        items = new ItemService(this, new ItemKeys(this));
        ammo = new AmmoService(items);
        combat = new CombatService(this);
        guns = new GunService(this);
        hud = new Hud(this);

        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new GunListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new ResourcePackListener(this), this);

        PluginCommand kw = getCommand("kw");
        if (kw != null) {
            KwCommand handler = new KwCommand(this);
            kw.setExecutor(handler);
            kw.setTabCompleter(handler);
        }

        loop = new GameLoop(this);
        loop.start();

        getLogger().info("Kazan Weapons v" + getPluginMeta().getVersion() + ": оружия "
                + configManager.weapons().size() + ", типов патронов " + configManager.ammoTypes().size());
    }

    @Override
    public void onDisable() {
        if (loop != null) loop.stop();
        if (guns != null) guns.clearAll();
        if (combat != null) combat.clearAll();
    }

    /** /kw reload */
    public void reloadAll() {
        configManager.load();
        messages.load();
        guns.clearAll();
    }

    public ConfigManager cfg() { return configManager; }
    public Messages messages() { return messages; }
    public ItemService items() { return items; }
    public AmmoService ammo() { return ammo; }
    public CombatService combat() { return combat; }
    public GunService guns() { return guns; }
    public Hud hud() { return hud; }
}
