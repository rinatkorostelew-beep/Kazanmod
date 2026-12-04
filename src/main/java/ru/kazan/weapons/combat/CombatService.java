package ru.kazan.weapons.combat;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.FluidCollisionMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.config.Settings;
import ru.kazan.weapons.items.SoundSpec;
import ru.kazan.weapons.items.WeaponDef;
import ru.kazan.weapons.utils.MathUtil;
import ru.kazan.weapons.utils.Time;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Боевая система: проверки PvP, дальности, линии видимости, кулдауны, нанесение урона и отбрасывание.
 * Работает только в главном потоке сервера.
 */
public final class CombatService {

    private record PendingKnockback(LivingEntity target, Vector velocity) {}

    private final KazanWeapons plugin;
    private final Map<UUID, Long> nextMelee = new HashMap<>();
    private final List<PendingKnockback> pending = new ArrayList<>();
    private boolean internal;

    public CombatService(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    /** true, пока плагин сам наносит урон (чтобы защитный листенер его не отменил). */
    public boolean isInternal() {
        return internal;
    }

    // ------------------------------------------------------------------ проверки

    public boolean canDamage(Player attacker, LivingEntity target) {
        Settings s = plugin.cfg().settings();
        if (target == attacker || target.isDead() || !target.isValid() || target.isInvulnerable()) return false;
        if (target instanceof Player tp) {
            GameMode gm = tp.getGameMode();
            if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return false;
            if (!s.pvpEnabled || s.pvpDisabledWorlds.contains(target.getWorld().getName().toLowerCase())) {
                plugin.messages().actionBar(attacker, "pvp.disabled");
                return false;
            }
        } else if (!s.damageMobs) {
            return false;
        }
        return true;
    }

    /** Ближайшая точка хитбокса цели достижима с расстояния reach (+ допуск на лаги). */
    public boolean inReach(Player p, LivingEntity target, double reach) {
        Vector eye = p.getEyeLocation().toVector();
        Vector near = MathUtil.nearest(eye, target.getBoundingBox());
        return near.distance(eye) <= reach + plugin.cfg().settings().reachTolerance;
    }

    /** Между глазами игрока и ближайшей точкой цели нет блоков (урон сквозь стены невозможен). */
    public boolean hasLineOfSight(Player p, LivingEntity target) {
        Location eye = p.getEyeLocation();
        Vector from = eye.toVector();
        Vector near = MathUtil.nearest(from, target.getBoundingBox());
        Vector dir = near.clone().subtract(from);
        double dist = dir.length();
        if (dist < 0.05) return true;
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir.normalize(), dist, FluidCollisionMode.NEVER, true);
        return r == null;
    }

    // ------------------------------------------------------------------ урон

    /**
     * Наносит урон от имени игрока (проходит через обычные события Bukkit — работают WorldGuard и т.п.).
     * @return true, если здоровье цели реально уменьшилось
     */
    public boolean damage(Player attacker, LivingEntity target, double amount) {
        double before = target.getHealth() + target.getAbsorptionAmount();
        boolean was = internal;
        internal = true;
        try {
            target.setNoDamageTicks(0);
            target.damage(amount, attacker);
        } finally {
            internal = was;
        }
        double after = target.isDead() ? 0 : target.getHealth() + target.getAbsorptionAmount();
        return after < before;
    }

    /** Отбрасывание применяется на следующий тик, иначе ванильное его перезапишет. */
    public void queueKnockback(Entity attacker, LivingEntity target, double strength) {
        if (strength <= 0) return;
        Vector dir = target.getLocation().toVector().subtract(attacker.getLocation().toVector());
        dir.setY(0);
        if (dir.lengthSquared() < 1.0E-6) {
            dir = attacker.getLocation().getDirection().setY(0);
        }
        if (dir.lengthSquared() < 1.0E-6) return;
        dir.normalize().multiply(strength);
        dir.setY(Math.min(0.45, 0.2 + strength * 0.12));
        pending.add(new PendingKnockback(target, dir));
    }

    public void tickKnockback() {
        if (pending.isEmpty()) return;
        for (PendingKnockback k : pending) {
            LivingEntity t = k.target();
            if (t.isValid() && !t.isDead()) t.setVelocity(k.velocity());
        }
        pending.clear();
    }

    // ------------------------------------------------------------------ ближний бой

    /**
     * Единая точка входа для удара оружием ближнего боя: и обычный удар, и «дальний» замах.
     * Защита от спама/двойной регистрации: один общий таймер на игрока.
     */
    public boolean meleeAttack(Player p, LivingEntity target, WeaponDef def, ItemStack held) {
        Settings s = plugin.cfg().settings();
        long now = Time.nowMs();
        UUID id = p.getUniqueId();

        if (!def.enabled) {
            plugin.messages().actionBar(p, "weapon.disabled");
            return false;
        }
        if (!p.hasPermission("kazanweapons.use")) {
            plugin.messages().actionBar(p, "use.no-permission");
            return false;
        }
        if (p.getGameMode() == GameMode.SPECTATOR) return false;
        if (now + s.cooldownToleranceMs < nextMelee.getOrDefault(id, 0L)) return false;
        if (!canDamage(p, target)) return false;
        if (!inReach(p, target, def.reach)) return false;
        if (!hasLineOfSight(p, target)) return false;

        nextMelee.put(id, now + def.cooldownMs);
        World w = p.getWorld();
        Location eye = p.getEyeLocation();

        SoundSpec swing = def.sound("swing");
        if (swing != null) swing.play(w, p.getLocation());

        boolean applied = damage(p, target, def.damage);
        if (!applied) return true;

        SoundSpec hit = def.sound(target instanceof Player ? "hit-player" : "hit");
        if (hit != null) hit.play(w, target.getLocation());
        if (def.sweepEffect) {
            Location at = eye.clone().add(eye.getDirection().multiply(1.3));
            w.spawnParticle(Particle.SWEEP_ATTACK, at, 1, 0, 0, 0, 0);
        }
        queueKnockback(p, target, def.knockback);

        boolean broke = plugin.items().wear(held, 1);
        if (broke) {
            p.getInventory().setItemInMainHand(null);
            notifyBroken(p, def);
        } else {
            p.getInventory().setItemInMainHand(held);
        }
        return true;
    }

    public void notifyBroken(Player p, WeaponDef def) {
        SoundSpec brk = def.sound("break");
        if (brk != null) brk.play(p.getWorld(), p.getLocation());
        else p.playSound(p.getLocation(), "minecraft:entity.item.break", 1.0f, 1.0f);
        plugin.messages().send(p, "weapon.broke", Placeholder.component("item", plugin.items().name(def)));
    }

    public void cleanup(UUID id) {
        nextMelee.remove(id);
    }

    public void clearAll() {
        nextMelee.clear();
        pending.clear();
    }
}
