package ru.kazan.weapons.config;

import org.bukkit.configuration.file.FileConfiguration;
import ru.kazan.weapons.items.SoundSpec;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Снимок config.yml. Пересоздаётся при /kw reload. */
public final class Settings {
    public final boolean pvpEnabled;
    public final Set<String> pvpDisabledWorlds = new HashSet<>();
    public final boolean damageMobs;

    public final boolean signItems;
    public final double reachTolerance;
    public final long cooldownToleranceMs;
    public final int giveMaxAmount;

    public final boolean startLoaded;
    public final boolean autoReload;
    public final long holdGraceMs;
    public final double spreadSprint;
    public final double spreadSneak;
    public final double spreadAir;
    public final boolean recoil;
    public final SoundSpec hitSound;
    public final SoundSpec headshotSound;

    public final boolean tracers;
    public final boolean bloodParticles;
    public final boolean impactParticles;

    public final boolean hudEnabled;
    public final int hudInterval;

    public final boolean packEnabled;
    public final String packUrl;
    public final String packSha1;
    public final UUID packUuid;
    public final boolean packForce;
    public final int packDelayTicks;
    public final String packPrompt;

    public Settings(FileConfiguration c) {
        pvpEnabled = c.getBoolean("pvp.enabled", true);
        for (String w : c.getStringList("pvp.disabled-worlds")) pvpDisabledWorlds.add(w.toLowerCase(Locale.ROOT));
        damageMobs = c.getBoolean("pvp.damage-mobs", true);

        signItems = c.getBoolean("security.sign-items", true);
        reachTolerance = Math.max(0, c.getDouble("security.reach-tolerance", 0.6));
        cooldownToleranceMs = Math.max(0, c.getLong("security.cooldown-tolerance-ms", 40));
        giveMaxAmount = Math.max(1, c.getInt("give-max-amount", 64));

        startLoaded = c.getBoolean("guns.start-loaded", true);
        autoReload = c.getBoolean("guns.auto-reload", false);
        holdGraceMs = Math.max(100, c.getLong("guns.hold-grace-ms", 250));
        spreadSprint = c.getDouble("guns.spread-sprint", 1.8);
        spreadSneak = c.getDouble("guns.spread-sneak", 0.6);
        spreadAir = c.getDouble("guns.spread-air", 2.0);
        recoil = c.getBoolean("guns.recoil", false);
        hitSound = SoundSpec.parse(c.getString("guns.hit-sound", ""));
        headshotSound = SoundSpec.parse(c.getString("guns.headshot-sound", ""));

        tracers = c.getBoolean("effects.tracers", false);
        bloodParticles = c.getBoolean("effects.blood-particles", true);
        impactParticles = c.getBoolean("effects.impact-particles", true);

        hudEnabled = c.getBoolean("hud.enabled", true);
        hudInterval = Math.max(1, c.getInt("hud.interval-ticks", 3));

        packEnabled = c.getBoolean("resource-pack.enabled", false);
        packUrl = c.getString("resource-pack.url", "").trim();
        packSha1 = c.getString("resource-pack.sha1", "").trim();
        UUID u;
        try {
            u = UUID.fromString(c.getString("resource-pack.uuid", ""));
        } catch (IllegalArgumentException ex) {
            u = UUID.fromString("7c0b0b3e-5d6a-4c52-9a3f-1d2b8e4f6a90");
        }
        packUuid = u;
        packForce = c.getBoolean("resource-pack.force", false);
        packDelayTicks = Math.max(1, c.getInt("resource-pack.delay-ticks", 20));
        packPrompt = c.getString("resource-pack.prompt", "");
    }
}
