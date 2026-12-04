package ru.kazan.weapons.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.kazan.weapons.KazanWeapons;
import ru.kazan.weapons.utils.Text;

import java.util.List;

/** Тексты из messages.yml (MiniMessage). */
public final class Messages {
    private final KazanWeapons plugin;
    private final MiniMessage mm = Text.mm();
    private YamlConfiguration yaml;

    public Messages(KazanWeapons plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.yaml = plugin.cfg().yaml("messages.yml");
    }

    public Component component(String key, TagResolver... resolvers) {
        String raw = yaml.getString(key);
        if (raw == null) raw = "<red>[нет сообщения: " + key + "]";
        return mm.deserialize(raw, resolvers);
    }

    public Component prefixed(String key, TagResolver... resolvers) {
        return component("prefix").append(component(key, resolvers));
    }

    public void send(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(prefixed(key, resolvers));
    }

    public void sendPlain(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(component(key, resolvers));
    }

    public void sendList(CommandSender to, String key) {
        List<String> lines = yaml.getStringList(key);
        for (String line : lines) to.sendMessage(mm.deserialize(line));
    }

    public void actionBar(Player to, String key, TagResolver... resolvers) {
        to.sendActionBar(component(key, resolvers));
    }
}
