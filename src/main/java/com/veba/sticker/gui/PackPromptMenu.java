package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.MenuUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Aesthetic 27-Slot Interactive Setup & Texturepack Onboarding Menu.
 * Features neon borders, 1-click downloads, choice persistence, and 100% full i18n translations.
 */
public class PackPromptMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private Inventory inventory;
    private final Map<Integer, String> slotActions = new HashMap<>();

    public PackPromptMenu(@NotNull StickerPlugin plugin, @NotNull Player player) {
        this.plugin = plugin;
        this.player = player;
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
        String titleRaw = msg("pack-prompt-gui-title", "<gradient:#FF5555:#FFAA00><b>✦ VebaStickers Setup ✦</b></gradient>");
        Component title = ColorUtil.parseGuiText(titleRaw);
        this.inventory = MenuUtil.createInventory(this, 27, title);

        fillDecoration();
        renderOptions();

        player.openInventory(this.inventory);
        com.veba.sticker.util.SoundUtil.playNoteChime(player, 0.7f, 1.4f);
    }

    private void fillDecoration() {
        ItemStack border = com.veba.sticker.util.ItemUtil.createPane("BLACK", " ");
        ItemStack accent = com.veba.sticker.util.ItemUtil.createPane("ORANGE", " ");

        for (int i = 0; i < 27; i++) {
            inventory.setItem(i, border);
        }

        // Elegant corner highlights
        inventory.setItem(0, accent);
        inventory.setItem(8, accent);
        inventory.setItem(18, accent);
        inventory.setItem(26, accent);
    }

    private void renderOptions() {
        boolean remember = plugin.getPlayerDataManager().isPackPromptRemembered(player.getUniqueId());

        // Slot 11: Full HD Experience (HD Stickers + Modern GUI Textures)
        List<String> fullLore = msgList("pack-prompt-full-lore", Arrays.asList(
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<gray>Download the complete HD experience:</gray>",
                "<white>• HD animated chat stickers & emojis</white>",
                "<white>• Modern neon GUI menus & window borders</white>",
                "<white>• Custom crisp icons & badges</white>",
                "",
                "<green>✔ Size: ~7 MB | Downloaded once & cached!</green>",
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<gold><b>▶ Click to Download Full Pack (Recommended)</b></gold>"
        ));
        inventory.setItem(11, createItem(
                Material.EMERALD,
                msg("pack-prompt-full-title", "<gradient:#00FF87:#60EFFF><b>✦ Full HD + Modern GUI ✦</b></gradient> <yellow>★</yellow>"),
                fullLore,
                true
        ));
        slotActions.put(11, "pack:full_gui");

        // Slot 13: Stickers Only (Vanilla Minecraft Chests)
        List<String> stickersLore = msgList("pack-prompt-stickers-lore", Arrays.asList(
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<gray>Download only the sticker emojis:</gray>",
                "<white>• HD animated chat stickers</white>",
                "<white>• Keeps classic vanilla Minecraft chests</white>",
                "",
                "<green>✔ Size: ~7 MB | Downloaded once & cached!</green>",
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<yellow><b>▶ Click to Download Stickers Only</b></yellow>"
        ));
        inventory.setItem(13, createItem(
                Material.CHEST,
                msg("pack-prompt-stickers-title", "<gradient:#FFD700:#FFA500><b>✦ Stickers Only (Vanilla GUI) ✦</b></gradient>"),
                stickersLore,
                false
        ));
        slotActions.put(13, "pack:stickers_only");

        // Slot 15: Skip / Plain Text Fallback
        List<String> skipLore = msgList("pack-prompt-skip-lore", Arrays.asList(
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<gray>Do not download any texture pack.</gray>",
                "<white>• Stickers show as text :pepe: in chat</white>",
                "<white>• Zero download overhead or lag</white>",
                "",
                "<gray>You can always download anytime via </gray><yellow>/s pack</yellow>",
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<red><b>▶ Click to Skip / Classic Text Mode</b></red>"
        ));
        inventory.setItem(15, createItem(
                Material.REDSTONE,
                msg("pack-prompt-skip-title", "<gradient:#FF416C:#FF4B2B><b>✖ Skip Download (Text Mode)</b></gradient>"),
                skipLore,
                false
        ));
        slotActions.put(15, "pack:decline");

        // Slot 22: Remember Choice Toggle
        List<String> rememberLore = Arrays.asList(
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<gray>Status: " + (remember ? "<green>✔ Remembered (Won't ask again)</green>" : "<yellow>Ask on each login</yellow>") + "</gray>",
                "",
                "<gray>Click to toggle whether the server</gray>",
                "<gray>remembers your choice permanently.</gray>",
                "<dark_gray>──────────────────────────────</dark_gray>",
                "<yellow>▶ Click to Toggle</yellow>"
        );
        inventory.setItem(22, com.veba.sticker.util.ItemUtil.createDye(
                remember ? "LIME" : "GRAY",
                msg("pack-prompt-remember-title", "<gold><b>Remember My Preference</b></gold>"),
                rememberLore
        ));
        slotActions.put(22, "pack:toggle_remember");
    }

    private ItemStack createItem(Material material, String name, List<String> lore, boolean glowing) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(material, name, lore, glowing, 0);
    }

    public String getActionForSlot(int slot) {
        return slotActions.get(slot);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
