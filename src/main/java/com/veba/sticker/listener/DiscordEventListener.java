package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Listens to player events (join, quit, death, advancements) and forwards
 * notifications to Discord via DiscordWebhookManager when enabled.
 */
public class DiscordEventListener implements Listener {

    private final StickerPlugin plugin;

    public DiscordEventListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (plugin.getDiscordWebhookManager() != null) {
            plugin.getDiscordWebhookManager().sendJoinMessage(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (plugin.getDiscordWebhookManager() != null) {
            plugin.getDiscordWebhookManager().sendQuitMessage(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (plugin.getDiscordWebhookManager() != null && event.getEntity() != null) {
            plugin.getDiscordWebhookManager().sendDeathMessage(event.getEntity(), event.getDeathMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerAdvancement(PlayerAdvancementDoneEvent event) {
        if (plugin.getDiscordWebhookManager() == null) return;
        if (event.getAdvancement() == null || event.getAdvancement().getKey() == null) return;
        if (event.getAdvancement().getKey().getKey().startsWith("recipes/")) return;

        try {
            if (event.getAdvancement().getDisplay() != null) {
                net.kyori.adventure.text.Component titleComp = event.getAdvancement().getDisplay().title();
                String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(titleComp);
                
                String description = "";
                try {
                    net.kyori.adventure.text.Component descComp = event.getAdvancement().getDisplay().description();
                    if (descComp != null) {
                        description = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(descComp);
                    }
                } catch (Throwable ignored) {}

                String frameType = "Task";
                try {
                    if (event.getAdvancement().getDisplay().frame() != null) {
                        frameType = event.getAdvancement().getDisplay().frame().name();
                    }
                } catch (Throwable ignored) {}

                if (title != null && !title.isEmpty()) {
                    plugin.getDiscordWebhookManager().sendAdvancementMessage(event.getPlayer(), title, description, frameType);
                }
            }
        } catch (Throwable ignored) {
            // Older Bukkit/Paper API safety guard
        }
    }
}
