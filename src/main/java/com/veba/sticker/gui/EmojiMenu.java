package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Modern, high-performance emoji picker GUI.
 * Allows filtering by emoji categories, fast 1-click code copying to chat,
 * and seamless 1-click toggling between Stickers and Emojis.
 */
public class EmojiMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private final String selectedCategory; // null = all emojis, or specific categoryId
    private final int page;
    private Inventory inventory;

    private final Map<Integer, Object> slotActions = new HashMap<>();

    private static final int[] EMOJI_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public EmojiMenu(@NotNull StickerPlugin plugin, @NotNull Player player, @Nullable String selectedCategory, int page) {
        this.plugin = plugin;
        this.player = player;
        this.selectedCategory = selectedCategory;
        this.page = Math.max(0, page);
    }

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
        String titleStr = msg("emoji-gui.title", "<gradient:#FFE000:#799F0C><b>✦ Emojis Catalog ✦</b></gradient>");
        Component title = ColorUtil.parseGuiText(titleStr);
        this.inventory = com.veba.sticker.util.MenuUtil.createInventory(this, 54, title);
        slotActions.clear();

        renderBorders();
        renderCategories();
        renderEmojis();
        renderBottomBar();

        player.openInventory(inventory);
    }

    private void renderBorders() {
        ItemStack filler = com.veba.sticker.util.ItemUtil.createPane("GRAY", " ");
        int[] borderSlots = { 0, 9, 17, 18, 26, 27, 35, 36, 44, 46, 47, 51, 52 };
        for (int s : borderSlots) {
            inventory.setItem(s, filler);
        }
    }

    private void renderCategories() {
        // Slot 1: All Emojis
        boolean isAll = selectedCategory == null;
        String tabAllTitle = msg("emoji-gui.tab-all", "<gold><b>✦ All Emojis</b></gold>");
        ItemStack allItem = createItem(isAll ? Material.EMERALD_BLOCK : Material.BOOK,
                isAll ? "<green>" + tabAllTitle + "</green>" : "<gray>" + tabAllTitle + "</gray>",
                Arrays.asList("<dark_gray>Category Filter</dark_gray>", "<yellow>Click to display all emojis.</yellow>"));
        inventory.setItem(1, allItem);
        slotActions.put(1, "CAT:all");

        // Category tabs (slots 2 to 7, accommodates all 6 standard emoji categories)
        int slot = 2;
        for (StickerCategory cat : plugin.getStickerManager().getEmojiCategories()) {
            if (slot > 7) break;
            List<Sticker> ems = plugin.getStickerManager().getEmojisByCategory(cat.getId());
            if (ems.isEmpty()) continue;

            String catId = cat.getId();
            boolean isSel = catId.equalsIgnoreCase(selectedCategory);
            String catDisplayName = plugin.getLanguageManager().getLocalizedCategoryName(player, catId);
            
            List<String> loreTemplate = msgList("emoji-gui.cat-lore", Arrays.asList("<dark_gray>Category: <white>{category}</white></dark_gray>", "<yellow>Click to filter by category.</yellow>"));
            List<String> lore = new ArrayList<>();
            for (String l : loreTemplate) {
                lore.add(l.replace("{category}", catDisplayName));
            }

            ItemStack catItem = createItem(isSel ? Material.GLOWSTONE : cat.getIcon(),
                    catDisplayName,
                    lore);
            inventory.setItem(slot, catItem);
            slotActions.put(slot, "CAT:" + catId);
            slot++;
        }
        while (slot <= 7) {
            inventory.setItem(slot, com.veba.sticker.util.ItemUtil.createPane("GRAY", " "));
            slotActions.put(slot, "noop");
            slot++;
        }

        // Slot 8: Switch to Stickers
        String switchTitle = msg("emoji-gui.switch-stickers", "<gradient:#FF5555:#FFAA00><b>Switch to Stickers ➔</b></gradient>");
        List<String> switchLore = msgList("emoji-gui.switch-lore", Arrays.asList("<gray>View full-sized HD chat stickers</gray>", "<gray>in catalog mode.</gray>", "<yellow>Click to Switch!</yellow>"));
        ItemStack switchSticker = createItem(Material.PAINTING, switchTitle, switchLore);
        inventory.setItem(8, switchSticker);
        slotActions.put(8, "SWITCH_STICKERS");
    }

    private void renderEmojis() {
        List<Sticker> emojis;
        if (selectedCategory == null || "all".equalsIgnoreCase(selectedCategory)) {
            emojis = plugin.getStickerManager().getAllEmojis();
        } else {
            emojis = plugin.getStickerManager().getEmojisByCategory(selectedCategory);
        }

        int pageSize = EMOJI_SLOTS.length; // 28
        int totalEmojis = emojis.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalEmojis / pageSize));
        int currentPage = Math.min(page, totalPages - 1);

        int startIndex = currentPage * pageSize;
        int endIndex = Math.min(startIndex + pageSize, totalEmojis);

        String availableTag = msg("emoji-gui.available", "<green>✔ Available</green>");
        String lockedTag = msg("emoji-gui.locked", "<red>✖ Locked (Permission Required)</red>");
        String suggestAction = msg("emoji-gui.click-suggest", "<yellow>Left-Click: <gray>Copy / suggest in chat</gray></yellow>");

        for (int i = startIndex; i < endIndex; i++) {
            Sticker emoji = emojis.get(i);
            int targetSlot = EMOJI_SLOTS[i - startIndex];

            boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, emoji);
            List<String> lore = new ArrayList<>();
            lore.add("<dark_gray>Code: <aqua>" + emoji.getCode() + "</aqua></dark_gray>");
            if (!emoji.getFallbackChar().isEmpty()) {
                lore.add("<gray>Preview: <yellow>" + emoji.getFallbackChar() + "</yellow></gray>");
            }
            lore.add("");
            if (hasPerm) {
                lore.add(availableTag);
                lore.add(msg("emoji-gui.click-send", "<green>▶ Left Click: Send to Chat</green>"));
                lore.add(msg("emoji-gui.shift-send", "<aqua>▶ Shift + Left Click: Send (Keep Open)</aqua>"));
                lore.add(msg("emoji-gui.right-suggest", "<yellow>▶ Right Click: Add to Chat</yellow>"));
            } else {
                lore.add(lockedTag);
            }

            String localizedName = plugin.getLanguageManager().getLocalizedItemName(player, emoji);
            ItemStack item = createItem(Material.PAPER,
                    (hasPerm ? "<gold>" : "<gray>") + localizedName,
                    lore);

            ItemMeta meta = item.getItemMeta();
            if (meta != null && emoji.getCustomModelData() > 0) {
                com.veba.sticker.util.ItemUtil.setCustomModelData(meta, emoji.getCustomModelData());
                item.setItemMeta(meta);
            }

            inventory.setItem(targetSlot, item);
            slotActions.put(targetSlot, emoji);
        }
    }

    private void renderBottomBar() {
        // Prev Page (Slot 45)
        if (page > 0) {
            inventory.setItem(45, createItem(Material.ARROW, msg("emoji-gui.previous-page", "<yellow>« Previous Page</yellow>")));
            slotActions.put(45, "PAGE_PREV");
        } else {
            inventory.setItem(45, com.veba.sticker.util.ItemUtil.createPane("GRAY", " "));
        }

        // Info (Slot 49)
        int totalEmojis = plugin.getStickerManager().getAllEmojis().size();
        String totalMsg = msg("emoji-gui.total-emojis", "<gray>Total {count} Emojis</gray>").replace("{count}", String.valueOf(totalEmojis));
        inventory.setItem(49, createItem(Material.NETHER_STAR,
                "<gradient:#FFE000:#799F0C><b>Quick Emoji Tips</b></gradient>",
                Arrays.asList(
                        "<gray>• Type <yellow>:</yellow> in chat to autocomplete emojis.</gray>",
                        "<gray>• Use in signs, books, and anvils as <yellow>:fire:</yellow>.</gray>",
                        totalMsg
                )));

        // Next Page (Slot 53)
        List<Sticker> currentList = (selectedCategory == null || "all".equalsIgnoreCase(selectedCategory))
                ? plugin.getStickerManager().getAllEmojis()
                : plugin.getStickerManager().getEmojisByCategory(selectedCategory);
        int totalPages = Math.max(1, (int) Math.ceil((double) currentList.size() / EMOJI_SLOTS.length));
        if (page < totalPages - 1) {
            inventory.setItem(53, createItem(Material.ARROW, msg("emoji-gui.next-page", "<yellow>Next Page »</yellow>")));
            slotActions.put(53, "PAGE_NEXT");
        } else {
            inventory.setItem(53, com.veba.sticker.util.ItemUtil.createPane("GRAY", " "));
        }
    }

    public void handleClick(int rawSlot, boolean isRightClick) {
        handleClick(rawSlot, isRightClick, false);
    }

    public void handleClick(int rawSlot, boolean isRightClick, boolean isShiftClick) {
        Object action = slotActions.get(rawSlot);
        if (action == null) return;

        if ("SWITCH_STICKERS".equals(action)) {
            new StickerMenu(plugin, player, null, 0).open();
            return;
        }

        if ("PAGE_PREV".equals(action)) {
            new EmojiMenu(plugin, player, selectedCategory, page - 1).open();
            return;
        }

        if ("PAGE_NEXT".equals(action)) {
            new EmojiMenu(plugin, player, selectedCategory, page + 1).open();
            return;
        }

        if (action instanceof String && ((String) action).startsWith("CAT:")) {
            String cat = ((String) action).substring("CAT:".length());
            new EmojiMenu(plugin, player, "all".equalsIgnoreCase(cat) ? null : cat, 0).open();
            return;
        }

        if (action instanceof Sticker) {
            Sticker emoji = (Sticker) action;
            if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                player.closeInventory();
                player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
                com.veba.sticker.util.SoundUtil.playChestLocked(player);
                return;
            }

            if (!plugin.getPermissionManager().canUseSticker(player, emoji)) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("sticker", emoji.getCode());
                placeholders.put("permission", emoji.getPermission() != null ? emoji.getPermission() : "vebastickers.use");
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", placeholders));
                com.veba.sticker.util.SoundUtil.playChestLocked(player);
                return;
            }

            if (isRightClick) {
                // Right Click -> Suggest in chat box
                player.closeInventory();
                String hint = msg("emoji-gui.suggest-hint", "<gray>(Click to add to chat): </gray>");
                String btn = msg("emoji-gui.suggest-button", "<yellow><click:suggest_command:'{code} '>[✏ Add]</click></yellow>")
                        .replace("{code}", emoji.getCode());
                Component suggestMsg = ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                        "<gray>Emoji: </gray><gold><b>" + emoji.getCode() + "</b></gold> " + hint + btn);
                player.sendMessage(suggestMsg);
                com.veba.sticker.util.SoundUtil.playExpPickup(player, 1.5f);
                return;
            }

            // Left Click -> Send into chat
            if (isShiftClick) {
                player.chat(emoji.getCode());
                com.veba.sticker.util.SoundUtil.playButtonNavClick(player, 1.4f);
            } else {
                player.closeInventory();
                player.chat(emoji.getCode());
                com.veba.sticker.util.SoundUtil.playButtonClick(player);
            }
        }
    }

    private ItemStack createItem(Material mat, String name, List<String> lore) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(mat, name, lore);
    }

    private ItemStack createItem(Material mat, String name) {
        return createItem(mat, name, Collections.emptyList());
    }

    @Override
    @NotNull
    public Inventory getInventory() {
        return inventory;
    }
}
