package com.veba.sticker.util;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enterprise standalone placeholder resolver.
 * - Bridges to PlaceholderAPI when installed.
 * - Seamlessly resolves vanilla, Bukkit, Scoreboard, and internal VebaStickers
 *   placeholders when PlaceholderAPI is NOT present (Zero-Dependency mode).
 */
public final class PlaceholderUtil {

    private static final boolean PAPI_AVAILABLE;
    private static final Pattern INTERNAL_PLACEHOLDER_PATTERN = Pattern.compile("%(?:vebastickers|veba)_([a-zA-Z0-9_]+)%");

    static {
        boolean papi = false;
        try {
            Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            papi = true;
        } catch (Throwable ignored) {
            papi = false;
        }
        PAPI_AVAILABLE = papi;
    }

    private PlaceholderUtil() {}

    public static boolean isPlaceholderApiAvailable() {
        if (!PAPI_AVAILABLE) return false;
        try {
            return Bukkit.getServer() != null 
                    && Bukkit.getPluginManager() != null 
                    && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        } catch (Throwable ignored) {
            return false;
        }
    }

    @NotNull
    public static String resolve(@Nullable Player player, @NotNull String text, @NotNull StickerPlugin plugin) {
        if (text == null || text.isEmpty() || !text.contains("%")) {
            return text != null ? text : "";
        }

        String result = text;

        // 1. PlaceholderAPI delegation (if present)
        if (isPlaceholderApiAvailable() && player != null) {
            try {
                result = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, result);
            } catch (Throwable ignored) {}
        }

        // 2. Standalone vanilla Bukkit & Player placeholders
        if (player != null) {
            String ping = "0";
            try {
                ping = String.valueOf(player.getPing());
            } catch (Throwable ignored) {
                try {
                    Object handle = player.getClass().getMethod("getHandle").invoke(player);
                    ping = String.valueOf(handle.getClass().getField("ping").getInt(handle));
                } catch (Throwable ignored2) {}
            }

            result = result.replace("%player%", player.getName())
                    .replace("%player_name%", player.getName())
                    .replace("%player_displayname%", player.getDisplayName())
                    .replace("%player_uuid%", player.getUniqueId().toString())
                    .replace("%player_ping%", ping);

            if (plugin.getPermissionManager() != null) {
                result = result.replace("%prefix%", plugin.getPermissionManager().getPlayerPrefix(player))
                        .replace("%player_prefix%", plugin.getPermissionManager().getPlayerPrefix(player))
                        .replace("%suffix%", plugin.getPermissionManager().getPlayerSuffix(player))
                        .replace("%player_suffix%", plugin.getPermissionManager().getPlayerSuffix(player))
                        .replace("%group%", plugin.getPermissionManager().getPrimaryGroup(player))
                        .replace("%player_group%", plugin.getPermissionManager().getPrimaryGroup(player));
            }

            if (plugin.getEconomyManager() != null) {
                String balStr = String.format(Locale.US, "%.2f", plugin.getEconomyManager().getBalance(player));
                String ptsStr = String.valueOf(plugin.getEconomyManager().getPoints(player));
                result = result.replace("%balance%", balStr)
                        .replace("%player_balance%", balStr)
                        .replace("%vault_eco_balance%", balStr)
                        .replace("%points%", ptsStr)
                        .replace("%playerpoints_points%", ptsStr);
            }
        }

        // 3. Server info placeholders
        try {
            if (result.contains("%server_online%") && Bukkit.getServer() != null) {
                result = result.replace("%server_online%", String.valueOf(Bukkit.getOnlinePlayers().size()));
            }
            if (result.contains("%server_max_players%") && Bukkit.getServer() != null) {
                result = result.replace("%server_max_players%", String.valueOf(Bukkit.getMaxPlayers()));
            }
        } catch (Throwable ignored) {}

        // 4. Standalone VebaStickers internal placeholders (%vebastickers_...% and %veba_...%)
        if (result.contains("%vebastickers_") || result.contains("%veba_")) {
            result = resolveInternalPlaceholders(player, result, plugin);
        }

