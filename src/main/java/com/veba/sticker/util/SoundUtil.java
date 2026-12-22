package com.veba.sticker.util;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Universal Sound Compatibility Suite (MC 1.12.x - 1.21.x+).
 *
 * Resolves Sound enum differences across Minecraft versions with fallback chains,
 * preventing NoSuchFieldError and IllegalArgumentException on legacy or modern servers.
 */
public final class SoundUtil {

    private SoundUtil() {}

    /**
     * Attempts to play the first matching sound among candidate names.
     */
    public static void playSound(@Nullable Player player, @Nullable Location loc,
                                float volume, float pitch, @NotNull String... soundCandidates) {
        if (player == null) return;
        Location targetLoc = loc != null ? loc : player.getLocation();

        for (String candidate : soundCandidates) {
            if (candidate == null || candidate.isEmpty()) continue;

            // 1. Try matching Bukkit Sound enum
            try {
                Sound sound = Sound.valueOf(candidate.toUpperCase(Locale.ROOT));
                player.playSound(targetLoc, sound, volume, pitch);
                return;
            } catch (Throwable ignored) {}

            // 2. Try raw string sound name (Vanilla sound event identifier)
            try {
                String rawName = candidate.toLowerCase(Locale.ROOT).replace('_', '.');
                player.playSound(targetLoc, rawName, volume, pitch);
                return;
            } catch (Throwable ignored) {}
        }
    }

    public static void playSound(@Nullable Player player, float volume, float pitch, @NotNull String... soundCandidates) {
        if (player == null) return;
        playSound(player, player.getLocation(), volume, pitch, soundCandidates);
    }

    public static void playButtonClick(@Nullable Player player) {
        playSound(player, 0.8f, 1.2f, "UI_BUTTON_CLICK", "CLICK");
    }

    public static void playButtonNavClick(@Nullable Player player, float pitch) {
        playSound(player, 0.6f, pitch, "UI_BUTTON_CLICK", "CLICK");
    }

    public static void playLevelUp(@Nullable Player player) {
        playSound(player, 1.0f, 1.5f, "ENTITY_PLAYER_LEVELUP", "LEVEL_UP");
    }

    public static void playExpPickup(@Nullable Player player, float pitch) {
        playSound(player, 0.8f, pitch, "ENTITY_EXPERIENCE_ORB_PICKUP", "ORB_PICKUP");
    }

    public static void playNoteChime(@Nullable Player player, float volume, float pitch) {
        playSound(player, volume, pitch, "BLOCK_NOTE_BLOCK_CHIME", "BLOCK_NOTE_CHIME", "NOTE_CHIME");
    }

    public static void playNoteBass(@Nullable Player player, float volume, float pitch) {
        playSound(player, volume, pitch, "BLOCK_NOTE_BLOCK_BASS", "BLOCK_NOTE_BASS", "NOTE_BASS");
    }

    public static void playChestOpen(@Nullable Player player) {
        playSound(player, 0.7f, 1.2f, "BLOCK_CHEST_OPEN", "CHEST_OPEN");
    }

    public static void playChestLocked(@Nullable Player player) {
        playSound(player, 1.0f, 0.5f, "BLOCK_CHEST_LOCKED", "CHEST_CLOSE", "BLOCK_NOTE_BLOCK_BASS", "BLOCK_NOTE_BASS");
    }

    public static void playPageTurn(@Nullable Player player) {
        playSound(player, 0.8f, 1.2f, "ITEM_BOOK_PAGE_TURN", "UI_BUTTON_CLICK", "CLICK");
    }

    public static void playSpyglassOrSearch(@Nullable Player player) {
        playSound(player, 1.0f, 1.2f, "ITEM_SPYGLASS_USE", "ENTITY_EXPERIENCE_ORB_PICKUP", "ORB_PICKUP");
    }

    public static void playSuccessChallenge(@Nullable Player player) {
        playSound(player, 1.0f, 1.2f, "UI_TOAST_CHALLENGE_COMPLETE", "ENTITY_PLAYER_LEVELUP", "LEVEL_UP");
    }

    public static void playAnvilUse(@Nullable Player player) {
        playSound(player, 0.8f, 1.2f, "BLOCK_ANVIL_USE", "ANVIL_USE");
    }

    public static void playAnvilUse(@Nullable Player player, float volume, float pitch) {
        playSound(player, volume, pitch, "BLOCK_ANVIL_USE", "ANVIL_USE");
    }

    public static void playItemPickup(@Nullable Player player) {
        playSound(player, 0.8f, 1.5f, "ENTITY_ITEM_PICKUP", "ITEM_PICKUP");
    }

    public static void playLightningThunder(@Nullable Player player) {
        playSound(player, 0.5f, 1.5f, "ENTITY_LIGHTNING_BOLT_THUNDER", "ENTITY_LIGHTNING_THUNDER", "AMBIENCE_THUNDER");
    }

    public static void playBeaconActivate(@Nullable Player player) {
        playSound(player, 1.0f, 1.2f, "BLOCK_BEACON_ACTIVATE");
    }
}
