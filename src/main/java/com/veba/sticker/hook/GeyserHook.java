package com.veba.sticker.hook;

import com.veba.sticker.StickerPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.geysermc.geyser.api.event.EventRegistrar;

import java.util.UUID;

public class GeyserHook {

    private final StickerPlugin plugin;
    private boolean floodgateAvailable = false;
    private boolean geyserAvailable = false;

    public GeyserHook(StickerPlugin plugin) {
        this.plugin = plugin;
        checkAvailability();
    }

    private void checkAvailability() {
        try {
            if (Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
                Class.forName("org.geysermc.floodgate.api.FloodgateApi");
                floodgateAvailable = true;
                plugin.getLogger().info("[Hook] Floodgate (Bedrock) detected and integrated successfully!");
            }
        } catch (Throwable ignored) {
            floodgateAvailable = false;
        }

        try {
            if (Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot") || Bukkit.getPluginManager().isPluginEnabled("Geyser")) {
                Class.forName("org.geysermc.geyser.api.GeyserApi");
                Class.forName("org.geysermc.geyser.api.event.EventRegistrar");
                geyserAvailable = true;
                plugin.getLogger().info("[Hook] GeyserMC (Bedrock) detected and integrated successfully!");
                registerGeyserEvents();
            }
        } catch (Throwable ignored) {
            geyserAvailable = false;
        }
    }

    private void registerGeyserEvents() {
        if (!geyserAvailable) return;
        try {
            GeyserEventListener.register(plugin, this);
        } catch (Throwable t) {
            plugin.getLogger().warning("[Hook] Could not register Geyser Emote listener: " + t.getMessage());
        }
    }

    /**
     * Inner class implementing EventRegistrar to prevent NoClassDefFoundError
     * when Geyser API is not present on the server classpath.
     */
    private static class GeyserEventListener implements EventRegistrar {
        static void register(StickerPlugin plugin, GeyserHook hook) {
            org.geysermc.geyser.api.GeyserApi.api().eventBus().subscribe(
                new GeyserEventListener(),
                org.geysermc.geyser.api.event.bedrock.ClientEmoteEvent.class,
                event -> {
                    UUID uuid = event.connection().playerUuid();
                    Player player = Bukkit.getPlayer(uuid);
                    if (player == null && event.connection().name() != null) {
                        player = Bukkit.getPlayerExact(event.connection().name());
                    }
                    if (player != null && player.isOnline()) {
                        if (plugin.getConfigManager() != null && (!plugin.getConfigManager().isShortcutsEnabled() || !plugin.getConfigManager().isShortcutsBedrockEmote())) {
                            return;
                        }
                        Player finalPlayer = player;
                        plugin.getLogger().info("[Hook] Bedrock Sticker button clicked: " + finalPlayer.getName() + " -> Opening form...");
                        com.veba.sticker.util.SchedulerUtil.runEntity(plugin, finalPlayer, () -> hook.openBedrockMainMenu(finalPlayer));
                    }
                }
            );
            plugin.getLogger().info("[Hook] Geyser Emote listener successfully activated!");
        }
    }

    /**
     * Checks if a player is connected from Bedrock Edition (Mobile/Console/Win10).
     */
    public boolean isBedrockPlayer(Player player) {
        if (player == null) return false;
        UUID uuid = player.getUniqueId();

        if (floodgateAvailable) {
            if (checkFloodgatePlayer(uuid)) {
                return true;
            }
        }

        if (geyserAvailable) {
            if (checkGeyserPlayer(uuid)) {
                return true;
            }
        }

        // Fallback: Check if UUID starts with 00000000 (Geyser default offline/floodgate pattern)
        if (uuid.toString().startsWith("00000000-0000-0000-")) {
            return true;
        }

        // Fallback: check if player name starts with floodgate prefix (e.g. .)
        return player.getName().startsWith(".");
    }

    private boolean checkFloodgatePlayer(UUID uuid) {
        try {
            return org.geysermc.floodgate.api.FloodgateApi.getInstance().isFloodgatePlayer(uuid);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean checkGeyserPlayer(UUID uuid) {
        try {
            return org.geysermc.geyser.api.GeyserApi.api().isBedrockPlayer(uuid);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Opens a native Bedrock Form UI for mobile/touchscreen players.
     */
    public boolean openBedrockMainMenu(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (!floodgateAvailable && !geyserAvailable) {
            return false;
        }

        try {
            return new GeyserFormService(plugin).openMainMenu(player);
        } catch (Throwable t) {
            plugin.getLogger().warning("Error opening Bedrock form: " + t.getMessage());
            return false;
        }
    }

    /**
     * Opens an interactive resource pack confirmation prompt form for Bedrock/Mobile players.
     */
    public boolean openBedrockPackPrompt(Player player) {
        if (!floodgateAvailable && !geyserAvailable) {
            return false;
        }

        if (!isBedrockPlayer(player)) {
            return false;
        }

        try {
            return new GeyserFormService(plugin).openPackPromptForm(player);
        } catch (Throwable t) {
            plugin.getLogger().warning("Error opening Bedrock pack prompt form: " + t.getMessage());
            return false;
        }
    }

    /**
     * Opens a welcome / sticker pack prompt form for Bedrock players on join or request.
     */
    public boolean openBedrockWelcomePrompt(Player player) {
        if (!floodgateAvailable && !geyserAvailable) {
            return false;
        }

        if (!isBedrockPlayer(player)) {
            return false;
        }

        try {
            return new GeyserFormService(plugin).openWelcomePrompt(player);
        } catch (Throwable t) {
            plugin.getLogger().warning("Error opening Bedrock welcome prompt form: " + t.getMessage());
            return false;
        }
    }

    /**
     * Opens a rich sticker detail inspection form for Bedrock players.
     */
    public boolean openBedrockStickerDetails(Player player, com.veba.sticker.model.Sticker sticker) {
        if (!floodgateAvailable && !geyserAvailable) {
            return false;
        }
        if (!isBedrockPlayer(player)) {
            return false;
        }
        try {
            return new GeyserFormService(plugin).openStickerDetails(player, sticker);
        } catch (Throwable t) {
            plugin.getLogger().warning("Error opening Bedrock sticker detail form: " + t.getMessage());
            return false;
        }
    }

    public boolean isFloodgateAvailable() {
        return floodgateAvailable;
    }

    public boolean isGeyserAvailable() {
        return geyserAvailable;
    }
}
