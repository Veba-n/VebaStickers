package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.util.Map;

public class ResourcePackListener implements Listener {

    private final StickerPlugin plugin;

    public ResourcePackListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        com.veba.sticker.util.SchedulerUtil.runEntityLater(plugin, player, () -> {
            if (!player.isOnline()) return;

            // Apply standalone granted permissions
            if (plugin.getPermissionManager() != null) {
                plugin.getPermissionManager().applyPermissions(player);
            }

            // Update Vanilla 1.19+ and Paper client-side chat completions for emojis/stickers
            if (plugin.getStickerManager() != null) {
                plugin.getStickerManager().updatePlayerChatCompletions(player);
            }

            // Notify FloatingStickerManager so any active hologram is shown
            // to this new Java viewer (Bedrock players are skipped internally).
            plugin.getFloatingStickerManager().onPlayerJoin(player);

            // First OP / Admin login or post-update onboarding prompt
            if (plugin.getSetupManager() != null && plugin.getSetupManager().shouldPromptAdmin(player)) {
                plugin.getSetupManager().markVersionAcknowledged(player);
                com.veba.sticker.util.SchedulerUtil.runEntityLater(plugin, player, () -> {
                    if (player.isOnline()) {
                        plugin.getSetupManager().openWelcomeBook(player);
                        player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-welcome-prompt"));
                    }
                }, 10L);
            }

            if (!plugin.getConfigManager().isPackSendOnJoin()) return;

            boolean isBedrock = plugin.getGeyserHook() != null
                    && plugin.getGeyserHook().isBedrockPlayer(player);

            if (isBedrock) {
                java.util.UUID uuid = player.getUniqueId();
                String decision = plugin.getPlayerDataManager().getPackDecision(uuid);
                boolean remember = plugin.getPlayerDataManager().isPackPromptRemembered(uuid);
                boolean hasPrompted = plugin.getPlayerDataManager().hasPromptedPack(uuid);

                if ("DECLINED".equalsIgnoreCase(decision) && remember) {
                    // Bedrock player previously chose to skip texture pack
                    return;
                }

                if (decision != null && remember) {
                    // Bedrock player previously chose to enable pack
                    plugin.getResourcePackManager().markLoaded(uuid);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-bedrock-synced"));
                } else if (!hasPrompted || !remember) {
                    // First time or user wants to be prompted on Bedrock
                    plugin.getGeyserHook().openBedrockPackPrompt(player);
                } else {
                    plugin.getResourcePackManager().markLoaded(uuid);
                    plugin.getGeyserHook().openBedrockWelcomePrompt(player);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-bedrock-synced"));
                }
            } else {
                // Java Edition: check player decision
                java.util.UUID uuid = player.getUniqueId();
                String decision = plugin.getPlayerDataManager().getPackDecision(uuid);
                boolean remember = plugin.getPlayerDataManager().isPackPromptRemembered(uuid);
                boolean hasPrompted = plugin.getPlayerDataManager().hasPromptedPack(uuid);

                if ("DECLINED".equalsIgnoreCase(decision) && remember) {
                    // Player previously chose to skip texture pack
                    return;
                }

                if (decision != null && remember) {
                    // Player previously chose FULL_GUI or STICKERS_ONLY: send pack with cached SHA-1 (no prompt needed)
                    plugin.getResourcePackManager().sendPack(player, plugin.getConfigManager().isPackForce());
                } else if (!hasPrompted || !remember) {
                    // First time or user wants to be prompted: open elegant interactive setup menu
                    new com.veba.sticker.gui.PackPromptMenu(plugin, player).open();
                } else {
                    // Default fallback
                    plugin.getResourcePackManager().sendPack(player, plugin.getConfigManager().isPackForce());
                }
            }
        }, 40L);
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        boolean isBedrock = plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(player);

        // Bedrock players receive their pack via Geyser's native handshake.
        // Ignore any synthetic decline/fail events forwarded by the Geyser bridge.
        if (isBedrock) {
            plugin.getResourcePackManager().markLoaded(player.getUniqueId());
            return;
        }

        switch (event.getStatus()) {
            case ACCEPTED:
                plugin.getResourcePackManager().setStatus(
                        player.getUniqueId(),
                        com.veba.sticker.manager.ResourcePackManager.PackStatus.ACCEPTED);
                player.sendActionBar(
                        plugin.getLanguageManager().getMessageWithoutPrefix(player, "pack-loading-actionbar", null));
                break;

            case SUCCESSFULLY_LOADED:
                plugin.getResourcePackManager().markLoaded(player.getUniqueId());
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-loaded-success"));
                SoundUtil.playSound(player, 0.6f, 1.8f, "ENTITY_PLAYER_LEVELUP", "LEVEL_UP");
                break;

            case DECLINED:
                plugin.getResourcePackManager().setStatus(
                        player.getUniqueId(),
                        com.veba.sticker.manager.ResourcePackManager.PackStatus.DECLINED);
                if (!plugin.getConfigManager().isPackForce()) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-declined-warning"));
                }
                break;

            case FAILED_DOWNLOAD:
                plugin.getResourcePackManager().setStatus(
                        player.getUniqueId(),
                        com.veba.sticker.manager.ResourcePackManager.PackStatus.FAILED);
                String packUrl = plugin.getResourcePackManager().resolvePackUrl(player);
                plugin.getLogger().warning("[Pack] " + player.getName()
                        + " (" + player.getAddress() + ") failed to download the pack. URL: " + packUrl);
                player.sendMessage(plugin.getLanguageManager().getMessage(
                        player, "pack-failed-error", Map.of("url", packUrl)));
                break;

            default:
                break;
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        java.util.UUID uuid = event.getPlayer().getUniqueId();
        plugin.getCooldownManager().resetCooldown(uuid);
        plugin.getResourcePackManager().markUnloaded(uuid);
        if (plugin.getPermissionManager() != null) {
            plugin.getPermissionManager().removeAttachment(uuid);
        }
        if (plugin.getFloatingStickerManager() != null) {
            plugin.getFloatingStickerManager().removeHologram(uuid);
        }
    }
}
