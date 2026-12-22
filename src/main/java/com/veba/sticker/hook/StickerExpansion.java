package com.veba.sticker.hook;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Enterprise PlaceholderAPI expansion for VebaStickers & Emojis.
 * Exposes glyphs, fallback characters, permission checks, and statistics
 * to TAB lists, scoreboards, holograms, DeluxeMenus, and chat formats.
 */
public class StickerExpansion extends PlaceholderExpansion {

    private final StickerPlugin plugin;
    private final String customIdentifier;

    public StickerExpansion(StickerPlugin plugin, String identifier) {
        this.plugin = plugin;
        this.customIdentifier = identifier;
    }

    public StickerExpansion(StickerPlugin plugin) {
        this(plugin, "vebastickers");
    }

    @Override
    @NotNull
    public String getIdentifier() {
        return customIdentifier;
    }

    @Override
    @NotNull
    public String getAuthor() {
        return "Veba";
    }

    @Override
    @NotNull
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        String lower = params.toLowerCase();

        // 1. Direct Emoji Glyph Request: %vebastickers_emoji_<id>% or %veba_emoji_<id>%
        if (lower.startsWith("emoji_")) {
            String id = lower.substring("emoji_".length());
            Sticker emoji = plugin.getStickerManager().getStickerById(id);
            if (emoji != null) {
                // If viewer has pack loaded or request is server-side, return HD glyph
                return emoji.getUnicode();
            }
            return "";
        }

        // 2. Direct Sticker Glyph Request: %vebastickers_sticker_<id>%
        if (lower.startsWith("sticker_")) {
            String id = lower.substring("sticker_".length());
            Sticker sticker = plugin.getStickerManager().getStickerById(id);
            if (sticker != null) {
                return sticker.getUnicode();
            }
            return "";
        }

        // 3. Fallback Native Unicode Character: %vebastickers_fallback_<id>%
        if (lower.startsWith("fallback_")) {
            String id = lower.substring("fallback_".length());
            Sticker item = plugin.getStickerManager().getStickerById(id);
            if (item != null && !item.getFallbackChar().isEmpty()) {
                return item.getFallbackChar();
            }
            return "";
        }

        // 4. Code lookup: %vebastickers_code_:fire:% or %vebastickers_code_fire%
        if (lower.startsWith("code_")) {
            String rawCode = lower.substring("code_".length());
            if (!rawCode.startsWith(":")) rawCode = ":" + rawCode;
            if (!rawCode.endsWith(":")) rawCode = rawCode + ":";
            Sticker item = plugin.getStickerManager().getStickerByCode(rawCode);
            if (item != null) {
                return item.getUnicode();
            }
            return "";
        }

        // 5. Permission Check: %vebastickers_has_<id>%
        if (lower.startsWith("has_")) {
            String id = lower.substring("has_".length());
            Sticker item = plugin.getStickerManager().getStickerById(id);
            if (item != null && player != null) {
                return plugin.getPermissionManager().canUseSticker(player, item) ? "true" : "false";
            }
            return "false";
        }

        // 6. Global Counts
        if (lower.equals("total")) {
            return String.valueOf(plugin.getStickerManager().getAllStickers().size());
        }
        if (lower.equals("total_emojis")) {
            return String.valueOf(plugin.getStickerManager().getAllEmojis().size());
        }
        if (lower.equals("total_stickers")) {
            return String.valueOf(plugin.getStickerManager().getAllStickersOnly().size());
        }
        if (lower.equals("categories_count")) {
            return String.valueOf(plugin.getStickerManager().getCategories().size());
        }

        // Player specific stats
        if (player == null) {
            return "";
        }

        if (lower.equals("favorites_count")) {
            return String.valueOf(plugin.getPlayerDataManager().getFavorites(player.getUniqueId()).size());
        }

        if (lower.equals("recents_count")) {
            return String.valueOf(plugin.getPlayerDataManager().getRecents(player.getUniqueId()).size());
        }

        if (lower.equals("sound_status")) {
            return plugin.isSoundEnabled(player.getUniqueId()) ? "§aEnabled" : "§cDisabled";
        }

        if (lower.equals("view_mode")) {
            return plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId());
        }

        if (lower.equals("unlocked_count")) {
            Collection<Sticker> all = plugin.getStickerManager().getAllStickers();
            long unlocked = all.stream().filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();
            return String.valueOf(unlocked);
        }

        if (lower.equals("unlocked_emojis")) {
            long unlocked = plugin.getStickerManager().getAllEmojis().stream()
                    .filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();
            return String.valueOf(unlocked);
        }

        if (lower.equals("unlocked_stickers")) {
            long unlocked = plugin.getStickerManager().getAllStickersOnly().stream()
                    .filter(s -> plugin.getPermissionManager().canUseSticker(player, s)).count();
            return String.valueOf(unlocked);
        }

        return null;
    }
}