        return result;
    }

    private static String resolveInternalPlaceholders(@Nullable Player player, @NotNull String text, @NotNull StickerPlugin plugin) {
        String result = text;

        if (plugin.getStickerManager() == null) return result;

        // Global counts
        int totalAll = plugin.getStickerManager().getAllStickers().size();
        int totalEmojis = plugin.getStickerManager().getAllEmojis().size();
        int totalStickers = plugin.getStickerManager().getAllStickersOnly().size();
        int catCount = plugin.getStickerManager().getCategories().size();

        result = result.replace("%vebastickers_total%", String.valueOf(totalAll))
                .replace("%veba_total%", String.valueOf(totalAll))
                .replace("%vebastickers_total_emojis%", String.valueOf(totalEmojis))
                .replace("%veba_total_emojis%", String.valueOf(totalEmojis))
                .replace("%vebastickers_total_stickers%", String.valueOf(totalStickers))
                .replace("%veba_total_stickers%", String.valueOf(totalStickers))
                .replace("%vebastickers_categories_count%", String.valueOf(catCount))
                .replace("%veba_categories_count%", String.valueOf(catCount));

        if (player != null && plugin.getPlayerDataManager() != null) {
            result = result.replace("%vebastickers_favorites_count%", String.valueOf(plugin.getPlayerDataManager().getFavorites(player.getUniqueId()).size()))
                    .replace("%veba_favorites_count%", String.valueOf(plugin.getPlayerDataManager().getFavorites(player.getUniqueId()).size()))
                    .replace("%vebastickers_recents_count%", String.valueOf(plugin.getPlayerDataManager().getRecents(player.getUniqueId()).size()))
                    .replace("%veba_recents_count%", String.valueOf(plugin.getPlayerDataManager().getRecents(player.getUniqueId()).size()))
                    .replace("%vebastickers_sound_status%", plugin.isSoundEnabled(player.getUniqueId()) ? "§aEnabled" : "§cDisabled")
                    .replace("%veba_sound_status%", plugin.isSoundEnabled(player.getUniqueId()) ? "§aEnabled" : "§cDisabled")
                    .replace("%vebastickers_view_mode%", plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId()))
                    .replace("%veba_view_mode%", plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId()));

            if (result.contains("_unlocked")) {
                Collection<Sticker> all = plugin.getStickerManager().getAllStickers();
                long unlocked = all.stream().filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();
                long unlockedEmojis = plugin.getStickerManager().getAllEmojis().stream()
                        .filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();
                long unlockedStickers = plugin.getStickerManager().getAllStickersOnly().stream()
                        .filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();

                result = result.replace("%vebastickers_unlocked_count%", String.valueOf(unlocked))
                        .replace("%veba_unlocked_count%", String.valueOf(unlocked))
                        .replace("%vebastickers_unlocked_emojis%", String.valueOf(unlockedEmojis))
                        .replace("%veba_unlocked_emojis%", String.valueOf(unlockedEmojis))
                        .replace("%vebastickers_unlocked_stickers%", String.valueOf(unlockedStickers))
                        .replace("%veba_unlocked_stickers%", String.valueOf(unlockedStickers));
            }
        }

        // Dynamic item glyph / fallback / code resolvers
        if (result.contains("%vebastickers_") || result.contains("%veba_")) {
            Matcher m = INTERNAL_PLACEHOLDER_PATTERN.matcher(result);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String param = m.group(1).toLowerCase();
                String replacement = null;

                if (param.startsWith("emoji_")) {
                    String id = param.substring("emoji_".length());
                    Sticker emoji = plugin.getStickerManager().getStickerById(id);
                    if (emoji != null) replacement = emoji.getUnicode();
                } else if (param.startsWith("sticker_")) {
                    String id = param.substring("sticker_".length());
                    Sticker sticker = plugin.getStickerManager().getStickerById(id);
                    if (sticker != null) replacement = sticker.getUnicode();
                } else if (param.startsWith("fallback_")) {
                    String id = param.substring("fallback_".length());
                    Sticker item = plugin.getStickerManager().getStickerById(id);
                    if (item != null && !item.getFallbackChar().isEmpty()) replacement = item.getFallbackChar();
                } else if (param.startsWith("code_")) {
                    String rawCode = param.substring("code_".length());
                    if (!rawCode.startsWith(":")) rawCode = ":" + rawCode;
                    if (!rawCode.endsWith(":")) rawCode = rawCode + ":";
                    Sticker item = plugin.getStickerManager().getStickerByCode(rawCode);
                    if (item != null) replacement = item.getUnicode();
                } else if (param.startsWith("has_") && player != null) {
                    String id = param.substring("has_".length());
                    Sticker item = plugin.getStickerManager().getStickerById(id);
                    if (item != null) {
                        replacement = plugin.getPermissionManager().canUseSticker(player, item) ? "true" : "false";
                    }
                }

                if (replacement != null) {
                    m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                } else {
                    m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
                }
            }
            m.appendTail(sb);
            result = sb.toString();
        }

        return result;
    }
}
