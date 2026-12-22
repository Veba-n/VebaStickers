package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.manager.LanguageManager;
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

import java.util.*;

public class LanguageMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private final boolean isAdminMode;
    private Inventory inventory;

    private final Map<Integer, String> slotActions = new HashMap<>();

    private static final int[] LANGUAGE_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29
    };

    public LanguageMenu(@NotNull StickerPlugin plugin, @NotNull Player player, boolean isAdminMode) {
        this.plugin = plugin;
        this.player = player;
        this.isAdminMode = isAdminMode;
    }

    public void open() {
        String title = isAdminMode
                ? "<gradient:#E0C3FC:#8EC5FC><b>Language</b></gradient> <dark_gray>»</dark_gray> <gray>Server</gray>"
                : "<gradient:#FF5555:#FFAA00><b>Language</b></gradient> <dark_gray>»</dark_gray> <gray>Select</gray>";

        this.inventory = com.veba.sticker.util.MenuUtil.createInventory(this, 54, ColorUtil.parseGuiText(title));

        fillBackground();
        renderLanguages();
        renderBottomBar();

        player.openInventory(inventory);
    }

    private void fillBackground() {
        ItemStack bg = com.veba.sticker.util.ItemUtil.createPane("BLACK", " ");
        for (int i = 0; i < 54; i++) {
            inventory.setItem(i, bg);
        }
    }

    private void renderLanguages() {
        String currentPlayerLang = plugin.getLanguageManager().getPlayerLanguage(player).toLowerCase();
        String serverDefaultLang = plugin.getLanguageManager().getServerLanguage().toLowerCase();

        String[] order = LanguageManager.DEFAULT_LANGUAGES;
        for (int i = 0; i < order.length && i < LANGUAGE_SLOTS.length; i++) {
            String code = order[i];
            int slot = LANGUAGE_SLOTS[i];

            boolean isCurrentPlayer = code.equalsIgnoreCase(currentPlayerLang);
            boolean isServerDefault = code.equalsIgnoreCase(serverDefaultLang);

            String flag = LanguageManager.getFlag(code);
            String name = LanguageManager.getDisplayName(code);

            List<String> lore = new ArrayList<>();
            lore.add("<dark_gray>────────────────────</dark_gray>");
            lore.add("<gray>Code: <white>" + code.toUpperCase() + "</white></gray>");
            lore.add("<gray>Native: <yellow>" + name + "</yellow></gray>");
            lore.add("<dark_gray>────────────────────</dark_gray>");

            if (isCurrentPlayer) {
                lore.add("<green>✔ Your Active Language</green>");
            }
            if (isServerDefault) {
                lore.add("<aqua>★ Server Default Locale</aqua>");
            }

            lore.add("");
            lore.add("<green>▶ Left-Click: Set as your language</green>");
            if (isAdminMode || player.hasPermission("sticker.admin")) {
                lore.add("<gold>▶ Right-Click: Set as server default</gold>");
            }

            Material mat = isCurrentPlayer ? Material.ENCHANTED_BOOK : Material.BOOK;
            inventory.setItem(slot, createGuiItem(mat, "<gold><b>" + flag + " " + name + " [" + code.toUpperCase() + "]</b></gold>", lore, isCurrentPlayer));
            slotActions.put(slot, "lang:" + code);
        }
    }

    private void renderBottomBar() {
        // Slot 45: Back Arrow
        inventory.setItem(45, createGuiItem(Material.ARROW, "<yellow><b>◀ Back</b></yellow>", Collections.singletonList("<gray>Return to previous menu</gray>"), false));
        slotActions.put(45, "nav:back");

        // Slot 49: Current Status Info
        String curPlayer = plugin.getLanguageManager().getPlayerLanguage(player);
        String curServ = plugin.getLanguageManager().getServerLanguage();
        List<String> infoLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Your Language: <yellow>" + LanguageManager.getFlag(curPlayer) + " " + LanguageManager.getDisplayName(curPlayer) + " [" + curPlayer.toUpperCase() + "]</yellow></gray>",
                "<gray>Server Default: <white>" + LanguageManager.getFlag(curServ) + " " + LanguageManager.getDisplayName(curServ) + " [" + curServ.toUpperCase() + "]</white></gray>",
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Total Supported: <green>16 Languages</green></gray>"
        );
        inventory.setItem(49, createGuiItem(Material.COMPASS, "<gold><b>🌐 Language Information</b></gold>", infoLore, false));

        // Slot 53: Close
        inventory.setItem(53, createGuiItem(Material.BARRIER, "<red><b>Close</b></red>", Collections.emptyList(), false));
        slotActions.put(53, "nav:close");
    }

    private ItemStack createGuiItem(Material material, String name, List<String> lore, boolean glowing) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(material, name, lore, glowing, 0);
    }

    public String getActionForSlot(int slot) {
        return slotActions.get(slot);
    }

    public boolean isAdminMode() {
        return isAdminMode;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
