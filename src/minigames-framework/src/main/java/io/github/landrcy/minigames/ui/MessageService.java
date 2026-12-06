package io.github.landrcy.minigames.ui;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;

import java.time.Duration;

/**
 * Adventure MiniMessage helper for consistent server-side chat, titles, action bars, and sounds.
 */
public final class MessageService {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private String prefixRaw;

    public MessageService(String prefixRaw) {
        setPrefix(prefixRaw);
    }

    public void setPrefix(String prefixRaw) {
        this.prefixRaw = (prefixRaw == null || prefixRaw.isBlank())
                ? "<dark_gray>[<gold><bold>Minigames</bold></gold><dark_gray>] <gray>"
                : prefixRaw;
    }

    public Component parse(String miniMessageText) {
        return miniMessage.deserialize(miniMessageText);
    }

    public Component prefixed(String miniMessageText) {
        return miniMessage.deserialize(prefixRaw + miniMessageText);
    }

    public void send(Audience audience, String miniMessageText) {
        audience.sendMessage(prefixed(miniMessageText));
    }

    public void sendRaw(Audience audience, String miniMessageText) {
        audience.sendMessage(parse(miniMessageText));
    }

    public void sendActionBar(Audience audience, String miniMessageText) {
        audience.sendActionBar(parse(miniMessageText));
    }

    public void sendTitle(
            Audience audience,
            String titleMiniMessage,
            String subtitleMiniMessage,
            Duration fadeIn,
            Duration stay,
            Duration fadeOut
    ) {
        Title title = Title.title(
                parse(titleMiniMessage),
                parse(subtitleMiniMessage),
                Title.Times.times(fadeIn, stay, fadeOut)
        );
        audience.showTitle(title);
    }

    public void playSound(Audience audience, org.bukkit.Sound sound, float volume, float pitch) {
        audience.playSound(Sound.sound(sound, Sound.Source.MASTER, volume, pitch));
    }
}
