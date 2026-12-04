package ru.kazan.weapons.ammo;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import ru.kazan.weapons.items.AmmoDef;
import ru.kazan.weapons.items.ItemService;

/** Подсчёт и списание патронов из инвентаря игрока (только основные 36 слотов). */
public final class AmmoService {
    private static final int SLOTS = 36;
    private final ItemService items;

    public AmmoService(ItemService items) {
        this.items = items;
    }

    public int count(Player p, String ammoType) {
        PlayerInventory inv = p.getInventory();
        int total = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null) continue;
            AmmoDef d = items.ammo(s);
            if (d != null && d.type.equals(ammoType)) total += s.getAmount();
        }
        return total;
    }

    /** Забирает до amount патронов, возвращает сколько реально забрано. */
    public int take(Player p, String ammoType, int amount) {
        PlayerInventory inv = p.getInventory();
        int left = amount;
        for (int i = 0; i < SLOTS && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null) continue;
            AmmoDef d = items.ammo(s);
            if (d == null || !d.type.equals(ammoType)) continue;
            int t = Math.min(left, s.getAmount());
            if (t >= s.getAmount()) {
                inv.setItem(i, null);
            } else {
                s.setAmount(s.getAmount() - t);
                inv.setItem(i, s);
            }
            left -= t;
        }
        return amount - left;
    }
}
