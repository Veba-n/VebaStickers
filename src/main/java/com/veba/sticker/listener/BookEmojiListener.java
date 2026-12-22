package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.inventory.meta.BookMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal in-game integration: Replaces emoji codes inside books and quill pages.
 */
public class BookEmojiListener implements Listener {

    private final StickerPlugin plugin;
    private static final Pattern CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");

    public BookEmojiListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEditBook(PlayerEditBookEvent event) {
        if (!plugin.getConfig().getBoolean("integrations.books.enabled", true)) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.hasPermission("vebastickers.emoji.book") && !player.hasPermission("vebastickers.use")) {
            return;
        }

        // Security: Prevent banned players from using emojis in books
        if (plugin.getPlayerDataManager() != null && plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            return;
        }

        BookMeta meta = event.getNewBookMeta();
        List<String> pages = new ArrayList<>(meta.getPages());
        boolean modified = false;

        for (int i = 0; i < pages.size(); i++) {
            String page = pages.get(i);
            if (page == null || page.length() < 3) continue;
            int firstColon = page.indexOf(':');
            if (firstColon == -1 || firstColon == page.lastIndexOf(':')) continue;

            String replaced = replaceEmojiCodes(player, page);
            if (!page.equals(replaced)) {
                pages.set(i, replaced);
                modified = true;
            }
        }

        if (modified) {
            meta.setPages(pages);
            event.setNewBookMeta(meta);
        }
    }

    private String replaceEmojiCodes(Player player, String text) {
        Matcher matcher = CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String code = matcher.group();
            Sticker item = plugin.getStickerManager().getStickerByCode(code);
            if (item != null && item.isAllowedInBooks() && plugin.getPermissionManager().canUseSticker(player, item)) {
                String replacement = !item.getUnicode().isEmpty() ? item.getUnicode() :
                        (!item.getFallbackChar().isEmpty() ? item.getFallbackChar() : code);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(code));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
