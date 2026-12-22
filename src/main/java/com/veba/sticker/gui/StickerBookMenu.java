package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class StickerBookMenu {

    private final StickerPlugin plugin;
    private final Player player;
    private final Map<String, Integer> categoryPageMap = new LinkedHashMap<>();

    private static final TextColor WA_DARK_GREEN = TextColor.color(0x07, 0x5E, 0x54);
    private static final TextColor WA_TEAL = TextColor.color(0x12, 0x8C, 0x7E);
    private static final TextColor WA_LIGHT_GREEN = TextColor.color(0x25, 0xD3, 0x66);

    public StickerBookMenu(@NotNull StickerPlugin plugin, @NotNull Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    private String msg(String path, String def) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getRawMessage(player, path, def);
        }
        return def;
    }

    /**
     * Builds and opens the authentic WhatsApp-style flippable Sticker Catalog.
     */
    public void open() {
        List<Component> pages = new ArrayList<>();

        // Calculate page index mapping
        int currentOffset = 2; // Category pages start at page 2
        for (StickerCategory cat : plugin.getStickerManager().getStickerCategories()) {
            List<Sticker> stks = plugin.getStickerManager().getStickersOnlyByCategory(cat.getId());
            if (!stks.isEmpty()) {
                categoryPageMap.put(cat.getId(), currentOffset);
                int pagesForCat = (int) Math.ceil((double) stks.size() / 6.0);
                currentOffset += Math.max(1, pagesForCat);
            }
        }
        int recentsPageNum = currentOffset;

        // Page 1: Cover & Index Page (Table of Contents)
        pages.add(buildCoverPage(recentsPageNum));

        // Category Pages
        for (StickerCategory category : plugin.getStickerManager().getStickerCategories()) {
            List<Sticker> stickers = plugin.getStickerManager().getStickersOnlyByCategory(category.getId());
            if (stickers.isEmpty()) continue;

            int perPage = 6;
            int totalCategoryPages = (int) Math.ceil((double) stickers.size() / perPage);

            for (int p = 0; p < totalCategoryPages; p++) {
                int start = p * perPage;
                int end = Math.min(start + perPage, stickers.size());
                List<Sticker> pageStickers = stickers.subList(start, end);
                pages.add(buildCategoryPage(category, pageStickers, p + 1, totalCategoryPages, recentsPageNum));
            }
        }

        // Favorites & Recents Page
        pages.add(buildFavoritesAndRecentsPage(recentsPageNum));

        Book book = Book.book(
                Component.text("WhatsApp Stickers"),
                Component.text("VebaStickers"),
                pages
        );

        try {
            player.openBook(book);
            com.veba.sticker.util.SoundUtil.playPageTurn(player);
        } catch (Throwable t) {
            // Safe fallback on legacy Bukkit / Spigot where openBook(Book) is unavailable
            new StickerMenu(plugin, player, null, 0).open();
        }
    }

    private Component buildCoverPage(int recentsPage) {
        TextComponent.Builder builder = Component.text();

        builder.append(Component.text(msg("book.title", " WhatsApp Stickers\n")).color(WA_DARK_GREEN).decorate(TextDecoration.BOLD));
        builder.append(ColorUtil.parse(msg("book.catalog", "<dark_gray>Mobile / Sticker Catalog</dark_gray>"))).append(Component.newline());
        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());
        builder.append(ColorUtil.parse(msg("book.packs", "<gold><b>Packs:</b></gold>"))).append(Component.newline());

        int num = 1;
        for (StickerCategory cat : plugin.getStickerManager().getStickerCategories()) {
            List<Sticker> stks = plugin.getStickerManager().getStickersOnlyByCategory(cat.getId());
            if (stks.isEmpty()) continue;
            int unlocked = 0;
            for (Sticker s : stks) {
                if (plugin.getPermissionManager().canUseSticker(player, s)) {
                    unlocked++;
                }
            }

            int targetPage = categoryPageMap.getOrDefault(cat.getId(), 2);
            Component catParsed = ColorUtil.parse(cat.getName());

            TextComponent catRow = Component.text()
                    .append(Component.text(" " + num + ". ").color(WA_TEAL).decorate(TextDecoration.BOLD))
                    .append(catParsed)
                    .append(Component.text(" [" + unlocked + "/" + stks.size() + "]").color(NamedTextColor.DARK_GRAY))
                    .hoverEvent(HoverEvent.showText(Component.text(msg("book.open-pack", "» Open Pack: ")).color(NamedTextColor.YELLOW).append(catParsed)))
                    .clickEvent(ClickEvent.changePage(targetPage))
                    .build();

            builder.append(catRow).append(Component.newline());
            num++;
        }

        // Recents button
        TextComponent recentsBtn = Component.text()
                .append(Component.text(" ⭐ ").color(NamedTextColor.GOLD))
                .append(Component.text(msg("book.recents", "Recently Used")).color(WA_TEAL).decorate(TextDecoration.BOLD))
                .hoverEvent(HoverEvent.showText(Component.text(msg("book.view-recents", "» View recently used stickers")).color(NamedTextColor.AQUA)))
                .clickEvent(ClickEvent.changePage(recentsPage))
                .build();
        builder.append(recentsBtn).append(Component.newline());

        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());
        builder.append(ColorUtil.parse(msg("book.nav-hint", "<dark_gray>Tap the bottom tabs or buttons to navigate!</dark_gray>")));

        return builder.build();
    }

    private Component buildCategoryPage(StickerCategory category, List<Sticker> stickers, int pageNum, int totalPages, int recentsPage) {
        TextComponent.Builder builder = Component.text();

        // 1. WhatsApp Top Header
        TextComponent topBar = Component.text()
                .append(Component.text(" [🏠] ").color(WA_TEAL).hoverEvent(HoverEvent.showText(Component.text(msg("book.main-index", "Main Index")).color(NamedTextColor.YELLOW))).clickEvent(ClickEvent.changePage(1)))
                .append(ColorUtil.parse(category.getName()))
                .append(Component.text(" (" + pageNum + "/" + totalPages + ")").color(NamedTextColor.DARK_GRAY))
                .build();

        builder.append(topBar).append(Component.newline());
        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());

        // 2. Stickers in Clean Non-Wrapping 2-Column Grid
        for (int i = 0; i < stickers.size(); i += 2) {
            Sticker s1 = stickers.get(i);
            Sticker s2 = (i + 1 < stickers.size()) ? stickers.get(i + 1) : null;

            TextComponent col1 = renderStickerPill(s1);
            builder.append(col1);

            if (s2 != null) {
                builder.append(Component.text(" "));
                TextComponent col2 = renderStickerPill(s2);
                builder.append(col2);
            }
            builder.append(Component.newline()).append(Component.newline());
        }

        // 3. WhatsApp Bottom Tab Bar
        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());
        builder.append(renderBottomTabBar(category.getId(), recentsPage));

        return builder.build();
    }

    private TextComponent renderStickerPill(Sticker sticker) {
        boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
        String glyph = !sticker.getUnicode().isEmpty() ? sticker.getUnicode() : "•";
        String plainName = ColorUtil.toPlainText(ColorUtil.parse(sticker.getName())).trim();
        String shortName = truncate(plainName, 6);

        TextComponent.Builder pill = Component.text();

        if (hasPerm) {
            pill.append(Component.text("[" + glyph + " " + shortName + "]")
                    .color(WA_DARK_GREEN)
                    .decorate(TextDecoration.BOLD));

            TextComponent hoverText = Component.text()
                    .append(ColorUtil.parse("✦ " + sticker.getName()))
                    .append(Component.newline())
                    .append(Component.text(msg("book.chat-code", "Chat Code: ")).color(NamedTextColor.GRAY))
                    .append(Component.text(sticker.getCode()).color(NamedTextColor.YELLOW))
                    .append(Component.newline())
                    .append(Component.text(msg("book.pack", "Pack: ")).color(NamedTextColor.GRAY))
                    .append(Component.text(sticker.getCategory()).color(NamedTextColor.AQUA))
                    .append(Component.newline())
                    .append(Component.text(msg("book.send-hint", "👉 Tap / Click: Send to Chat")).color(WA_LIGHT_GREEN))
                    .build();

            pill.hoverEvent(HoverEvent.showText(hoverText));
            pill.clickEvent(ClickEvent.runCommand("/sticker " + sticker.getId()));
        } else {
            pill.append(Component.text("[🔒 " + shortName + "]")
                    .color(NamedTextColor.RED)
                    .decorate(TextDecoration.STRIKETHROUGH));

            pill.hoverEvent(HoverEvent.showText(Component.text(msg("book.locked-hint", "You do not have permission for this sticker!")).color(NamedTextColor.RED)));
        }

        return pill.build();
    }

    private Component buildFavoritesAndRecentsPage(int recentsPage) {
        TextComponent.Builder builder = Component.text();

        builder.append(Component.text(" ⭐ " + msg("book.recents", "Recently Used") + "\n").color(WA_DARK_GREEN).decorate(TextDecoration.BOLD));
        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());

        List<String> rawRecents = plugin.getPlayerDataManager().getRecents(player.getUniqueId());
        List<Sticker> recents = new ArrayList<>();
        for (String id : rawRecents) {
            Sticker s = plugin.getStickerManager().getStickerById(id);
            if (s != null && s.isSticker()) recents.add(s);
        }

        if (recents.isEmpty()) {
            builder.append(ColorUtil.parse(msg("book.empty-recents", "<dark_gray>You haven't used any stickers yet.</dark_gray>"))).append(Component.newline());
            builder.append(ColorUtil.parse(msg("book.empty-recents-sub", "<gray>Tap a sticker in the catalog to share it in chat!</gray>"))).append(Component.newline());
            builder.append(Component.newline());
        } else {
            for (int i = 0; i < Math.min(recents.size(), 6); i += 2) {
                Sticker s1 = recents.get(i);
                Sticker s2 = (i + 1 < recents.size()) ? recents.get(i + 1) : null;

                if (s1 != null) {
                    builder.append(renderStickerPill(s1));
                }
                if (s2 != null) {
                    builder.append(Component.text(" "));
                    builder.append(renderStickerPill(s2));
                }
                builder.append(Component.newline()).append(Component.newline());
            }
        }

        builder.append(ColorUtil.parse("<gray>-------------------</gray>")).append(Component.newline());
        builder.append(renderBottomTabBar("recents", recentsPage));

        return builder.build();
    }

    /**
     * WhatsApp-style bottom icon tab bar rendered on every page.
     */
    private TextComponent renderBottomTabBar(String activeCatId, int recentsPage) {
        TextComponent.Builder bar = Component.text();

        // 1. Home
        bar.append(Component.text("[🏠]")
                .color(NamedTextColor.DARK_AQUA)
                .hoverEvent(HoverEvent.showText(Component.text(msg("book.main-index", "Main Index")).color(NamedTextColor.YELLOW)))
                .clickEvent(ClickEvent.changePage(1)));
        bar.append(Component.text(" "));

        // 2. Category Tab Icons
        int iconIndex = 1;
        for (Map.Entry<String, Integer> entry : categoryPageMap.entrySet()) {
            String catId = entry.getKey();
            int pageNum = entry.getValue();
            boolean isActive = catId.equalsIgnoreCase(activeCatId);

            String iconLabel = "[" + getCategoryShortIcon(catId, iconIndex) + "]";
            bar.append(Component.text(iconLabel)
                    .color(isActive ? WA_LIGHT_GREEN : NamedTextColor.GRAY)
                    .decorate(isActive ? TextDecoration.BOLD : TextDecoration.ITALIC)
                    .hoverEvent(HoverEvent.showText(Component.text(msg("book.open-pack", "Open Pack: ") + catId).color(NamedTextColor.YELLOW)))
                    .clickEvent(ClickEvent.changePage(pageNum)));
            bar.append(Component.text(" "));
            iconIndex++;
        }

        // 3. Recents Star
        boolean isRecentActive = "recents".equalsIgnoreCase(activeCatId);
        bar.append(Component.text("[⭐]")
                .color(isRecentActive ? WA_LIGHT_GREEN : NamedTextColor.GOLD)
                .hoverEvent(HoverEvent.showText(Component.text(msg("book.recents", "Recently Used")).color(NamedTextColor.AQUA)))
                .clickEvent(ClickEvent.changePage(recentsPage)));

        return bar.build();
    }

    private String getCategoryShortIcon(String catId, int fallbackIndex) {
        if (catId.toLowerCase().contains("meme")) return "😄";
        if (catId.toLowerCase().contains("vip")) return "👑";
        if (catId.toLowerCase().contains("server") || catId.toLowerCase().contains("sunucu")) return "🛡️";
        return "P" + fallbackIndex;
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        // Clean formatting tags if present
        String clean = text.replaceAll("<[^>]*>", "").replaceAll("§.", "").trim();
        if (clean.length() <= maxLen) return clean;
        return clean.substring(0, maxLen - 1) + ".";
    }
}
