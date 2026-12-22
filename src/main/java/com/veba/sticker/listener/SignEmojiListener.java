package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal in-game integration: Automatically converts emoji codes (:fire:, :star:)
 * typed on signs into custom font glyphs or Unicode characters.
 */
public class SignEmojiListener implements Listener {

    private final StickerPlugin plugin;
    private static final Pattern CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");

    public SignEmojiListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        if (!plugin.getConfig().getBoolean("integrations.signs.enabled", true)) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.hasPermission("vebastickers.emoji.sign") && !player.hasPermission("vebastickers.use")) {
            return;
        }

        // Security: Prevent banned players from using emojis on signs
        if (plugin.getPlayerDataManager() != null && plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            return;
        }

        boolean useFallback = plugin.getConfig().getBoolean("integrations.signs.use-fallback-char", false);

        for (int i = 0; i < 4; i++) {
            String line = event.getLine(i);
            if (line == null || line.length() < 3) continue;
            int firstColon = line.indexOf(':');
            if (firstColon == -1 || firstColon == line.lastIndexOf(':')) continue;

            String replaced = replaceEmojiCodes(player, line, useFallback);
            if (!line.equals(replaced)) {
                event.setLine(i, replaced);
            }
        }
    }

    private String replaceEmojiCodes(Player player, String text, boolean useFallback) {
        Matcher matcher = CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String code = matcher.group();
            Sticker item = plugin.getStickerManager().getStickerByCode(code);
            if (item != null && item.isAllowedOnSigns() && plugin.getPermissionManager().canUseSticker(player, item)) {
                String replacement;
                if (useFallback && !item.getFallbackChar().isEmpty()) {
                    replacement = item.getFallbackChar();
                } else if (!item.getUnicode().isEmpty()) {
                    replacement = item.getUnicode();
                } else {
                    replacement = code;
                }
                matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(code));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
