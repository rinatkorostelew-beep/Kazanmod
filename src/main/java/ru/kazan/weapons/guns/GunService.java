package ru.kazan.weapons.guns;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.ammo.AmmoService;
import ru.kazan.weapons.config.Settings;
import ru.kazan.weapons.items.ItemService;
import ru.kazan.weapons.items.SoundSpec;
import ru.kazan.weapons.items.WeaponDef;
import ru.kazan.weapons.utils.Time;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Огнестрельное оружие: выстрел (hitscan через ray trace мира), разброс, перезарядка, автоогонь.
 * Без внешних программ и без отдельных Bukkit-задач: всё обслуживает единый GameLoop.
 */
public final class GunService {

    public record Reload(String weaponId, String uid, long startMs, long endMs) {}

    private final KazanWeapons plugin;
    private final Map<UUID, Long> nextShot = new HashMap<>();
    private final Map<UUID, Long> trigger = new HashMap<>();
    private final Map<UUID, Reload> reloads = new HashMap<>();

    public GunService(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    private ItemService items() {
        return plugin.items();
    }

    private AmmoService ammo() {
        return plugin.ammo();
    }

    public Reload reloadOf(Player p) {
        return reloads.get(p.getUniqueId());
    }

    // ------------------------------------------------------------------ спуск

    /** Игрок нажал ПКМ с оружием в руке. */
    public void onTrigger(Player p) {
        long now = Time.nowMs();
        ItemStack held = p.getInventory().getItemInMainHand();
        WeaponDef def = items().weapon(held);
        if (def == null || !def.isGun()) return;
        if (def.auto) trigger.put(p.getUniqueId(), now);
        tryShoot(p, held, def, now);
    }

    /** Автоогонь: вызывается каждый тик только для тех, кто держит ПКМ. */
    public void tickAuto(long now) {
        if (trigger.isEmpty()) return;
        long grace = plugin.cfg().settings().holdGraceMs;
        Iterator<Map.Entry<UUID, Long>> it = trigger.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || !p.isOnline() || p.isDead() || now - e.getValue() > grace) {
                it.remove();
                continue;
            }
            ItemStack held = p.getInventory().getItemInMainHand();
            WeaponDef def = items().weapon(held);
            if (def == null || !def.isGun() || !def.auto) {
                it.remove();
                continue;
            }
            tryShoot(p, held, def, now);
        }
    }

    private boolean tryShoot(Player p, ItemStack held, WeaponDef def, long now) {
        UUID id = p.getUniqueId();
        Settings s = plugin.cfg().settings();

        if (!def.enabled) {
            plugin.messages().actionBar(p, "gun.disabled");
            return false;
        }
        if (!p.hasPermission("kazanweapons.use")) {
            plugin.messages().actionBar(p, "use.no-permission");
            return false;
        }
        if (p.getGameMode() == GameMode.SPECTATOR) return false;
        if (reloads.containsKey(id)) return false;
        if (now < nextShot.getOrDefault(id, 0L)) return false;

        int mag = items().magazine(held);
        if (mag <= 0) {
            nextShot.put(id, now + 400L);
            SoundSpec empty = def.sound("empty");
            if (empty != null) empty.play(p.getWorld(), p.getLocation());
            if (s.autoReload && ammo().count(p, def.ammoType) > 0) {
                startReload(p, held, def, now);
            } else if (ammo().count(p, def.ammoType) > 0) {
                plugin.messages().actionBar(p, "gun.empty");
            } else {
                plugin.messages().actionBar(p, "gun.no-ammo");
            }
            return false;
        }

        nextShot.put(id, now + Math.max(50L, def.fireIntervalMs));
        boolean broke = items().consumeShot(held, mag - 1, def.wearPerShot);
        if (broke) {
            p.getInventory().setItemInMainHand(null);
        } else {
            p.getInventory().setItemInMainHand(held);
        }
        fire(p, def);
        if (broke) {
            trigger.remove(id);
            plugin.combat().notifyBroken(p, def);
        }
        return true;
    }

    // ------------------------------------------------------------------ выстрел

    private void fire(Player p, WeaponDef def) {
        Settings s = plugin.cfg().settings();
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector base = eye.getDirection();
        double spread = def.spread * spreadMultiplier(p, s);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        Map<LivingEntity, Double> damage = new LinkedHashMap<>();
        Set<LivingEntity> headshots = new HashSet<>();

        for (int i = 0; i < def.pellets; i++) {
            Vector dir = spread > 0 ? spreadDirection(base, spread, rnd) : base.clone();
            RayTraceResult r = w.rayTrace(eye, dir, def.range, FluidCollisionMode.NEVER, true, 0.1,
                    e -> validTarget(p, e));
            double travelled = def.range;
            if (r != null) {
                Vector hit = r.getHitPosition();
                travelled = hit.distance(eye.toVector());
                if (r.getHitEntity() instanceof LivingEntity le) {
                    double dmg = def.damage * falloff(def, travelled);
                    boolean head = hit.getY() >= le.getLocation().getY() + le.getEyeHeight() - 0.22;
                    if (head) {
                        dmg *= def.headshotMultiplier;
                        headshots.add(le);
                    }
                    damage.merge(le, dmg, Double::sum);
                    if (s.bloodParticles) {
                        w.spawnParticle(Particle.BLOCK, hit.toLocation(w), 6, 0.08, 0.08, 0.08, 0,
                                Material.REDSTONE_BLOCK.createBlockData());
                    }
                } else if (r.getHitBlock() != null && s.impactParticles) {
                    w.spawnParticle(Particle.BLOCK, hit.toLocation(w), 6, 0.05, 0.05, 0.05, 0,
                            r.getHitBlock().getBlockData());
                }
            }
            if (s.tracers) drawTracer(w, eye, dir, travelled);
        }

        // звук и эффект выстрела
        SoundSpec shot = def.sound("shot");
        if (shot != null) shot.play(w, eye);
        w.spawnParticle(Particle.SMOKE, eye.clone().add(base.clone().multiply(0.9)), 3, 0.03, 0.03, 0.03, 0.01);
        w.spawnParticle(Particle.FLAME, eye.clone().add(base.clone().multiply(0.9)), 1, 0, 0, 0, 0);

        // урон: одной суммой на цель (дробовик не упирается в неуязвимость между дробинками)
        for (Map.Entry<LivingEntity, Double> e : damage.entrySet()) {
            LivingEntity target = e.getKey();
            if (!plugin.combat().canDamage(p, target)) continue;
            boolean applied = plugin.combat().damage(p, target, e.getValue());
            if (!applied) continue;
            plugin.combat().queueKnockback(p, target, def.knockback);
            boolean head = headshots.contains(target);
            SoundSpec fb = head && s.headshotSound != null ? s.headshotSound : s.hitSound;
            if (fb != null) fb.playTo(p);
        }

        if (s.recoil && def.recoil > 0) {
            Location l = p.getLocation();
            p.setRotation(l.getYaw(), (float) Math.max(-90.0, l.getPitch() - def.recoil));
        }
    }

    private static boolean validTargetBasic(Entity e) {
        return e instanceof LivingEntity le && !(e instanceof ArmorStand) && le.isValid() && !le.isDead();
    }

    private boolean validTarget(Player shooter, Entity e) {
        if (e == shooter || e == shooter.getVehicle()) return false;
        if (!validTargetBasic(e)) return false;
        return !(e instanceof Player tp && tp.getGameMode() == GameMode.SPECTATOR);
    }

    private static double spreadMultiplier(Player p, Settings s) {
        double m = 1.0;
        if (p.isSprinting()) m *= s.spreadSprint;
        else if (p.isSneaking()) m *= s.spreadSneak;
        if (!p.isOnGround()) m *= s.spreadAir;
        return m;
    }

    private static Vector spreadDirection(Vector dir, double degrees, ThreadLocalRandom rnd) {
        double angle = Math.toRadians(degrees) * Math.sqrt(rnd.nextDouble());
        double theta = rnd.nextDouble() * Math.PI * 2.0;
        Vector up = Math.abs(dir.getY()) > 0.99 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector u = dir.clone().crossProduct(up).normalize();
        Vector v = dir.clone().crossProduct(u).normalize();
        double t = Math.tan(angle);
        return dir.clone()
                .add(u.multiply(t * Math.cos(theta)))
                .add(v.multiply(t * Math.sin(theta)))
                .normalize();
    }

    private static double falloff(WeaponDef def, double dist) {
        if (def.falloffMin >= 0.999) return 1.0;
        double start = def.range * 0.5;
        if (dist <= start) return 1.0;
        double t = Math.min(1.0, (dist - start) / Math.max(0.001, def.range - start));
        return 1.0 - (1.0 - def.falloffMin) * t;
    }

    private static void drawTracer(World w, Location eye, Vector dir, double length) {
        for (double d = 1.5; d < length; d += 2.0) {
            Location at = eye.clone().add(dir.clone().multiply(d));
            w.spawnParticle(Particle.ELECTRIC_SPARK, at, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ перезарядка

    /** Игрок нажал F с оружием в руке. */
    public void requestReload(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        WeaponDef def = items().weapon(held);
        if (def == null || !def.isGun()) return;
        startReload(p, held, def, Time.nowMs());
    }

    private void startReload(Player p, ItemStack held, WeaponDef def, long now) {
        UUID id = p.getUniqueId();
        if (reloads.containsKey(id) || !def.enabled) return;
        if (!p.hasPermission("kazanweapons.use")) return;
        if (items().magazine(held) >= def.magazineSize) {
            plugin.messages().actionBar(p, "gun.mag-full");
            return;
        }
        if (ammo().count(p, def.ammoType) <= 0) {
            plugin.messages().actionBar(p, "gun.no-ammo");
            return;
        }
        String uid = items().uid(held);
        if (uid == null) return;
        trigger.remove(id);
        reloads.put(id, new Reload(def.id, uid, now, now + def.reloadMs));
        SoundSpec start = def.sound("reload-start");
        if (start != null) start.play(p.getWorld(), p.getLocation());
    }

    public void tickReloads(long now) {
        if (reloads.isEmpty()) return;
        Iterator<Map.Entry<UUID, Reload>> it = reloads.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Reload> e = it.next();
            Reload r = e.getValue();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            ItemStack held = p.getInventory().getItemInMainHand();
            WeaponDef def = items().weapon(held);
            if (def == null || !def.id.equals(r.weaponId()) || !r.uid().equals(items().uid(held))) {
                it.remove();
                plugin.messages().actionBar(p, "gun.reload-cancel");
                continue;
            }
            if (now < r.endMs()) continue;
            it.remove();
            finishReload(p, held, def);
        }
    }

    private void finishReload(Player p, ItemStack held, WeaponDef def) {
        int mag = items().magazine(held);
        int need = def.magazineSize - mag;
        int taken = need > 0 ? ammo().take(p, def.ammoType, need) : 0;
        if (taken <= 0) {
            plugin.messages().actionBar(p, "gun.no-ammo");
            return;
        }
        items().setMagazine(held, mag + taken);
        p.getInventory().setItemInMainHand(held);
        SoundSpec end = def.sound("reload-end");
        if (end != null) end.play(p.getWorld(), p.getLocation());
    }

    public void cancelReload(Player p, boolean notify) {
        UUID id = p.getUniqueId();
        trigger.remove(id);
        if (reloads.remove(id) != null && notify) {
            plugin.messages().actionBar(p, "gun.reload-cancel");
        }
    }

    /** Полная очистка состояния игрока (выход, смерть). */
    public void cleanup(UUID id) {
        nextShot.remove(id);
        trigger.remove(id);
        reloads.remove(id);
    }

    public void clearAll() {
        nextShot.clear();
        trigger.clear();
        reloads.clear();
    }
}
