package ru.kazan.weapons.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.config.Messages;
import ru.kazan.weapons.utils.Text;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Создание и распознавание предметов Kazan Weapons.
 * Идентичность хранится в PersistentDataContainer предмета (переживает перезаход, рестарт, сундуки)
 * и подписана HMAC-ключом сервера, поэтому подделка через команды/NBT не даёт рабочий предмет.
 */
public final class ItemService {
    public static final Material MELEE_BASE = Material.CARROT_ON_A_STICK;
    public static final Material GUN_BASE = Material.WARPED_FUNGUS_ON_A_STICK;
    public static final Material AMMO_BASE = Material.IRON_NUGGET;

    private final KazanWeapons plugin;
    private final ItemKeys keys;
    private byte[] secret;

    public ItemService(KazanWeapons plugin, ItemKeys keys) {
        this.plugin = plugin;
        this.keys = keys;
        loadSecret();
    }

    // ------------------------------------------------------------------ подпись

    private void loadSecret() {
        File f = new File(plugin.getDataFolder(), "secret.key");
        try {
            if (f.exists()) {
                String s = Files.readString(f.toPath(), StandardCharsets.UTF_8).trim();
                if (s.length() >= 32) {
                    secret = s.getBytes(StandardCharsets.UTF_8);
                    return;
                }
            }
            byte[] b = new byte[32];
            new SecureRandom().nextBytes(b);
            String hex = HexFormat.of().formatHex(b);
            plugin.getDataFolder().mkdirs();
            Files.writeString(f.toPath(), hex, StandardCharsets.UTF_8);
            secret = hex.getBytes(StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить secret.key (" + e.getMessage()
                    + "). Подпись действует только до перезапуска!");
            byte[] b = new byte[32];
            new SecureRandom().nextBytes(b);
            secret = HexFormat.of().formatHex(b).getBytes(StandardCharsets.UTF_8);
        }
    }

    private String sign(String id, String uid) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] h = mac.doFinal((id + "|" + uid).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h, 0, 12);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean validSignature(PersistentDataContainer pdc, String id, String uid) {
        if (!plugin.cfg().settings().signItems) return true;
        String sig = pdc.get(keys.sig, PersistentDataType.STRING);
        if (sig == null) return false;
        return MessageDigest.isEqual(
                sig.getBytes(StandardCharsets.UTF_8),
                sign(id, uid).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------ создание

    public ItemStack createWeapon(WeaponDef def) {
        ItemStack item = new ItemStack(def.baseMaterial());
        ItemMeta meta = item.getItemMeta();
        String uid = UUID.randomUUID().toString();

        meta.displayName(name(def));
        meta.lore(buildWeaponLore(def));
        meta.setItemModel(new NamespacedKey(plugin, def.id));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keys.id, PersistentDataType.STRING, def.id);
        pdc.set(keys.uid, PersistentDataType.STRING, uid);
        pdc.set(keys.sig, PersistentDataType.STRING, sign(def.id, uid));
        if (def.isGun()) {
            int start = plugin.cfg().settings().startLoaded ? def.magazineSize : 0;
            pdc.set(keys.mag, PersistentDataType.INTEGER, start);
        }
        if (meta instanceof Damageable d) {
            d.setMaxDamage(def.durability);
            d.setDamage(0);
        }
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createAmmo(AmmoDef def, int amount) {
        ItemStack item = new ItemStack(AMMO_BASE, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name(def));
        meta.lore(buildAmmoLore(def));
        meta.setItemModel(new NamespacedKey(plugin, def.itemId()));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keys.id, PersistentDataType.STRING, def.itemId());
        pdc.set(keys.sig, PersistentDataType.STRING, sign(def.itemId(), ""));
        item.setItemMeta(meta);
        return item;
    }

    // ------------------------------------------------------------------ названия и описание

    public Component name(WeaponDef def) {
        return Text.noItalic(Text.mm().deserialize(def.name));
    }

    public Component name(AmmoDef def) {
        return Text.noItalic(Text.mm().deserialize(def.name));
    }

    private Component loreLine(String key, Component value) {
        return Text.noItalic(plugin.messages().component("lore." + key, Placeholder.component("value", value)));
    }

    private Component loreLine(String key, String value) {
        return Text.noItalic(plugin.messages().component("lore." + key, Placeholder.unparsed("value", value)));
    }

    private Component loreLine(String key) {
        return Text.noItalic(plugin.messages().component("lore." + key));
    }

    private Component rarityLine(Rarity r) {
        return Text.noItalic(plugin.messages().component("lore.rarity",
                Placeholder.parsed("rc", r.color()),
                Placeholder.unparsed("rn", r.title())));
    }

    private List<Component> buildWeaponLore(WeaponDef def) {
        List<Component> out = new ArrayList<>();
        for (String line : def.description) {
            out.add(Text.noItalic(Text.mm().deserialize("<gray>" + line)));
        }
        if (!def.description.isEmpty()) out.add(Component.empty());

        if (def.isGun()) {
            String dmg = def.pellets > 1 ? Text.num(def.damage) + " × " + def.pellets : Text.num(def.damage);
            out.add(loreLine("damage", dmg));
            out.add(loreLine("magazine", Integer.toString(def.magazineSize)));
            out.add(loreLine("fire-rate", Text.num(1.0 / def.fireRate)));
            out.add(loreLine("reload", Text.num(def.reloadTime)));
            out.add(loreLine("range", Text.num(def.range)));
            out.add(loreLine("spread", Text.num(def.spread)));
            out.add(loreLine(def.auto ? "mode-auto" : "mode-semi"));
            AmmoDef ammo = plugin.cfg().ammo(def.ammoType);
            out.add(loreLine("ammo-type", ammo != null ? name(ammo) : Component.text(def.ammoType)));
        } else {
            out.add(loreLine("damage", Text.num(def.damage)));
            out.add(loreLine("speed", Text.num(def.attackSpeed)));
            out.add(loreLine("reach", Text.num(def.reach)));
            out.add(loreLine("knockback", Text.num(def.knockback)));
        }
        out.add(loreLine("durability", Integer.toString(def.durability)));
        out.add(Component.empty());
        out.add(rarityLine(def.rarity));
        if (def.isGun()) out.add(loreLine("hint-gun"));
        return out;
    }

    private List<Component> buildAmmoLore(AmmoDef def) {
        List<Component> out = new ArrayList<>();
        for (String line : def.description) {
            out.add(Text.noItalic(Text.mm().deserialize("<gray>" + line)));
        }
        if (!def.description.isEmpty()) out.add(Component.empty());
        out.add(loreLine("pack-size", Integer.toString(def.packSize)));
        out.add(Component.empty());
        out.add(rarityLine(def.rarity));
        return out;
    }

    // ------------------------------------------------------------------ распознавание

    /** Любой предмет с меткой Kazan Weapons (даже с неверной подписью). */
    public boolean isKw(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        Material t = item.getType();
        if (t != MELEE_BASE && t != GUN_BASE && t != AMMO_BASE) return false;
        return item.getItemMeta().getPersistentDataContainer().has(keys.id, PersistentDataType.STRING);
    }

    /** Определение оружия: null — не оружие, подделка или удалённое из конфига. */
    public WeaponDef weapon(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        Material t = item.getType();
        if (t != MELEE_BASE && t != GUN_BASE) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(keys.id, PersistentDataType.STRING);
        if (id == null) return null;
        WeaponDef def = plugin.cfg().weapon(id);
        if (def == null || def.baseMaterial() != t) return null;
        String uid = pdc.get(keys.uid, PersistentDataType.STRING);
        if (uid == null || !validSignature(pdc, id, uid)) return null;
        return def;
    }

    public AmmoDef ammo(ItemStack item) {
        if (item == null || item.getType() != AMMO_BASE || !item.hasItemMeta()) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(keys.id, PersistentDataType.STRING);
        if (id == null || !id.startsWith("ammo_")) return null;
        AmmoDef def = plugin.cfg().ammo(id.substring(5));
        if (def == null || !validSignature(pdc, id, "")) return null;
        return def;
    }

    public String uid(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(keys.uid, PersistentDataType.STRING);
    }

    // ------------------------------------------------------------------ магазин и прочность

    public int magazine(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer v = item.getItemMeta().getPersistentDataContainer().get(keys.mag, PersistentDataType.INTEGER);
        return v == null ? 0 : Math.max(0, v);
    }

    public void setMagazine(ItemStack item, int value) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(keys.mag, PersistentDataType.INTEGER, Math.max(0, value));
        item.setItemMeta(meta);
    }

