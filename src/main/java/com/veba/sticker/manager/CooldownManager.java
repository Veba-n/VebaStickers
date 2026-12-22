package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CooldownManager {

    private final StickerPlugin plugin;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public CooldownManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Checks if the player is currently under sticker cooldown.
     *
     * @param player Target player
     * @return true if cooldown is active, false otherwise
     */
    public boolean isOnCooldown(@NotNull Player player) {
        if (plugin.getPermissionManager().hasCooldownBypass(player)) {
            return false;
        }

        UUID uuid = player.getUniqueId();
        Long lastUse = cooldowns.get(uuid);
        if (lastUse == null) {
            return false;
        }

        double cooldownSeconds = plugin.getConfigManager().getCooldownSeconds();
        long cooldownMillis = (long) (cooldownSeconds * 1000L);
        long elapsed = System.currentTimeMillis() - lastUse;

        if (elapsed >= cooldownMillis) {
            cooldowns.remove(uuid);
            return false;
        }

        return true;
    }

    /**
     * Returns remaining cooldown in seconds with one decimal precision.
     */
    public double getRemainingSeconds(@NotNull Player player) {
        UUID uuid = player.getUniqueId();
        Long lastUse = cooldowns.get(uuid);
        if (lastUse == null) {
            return 0.0;
        }

        double cooldownSeconds = plugin.getConfigManager().getCooldownSeconds();
        long cooldownMillis = (long) (cooldownSeconds * 1000L);
        long elapsed = System.currentTimeMillis() - lastUse;
        long remainingMillis = cooldownMillis - elapsed;

        if (remainingMillis <= 0) {
            return 0.0;
        }

        return Math.round((remainingMillis / 1000.0) * 10.0) / 10.0;
    }

    /**
     * Applies cooldown to the player starting now.
     */
    public void applyCooldown(@NotNull Player player) {
        if (plugin.getPermissionManager().hasCooldownBypass(player)) {
            return;
        }
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    /**
     * Resets a player's cooldown.
     */
    public void resetCooldown(@NotNull UUID uuid) {
        cooldowns.remove(uuid);
    }

    /**
     * Clears all cooldowns (e.g. on plugin reload).
     */
    public void clearAll() {
        cooldowns.clear();
    }
}
