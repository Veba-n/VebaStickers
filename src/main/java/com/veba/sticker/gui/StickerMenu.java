package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class StickerMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private final String selectedCategory; // null = all, "favorites", "recents", or categoryId
    private final int page;
    private final boolean isGridMode;
    private Inventory inventory;

    private final Map<Integer, Object> slotActions = new HashMap<>();

    // 3x3 Mega Vitrin Slot Coordinates (2 Mega Stickers per page)
    private static final int[] LEFT_3X3_SLOTS = {
            10, 11, 12,
            19, 20, 21,
            28, 29, 30
    };

    private static final int[] RIGHT_3X3_SLOTS = {
            14, 15, 16,
            23, 24, 25,
            32, 33, 34
    };

    // 28-Slot WhatsApp Grid Mode Slots
    private static final int[] GRID_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public StickerMenu(@NotNull StickerPlugin plugin, @NotNull Player player, @Nullable String selectedCategory, int page) {
        this.plugin = plugin;
        this.player = player;
        this.selectedCategory = selectedCategory;
        this.page = Math.max(0, page);
        String pref = plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId());
        // Default to GRID mode for fast, rich WhatsApp multi-sticker browsing if not explicitly set to MEGA
        this.isGridMode = !"MEGA".equalsIgnoreCase(pref);
        String packDec = plugin.getPlayerDataManager().getPackDecision(player.getUniqueId());
        this.isModernGui = "FULL_GUI".equalsIgnoreCase(packDec);
    }

    private final boolean isModernGui;

    private String msg(String path, String def) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getRawMessage(player, path, def);
        }
        return def;
    }

    private List<String> msgList(String path, List<String> def) {
        if (plugin.getLanguageManager() != null) {
            List<String> list = plugin.getLanguageManager().getRawList(player, path);
            if (list != null && !list.isEmpty()) return list;
        }
        return def;
    }

    public void open() {
        String categoryName = msg("gui.tab-all-title", "Catalog");
        if ("favorites".equalsIgnoreCase(selectedCategory)) {
            categoryName = msg("gui.tab-favorites-title", "Favorites ⭐");
        } else if ("recents".equalsIgnoreCase(selectedCategory)) {
            categoryName = msg("gui.tab-recents-title", "Recent ⏱");
        } else if (selectedCategory != null) {
            com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(selectedCategory);
            if (cat != null) {
                categoryName = plugin.getLanguageManager().getLocalizedCategoryName(player, cat.getId());
            } else {
                categoryName = selectedCategory;
            }
        }
        String defaultTitle = "<gradient:#FF5555:#FFAA00><b>Stickers</b></gradient> <dark_gray>»</dark_gray> <gray>" + categoryName + "</gray>";
        String titleRaw = msg("gui.title", defaultTitle);
        if (!isGridMode) {
            // Prepend pixel-perfect 176x222 backdrop overlay glyph for vanilla clients
            titleRaw = "<white>\uF808\uEE01\uF8F0</white>" + titleRaw;
        }
        Component title = ColorUtil.parseGuiText(titleRaw);
        this.inventory = com.veba.sticker.util.MenuUtil.createInventory(this, 54, title);

        fillBackground();
        renderTopNavigation();
        if (isGridMode) {
            renderGridStickers();
        } else {
            renderMega3x3Stickers();
        }
        renderBottomNavigation();

        player.openInventory(inventory);
    }

    private void fillBackground() {
        // When in Modern GUI mode, leave empty slots as natural AIR so the custom chest texture
        // background shows cleanly without covering slots with paper icons.
        // In classic mode, use standard dark stained glass panes.
        if (!isModernGui) {
            ItemStack bg = com.veba.sticker.util.ItemUtil.createPane("BLACK", " ");
            for (int i = 0; i < 54; i++) {
                inventory.setItem(i, bg);
            }
        }
    }

    private void renderTopNavigation() {
        // Slot 0: All Stickers
        boolean isAll = selectedCategory == null || "all".equalsIgnoreCase(selectedCategory);
        Material mAll = isModernGui ? Material.PAPER : Material.NETHER_STAR;
        int cmdAll = isModernGui ? 90001 : 0;
        inventory.setItem(0, createGuiItem(
                mAll,
                msg("gui.tab-all", "<gradient:#FF5555:#FFAA00><b>✦ All Stickers ✦</b></gradient>"),
                Collections.singletonList(isAll ? msg("gui.tab-selected", "<green>✔ Selected Tab</green>") : msg("gui.tab-all-lore", "<gray>Browse all stickers.</gray>")),
                isAll,
                cmdAll
        ));
        slotActions.put(0, "category:all");

        // Slot 1: Favorites
        boolean isFav = "favorites".equalsIgnoreCase(selectedCategory);
        Material mFav = isModernGui ? Material.PAPER : Material.EMERALD;
        int cmdFav = isModernGui ? 90002 : 0;
        inventory.setItem(1, createGuiItem(
                mFav,
                msg("gui.tab-favorites", "<yellow><b>⭐ Favorites</b></yellow>"),
                Collections.singletonList(isFav ? msg("gui.tab-selected", "<green>✔ Selected Tab</green>") : msg("gui.tab-favorites-lore", "<gray>Your starred favorites.</gray>")),
                isFav,
                cmdFav
        ));
        slotActions.put(1, "category:favorites");

        // Slot 2: Recents
        boolean isRecent = "recents".equalsIgnoreCase(selectedCategory);
        Material mRec = isModernGui ? Material.PAPER : com.veba.sticker.util.ItemUtil.getClockMaterial();
        int cmdRec = isModernGui ? 90003 : 0;
        inventory.setItem(2, createGuiItem(
                mRec,
                msg("gui.tab-recents", "<aqua><b>🕒 Recently Used</b></aqua>"),
                Collections.singletonList(isRecent ? msg("gui.tab-selected", "<green>✔ Selected Tab</green>") : msg("gui.tab-recents-lore", "<gray>Recently sent stickers.</gray>")),
                isRecent,
                cmdRec
        ));
        slotActions.put(2, "category:recents");

        // Dynamic categories from slot 3 to 7 (ONLY sticker categories)
        int slot = 3;
        for (StickerCategory category : plugin.getStickerManager().getStickerCategories()) {
            if (slot > 7) break;

            List<Sticker> stks = plugin.getStickerManager().getStickersOnlyByCategory(category.getId());
            if (stks.isEmpty()) continue;

            boolean isSelected = selectedCategory != null && selectedCategory.equalsIgnoreCase(category.getId());
            int unlocked = 0;
            for (Sticker s : stks) {
                if (plugin.getPermissionManager().canUseSticker(player, s)) {
                    unlocked++;
                }
            }

            String catName = plugin.getLanguageManager().getLocalizedCategoryName(player, category.getId());
            String catDesc = plugin.getLanguageManager().getLocalizedCategoryDescription(player, category.getId());

            List<String> lore = new ArrayList<>();
            lore.add(catDesc);
            lore.add("<dark_gray>────────────────────</dark_gray>");
            lore.add(msg("gui.category-unlocked-status", "<gray>Status: <white>{unlocked}/{total} Unlocked</white></gray>")
                    .replace("{unlocked}", String.valueOf(unlocked))
                    .replace("{total}", String.valueOf(stks.size())));
            lore.add("");
            lore.add(isSelected ? msg("gui.tab-selected", "<green>✔ Selected Tab</green>") : msg("gui.tab-select-action", "<yellow>▶ Click to select</yellow>"));

            inventory.setItem(slot, createGuiItem(category.getIcon(), catName, lore, isSelected));
            slotActions.put(slot, "category:" + category.getId());
            slot++;
        }

        // Fill any remaining category slots up to slot 7 so top row is completely full
        while (slot <= 7) {
            if (isModernGui) {
                inventory.setItem(slot, null);
            } else {
                inventory.setItem(slot, com.veba.sticker.util.ItemUtil.createPane("GRAY", "<dark_gray>✦</dark_gray>"));
            }
            slotActions.put(slot, "noop");
            slot++;
        }

        // Slot 8: Search Button or Active Search Reset
        if (selectedCategory != null && selectedCategory.toLowerCase().startsWith("search:")) {
            String q = selectedCategory.substring("search:".length()).trim();
            String title = msg("gui.search-active", "<gradient:#FF8C00:#FFD700><b>🔍 Result: \"{query}\"</b></gradient>").replace("{query}", q);
            List<String> lore = msgList("gui.search-active-lore", Arrays.asList("<gray>Click to reset search</gray>", "<yellow>▶ View all stickers</yellow>"));
            inventory.setItem(8, createGuiItem(com.veba.sticker.util.ItemUtil.resolveMaterial("AMETHYST_SHARD", "EMERALD"), title, lore, true));
            slotActions.put(8, "category:all");
        } else {
            String title = msg("gui.search-button", "<light_purple><b>🔍 Search Stickers</b></light_purple>");
            List<String> lore = msgList("gui.search-lore", Arrays.asList("<gray>Search by name or code.</gray>", "<yellow>▶ Click and type in chat!</yellow>"));
            inventory.setItem(8, createGuiItem(com.veba.sticker.util.ItemUtil.resolveMaterial("SPYGLASS", "COMPASS"), title, lore, false));
            slotActions.put(8, "nav:search");
        }
    }

    private void renderGridStickers() {
        List<Sticker> availableStickers = getStickersForCurrentTab();
        int totalStickers = availableStickers.size();
        int perPage = GRID_SLOTS.length; // 28
        int startIndex = page * perPage;

        for (int i = 0; i < GRID_SLOTS.length; i++) {
            int slot = GRID_SLOTS[i];
            int stickerIndex = startIndex + i;

            if (stickerIndex < totalStickers) {
                Sticker sticker = availableStickers.get(stickerIndex);
                boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
                boolean isFav = plugin.getPlayerDataManager().isFavorite(player.getUniqueId(), sticker.getId());
                int usage = plugin.getPlayerDataManager().getUsageCount(sticker.getId());
                String glyph = !sticker.getUnicode().isEmpty() ? sticker.getUnicode() : "";

                String localizedName = plugin.getLanguageManager().getLocalizedItemName(player, sticker);
                String displayName = (!glyph.isEmpty() ? "<white>" + glyph + "</white> " : "") + localizedName;
                String localizedCat = plugin.getLanguageManager().getLocalizedCategoryName(player, sticker.getCategory());

                List<String> lore = new ArrayList<>();
                lore.add("<dark_gray>────────────────────</dark_gray>");
                lore.add(msg("gui.category-name", "<gray>Category: <yellow>{category}</yellow></gray>").replace("{category}", localizedCat));
                lore.add(msg("gui.chat-code", "<gray>Chat Code: <aqua>{code}</aqua></gray>").replace("{code}", sticker.getCode()));
                lore.add(msg("gui.usage-count", "<gray>Usages: <white>{count}</white></gray>").replace("{count}", String.valueOf(usage)));
                lore.add("<dark_gray>────────────────────</dark_gray>");
                if (isFav) {
                    lore.add(msg("gui.favorited-badge", "<yellow>⭐ Saved in Favorites</yellow>"));
                }
                if (hasPerm) {
                    lore.add(msg("gui.left-click-send", "<green>▶ Left Click: Send to Chat</green>"));
                    lore.add(msg("gui.shift-left-click-send", "<aqua>▶ Shift + Left Click: Send (Keep Open)</aqua>"));
                    lore.add(isFav ? msg("gui.right-click-fav-remove", "<gold>▶ Right Click: Remove from Favorites</gold>") : msg("gui.right-click-fav-add", "<gold>▶ Right Click: Add to Favorites</gold>"));
                } else {
                    String req = sticker.getPermission() != null && !sticker.getPermission().isEmpty() ? sticker.getPermission() : ("vebastickers.pack." + sticker.getCategory().toLowerCase());
                    lore.add(msg("gui.locked-status", "<red>🔒 Locked (Requires {permission})</red>").replace("{permission}", req));
                    if (plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled()) {
                        double price = plugin.getEconomyManager().getStickerPrice(sticker);
                        if (price > 0) {
                            lore.add("<dark_gray>────────────────────</dark_gray>");
                            lore.add(msg("gui.shop-price", "<gold>🛒 Price: <yellow>{price}</yellow></gold>").replace("{price}", plugin.getEconomyManager().formatPrice(price, sticker.getCurrency())));
                            lore.add(msg("gui.shop-buy-prompt", "<green>▶ Click to Purchase</green>"));
                        }
                    }
                }

                ItemStack item;
                if (hasPerm) {
                    item = createGuiItem(sticker.getIconMaterial(), displayName, lore, isFav, sticker.getCustomModelData());
                } else {
                    Material iconMat = (plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled() && plugin.getEconomyManager().getStickerPrice(sticker) > 0) ? Material.GOLD_NUGGET : com.veba.sticker.util.ItemUtil.resolveMaterial("GRAY_DYE", "INK_SACK");
                    item = createGuiItem(iconMat, displayName, lore, false);
                }

                inventory.setItem(slot, item);
                slotActions.put(slot, sticker);
            } else {
                if (isModernGui) {
                    inventory.setItem(slot, null);
                } else {
                    inventory.setItem(slot, com.veba.sticker.util.ItemUtil.createPane("GRAY", " "));
                }
                slotActions.remove(slot);
            }
        }
    }

    private void renderMega3x3Stickers() {
        List<Sticker> availableStickers = getStickersForCurrentTab();
        int totalStickers = availableStickers.size();
        int startIndex = page * 2;

        // Left 3x3 Block
        if (startIndex < totalStickers) {
            populate3x3Block(LEFT_3X3_SLOTS, availableStickers.get(startIndex));
        } else {
            clear3x3Block(LEFT_3X3_SLOTS);
        }

        // Right 3x3 Block
        if (startIndex + 1 < totalStickers) {
            populate3x3Block(RIGHT_3X3_SLOTS, availableStickers.get(startIndex + 1));
        } else {
            clear3x3Block(RIGHT_3X3_SLOTS);
        }
    }

    private void populate3x3Block(int[] slots, Sticker sticker) {
        boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
        boolean isFav = plugin.getPlayerDataManager().isFavorite(player.getUniqueId(), sticker.getId());
        int usage = plugin.getPlayerDataManager().getUsageCount(sticker.getId());
        String glyph = !sticker.getUnicode().isEmpty() ? sticker.getUnicode() : "";

        String localizedName = plugin.getLanguageManager().getLocalizedItemName(player, sticker);
        String displayName = (!glyph.isEmpty() ? "<white>" + glyph + "</white> " : "") + localizedName;
        String localizedCat = plugin.getLanguageManager().getLocalizedCategoryName(player, sticker.getCategory());

        List<String> lore = new ArrayList<>();
        lore.add("<dark_gray>────────────────────</dark_gray>");
        lore.add(msg("gui.category-name", "<gray>Category: <yellow>{category}</yellow></gray>").replace("{category}", localizedCat));
        lore.add(msg("gui.chat-code", "<gray>Chat Code: <aqua>{code}</aqua></gray>").replace("{code}", sticker.getCode()));
        lore.add(msg("gui.usage-count", "<gray>Usages: <white>{count}</white></gray>").replace("{count}", String.valueOf(usage)));
        lore.add("<dark_gray>────────────────────</dark_gray>");
        if (isFav) {
            lore.add(msg("gui.favorited-badge", "<yellow>⭐ Saved in Favorites</yellow>"));
        }
        if (hasPerm) {
            lore.add(msg("gui.left-click-send", "<green>▶ Left Click: Send to Chat</green>"));
            lore.add(msg("gui.shift-left-click-send", "<aqua>▶ Shift + Left Click: Send (Keep Open)</aqua>"));
            lore.add(isFav ? msg("gui.right-click-fav-remove", "<gold>▶ Right Click: Remove from Favorites</gold>") : msg("gui.right-click-fav-add", "<gold>▶ Right Click: Add to Favorites</gold>"));
        } else {
            String req = sticker.getPermission() != null && !sticker.getPermission().isEmpty() ? sticker.getPermission() : ("vebastickers.pack." + sticker.getCategory().toLowerCase());
            lore.add(msg("gui.locked-status", "<red>🔒 Locked (Requires {permission})</red>").replace("{permission}", req));
            if (plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled()) {
                double price = plugin.getEconomyManager().getStickerPrice(sticker);
                if (price > 0) {
                    lore.add("<dark_gray>────────────────────</dark_gray>");
                    lore.add(msg("gui.shop-price", "<gold>🛒 Price: <yellow>{price}</yellow></gold>").replace("{price}", plugin.getEconomyManager().formatPrice(price, sticker.getCurrency())));
                    lore.add(msg("gui.shop-buy-prompt", "<green>▶ Click to Purchase</green>"));
                }
            }
        }

        // Center slot is index 4 of the 9-slot array (slot 20 for left, slot 24 for right)
        int centerSlot = slots[4];
        int baseCmd = sticker.getCustomModelData();
        if (baseCmd <= 0) {
            baseCmd = 1000 + Math.abs(sticker.getId().toLowerCase().hashCode() % 8000);
        }
        int megaCmd = baseCmd + 50000;

        ItemStack centerItem;
        if (hasPerm) {
            centerItem = createGuiItem(sticker.getIconMaterial(), displayName, lore, isFav, megaCmd);
        } else {
            Material iconMat = (plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled() && plugin.getEconomyManager().getStickerPrice(sticker) > 0) ? Material.GOLD_NUGGET : com.veba.sticker.util.ItemUtil.resolveMaterial("GRAY_DYE", "INK_SACK");
            centerItem = createGuiItem(iconMat, displayName, lore, false);
        }

        // Place center enlarged mega sticker
        inventory.setItem(centerSlot, centerItem);

        // Leave surrounding 8 slots empty (AIR) so nothing covers the enlarged item,
        // and map ALL 9 slots to this sticker so clicking anywhere in the 3x3 area triggers it!
        for (int slot : slots) {
            if (slot != centerSlot) {
                inventory.setItem(slot, null);
            }
            slotActions.put(slot, sticker);
        }
    }

    private void clear3x3Block(int[] slots) {
        ItemStack empty = isModernGui ? null : com.veba.sticker.util.ItemUtil.createPane("BLACK", " ");
        for (int slot : slots) {
            inventory.setItem(slot, empty);
            slotActions.remove(slot);
        }
    }

    private void renderBottomNavigation() {
        List<Sticker> availableStickers = getStickersForCurrentTab();
        int totalStickers = availableStickers.size();
        int perPage = isGridMode ? GRID_SLOTS.length : 2;
        int totalPages = Math.max(1, (int) Math.ceil((double) totalStickers / (double) perPage));

        // Previous Page (Slot 45)
        if (page > 0) {
            Material mPrev = isModernGui ? Material.PAPER : Material.ARROW;
            int cmdPrev = isModernGui ? 90008 : 0; // nav_prev
            inventory.setItem(45, createGuiItem(
                    mPrev,
                    msg("gui.previous-page", "<yellow><b>◀ Previous Page</b></yellow>"),
                    Collections.singletonList("<gray>" + (page) + " / " + totalPages + "</gray>"),
                    false,
                    cmdPrev
            ));
            slotActions.put(45, "nav:prev");
        } else {
            inventory.setItem(45, com.veba.sticker.util.ItemUtil.createDye(
                    "GRAY",
                    "<dark_gray>◀ First Page</dark_gray>",
                    Collections.singletonList("<gray>You are at the start</gray>")
            ));
            slotActions.put(45, "noop");
        }

        // Slot 46: Switch to Emoji Vitrin
        inventory.setItem(46, com.veba.sticker.util.ItemUtil.createPlayerHead(
                msg("gui.switch-emojis", "<gradient:#FFE000:#799F0C><b>✦ Emojis Showcase ➔</b></gradient>"),
                msgList("gui.switch-emojis-lore", Arrays.asList("<gray>Browse compact inline emojis.</gray>", "<yellow>▶ Switch to Emojis!</yellow>"))
        ));
        slotActions.put(46, "nav:emojis");

        // Slot 47: Quick Guide Link
        inventory.setItem(47, createGuiItem(
                com.veba.sticker.util.ItemUtil.resolveMaterial("WRITABLE_BOOK", "BOOK_AND_QUILL"),
                msg("gui.quick-guide", "<gold><b>📖 Quick Guide</b></gold>"),
                msgList("gui.quick-guide-lore", Arrays.asList("<gray>Click to view chat guide.</gray>", "<yellow>▶ Interactive Help</yellow>")),
                false
        ));
        slotActions.put(47, "nav:guide");

        // View Mode Switcher (Slot 48)
        if (isGridMode) {
            inventory.setItem(48, createGuiItem(
                    Material.PAINTING,
                    msg("gui.view-gallery", "<gold><b>🖼️ View: Gallery (28 Grid)</b></gold>"),
                    msgList("gui.view-gallery-lore", Arrays.asList("<gray>Compact Gallery</gray>", "<yellow>▶ Switch to 3x3 Mega-Showcase!</yellow>")),
                    true
            ));
        } else {
            inventory.setItem(48, createGuiItem(
                    Material.ITEM_FRAME,
                    msg("gui.view-mega", "<gold><b>✨ View: 3x3 Mega Showcase</b></gold>"),
                    msgList("gui.view-mega-lore", Arrays.asList("<gray>3x3 Mega Showcase</gray>", "<yellow>▶ Switch to Compact Gallery!</yellow>")),
                    true
            ));
        }
        slotActions.put(48, "nav:toggle_view");

        // Page Info (Slot 49)
        String pInfo = msg("gui.page-info", "<gold><b>Page {current} / {total}</b></gold>")
                .replace("{current}", String.valueOf(page + 1))
                .replace("{total}", String.valueOf(totalPages));
        String pLore = msg("gui.page-info-lore", "<gray>Total {count} Stickers</gray>")
                .replace("{count}", String.valueOf(totalStickers));
        inventory.setItem(49, createGuiItem(Material.BOOK, pInfo, Collections.singletonList(pLore), false));

        // Close Menu (Slot 50)
        Material mClose = isModernGui ? Material.PAPER : Material.BARRIER;
        int cmdClose = isModernGui ? 90010 : 0; // btn_close
        inventory.setItem(50, createGuiItem(
                mClose,
                msg("gui.close", "<red><b>Close</b></red>"),
                Collections.singletonList(msg("gui.close-lore", "<gray>Click to exit.</gray>")),
                false,
                cmdClose
        ));
        slotActions.put(50, "nav:close");

        // Sound Toggle (Slot 51)
        boolean soundOn = plugin.isSoundEnabled(player.getUniqueId());
        Material mSound = isModernGui ? Material.PAPER : (soundOn ? Material.NOTE_BLOCK : Material.JUKEBOX);
        int cmdSound = isModernGui ? (soundOn ? 90005 : 90006) : 0; // btn_sound_on / btn_sound_off
        inventory.setItem(51, createGuiItem(
                mSound,
                soundOn ? msg("gui.sound-enabled", "<green><b>🔊 Sticker Sounds: ON</b></green>") : msg("gui.sound-disabled", "<red><b>🔇 Sticker Sounds: OFF</b></red>"),
                Collections.singletonList(msg("gui.sound-lore", "<gray>Click to toggle sounds.</gray>")),
                soundOn,
                cmdSound
        ));
        slotActions.put(51, "toggle:sound");

        // Language Selector (Slot 52)
        String currentLang = plugin.getLanguageManager().getPlayerLanguage(player);
        String langFlag = com.veba.sticker.manager.LanguageManager.getFlag(currentLang);
        String langName = com.veba.sticker.manager.LanguageManager.getDisplayName(currentLang);
        List<String> langLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                msg("gui.lang-current", "<gray>Current Language: <yellow>{name} [{code}]</yellow></gray>")
                        .replace("{name}", langName).replace("{code}", currentLang.toUpperCase()),
                "<dark_gray>────────────────────</dark_gray>",
                msg("gui.lang-change-prompt", "<yellow>▶ Click to Change Language</yellow>")
        );
        Material mLang = isModernGui ? Material.PAPER : com.veba.sticker.util.ItemUtil.resolveMaterial("KNOWLEDGE_BOOK", "BOOK");
        int cmdLang = isModernGui ? 90007 : 0; // btn_lang
        inventory.setItem(52, createGuiItem(
                mLang,
                "<gradient:#845EC2:#D65DB1><b>🌐 " + langFlag + " " + langName + "</b></gradient>",
                langLore,
                false,
                cmdLang
        ));
        slotActions.put(52, "nav:change_language");

        // Next Page (Slot 53)
        if (page + 1 < totalPages) {
            Material mNext = isModernGui ? Material.PAPER : Material.ARROW;
            int cmdNext = isModernGui ? 90009 : 0; // nav_next
            inventory.setItem(53, createGuiItem(
                    mNext,
                    msg("gui.next-page", "<yellow><b>Next Page ▶</b></yellow>"),
                    Collections.singletonList("<gray>" + (page + 2) + " / " + totalPages + "</gray>"),
                    false,
                    cmdNext
            ));
            slotActions.put(53, "nav:next");
        } else {
            inventory.setItem(53, com.veba.sticker.util.ItemUtil.createDye(
                    "GRAY",
                    "<dark_gray>Last Page ▶</dark_gray>",
                    Collections.singletonList("<gray>No more pages</gray>")
            ));
            slotActions.put(53, "noop");
        }
    }

    private List<Sticker> getStickersForCurrentTab() {
        if ("favorites".equalsIgnoreCase(selectedCategory)) {
            Set<String> favIds = plugin.getPlayerDataManager().getFavorites(player.getUniqueId());
            List<Sticker> list = new ArrayList<>();
            for (String id : favIds) {
                Sticker s = plugin.getStickerManager().getStickerById(id);
                if (s != null && s.isSticker()) list.add(s);
            }
            return list;
        }

        if ("recents".equalsIgnoreCase(selectedCategory)) {
            List<String> recIds = plugin.getPlayerDataManager().getRecents(player.getUniqueId());
            List<Sticker> list = new ArrayList<>();
            for (String id : recIds) {
                Sticker s = plugin.getStickerManager().getStickerById(id);
                if (s != null && s.isSticker()) list.add(s);
            }
            return list;
        }

        if (selectedCategory != null && selectedCategory.toLowerCase().startsWith("search:")) {
            String query = selectedCategory.substring("search:".length()).trim();
            return plugin.getStickerManager().searchStickersOnly(query);
        }

        if (selectedCategory != null && !"all".equalsIgnoreCase(selectedCategory)) {
            return plugin.getStickerManager().getStickersOnlyByCategory(selectedCategory);
        }

        return new ArrayList<>(plugin.getStickerManager().getAllStickersOnly());
    }

    private ItemStack createGuiItem(Material material, String name, List<String> lore, boolean glowing, int customModelData) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(material, name, lore, glowing, customModelData);
    }

    private ItemStack createGuiItem(Material material, String name, List<String> lore, boolean glowing) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(material, name, lore, glowing, 0);
    }

    public Object getActionForSlot(int slot) {
        return slotActions.get(slot);
    }

    public int getPage() {
        return page;
    }

    public String getSelectedCategory() {
        return selectedCategory;
    }

    public boolean isGridMode() {
        return isGridMode;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