    /** Новое значение магазина + износ за выстрел одним обновлением. true — предмет сломался. */
    public boolean consumeShot(ItemStack item, int newMagazine, int wear) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(keys.mag, PersistentDataType.INTEGER, Math.max(0, newMagazine));
        boolean broke = false;
        if (wear > 0 && meta instanceof Damageable d) {
            int max = maxDurability(d, item);
            if (max > 0) {
                int nd = d.getDamage() + wear;
                if (nd >= max) broke = true;
                else d.setDamage(nd);
            }
        }
        item.setItemMeta(meta);
        return broke;
    }

    /** Износ на amount единиц. true — предмет сломался (его нужно убрать). */
    public boolean wear(ItemStack item, int amount) {
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof Damageable d)) return false;
        int max = maxDurability(d, item);
        if (max <= 0) return false;
        int nd = d.getDamage() + amount;
        if (nd >= max) return true;
        d.setDamage(nd);
        item.setItemMeta(meta);
        return false;
    }

    private int maxDurability(Damageable d, ItemStack item) {
        return d.hasMaxDamage() ? d.getMaxDamage() : item.getType().getMaxDurability();
    }

    public int maxDurability(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return meta instanceof Damageable d ? maxDurability(d, item) : 0;
    }

    public int durabilityLeft(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof Damageable d)) return 0;
        return Math.max(0, maxDurability(d, item) - d.getDamage());
    }
}
