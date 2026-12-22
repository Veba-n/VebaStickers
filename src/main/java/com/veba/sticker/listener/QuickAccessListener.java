package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.gui.StickerMenu;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.PdcUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class QuickAccessListener implements Listener {

    private final StickerPlugin plugin;
    private final NamespacedKey itemKey;
    private final Map<UUID, Long> lastMenuOpen = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastFPress = new ConcurrentHashMap<>();

    private final Map<UUID, Long> lastSneakPress = new ConcurrentHashMap<>();

    public QuickAccessListener(StickerPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "quick_access_item");
    }

    public ItemStack createQuickAccessItem() {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            com.veba.sticker.util.ItemUtil.setDisplayName(meta, "<gradient:#FF5555:#FFAA00><b>✦ Sticker Catalog ✦</b></gradient>");
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Right-click or tap while holding</gray>");
            lore.add("<gray>to instantly open the sticker catalog!</gray>");
            lore.add("");
            lore.add("<yellow>▶ Right-Click: Open Catalog</yellow>");
            com.veba.sticker.util.ItemUtil.setLore(meta, lore);

            PdcUtil.setByte(meta, itemKey, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isQuickAccessItem(ItemStack item) {
        if (item == null || com.veba.sticker.util.ItemUtil.isAir(item) || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        if (PdcUtil.hasByte(meta, itemKey)) {
            return true;
        }
        if (meta.hasDisplayName()) {
            String name = ColorUtil.stripColor(meta.getDisplayName());
            return name.contains("Sticker Catalog");
        }
        return false;
    }

    private void openMenu(Player player) {
        if (!player.hasPermission("sticker.gui")) {
            return;
        }

        // Debounce koruması: 300ms içinde ardışık tetiklemeleri filtrele
        long now = System.currentTimeMillis();
        Long last = lastMenuOpen.get(player.getUniqueId());
        if (last != null && (now - last) < 300L) {
            return;
        }
        lastMenuOpen.put(player.getUniqueId(), now);

        com.veba.sticker.util.SoundUtil.playButtonClick(player);
        if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(player)) {
            if (!plugin.getGeyserHook().openBedrockMainMenu(player)) {
                new StickerMenu(plugin, player, null, 0).open();
            }
        } else {
            new StickerMenu(plugin, player, null, 0).open();
        }
    }

    /**
     * Java & Bedrock Kısayolu: İki El Boşken Çift F (Double-Tap F / Swap)
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (!plugin.getConfigManager().isShortcutsEnabled() || !plugin.getConfigManager().isShortcutsJavaDoubleF()) {
            return;
        }

        Player player = event.getPlayer();

        // KESİN ŞART: Hem sağ el hem de sol el tamamen boş olmalı
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        if (!com.veba.sticker.util.ItemUtil.isAir(main) || !com.veba.sticker.util.ItemUtil.isAir(off)) {
            return;
        }

        event.setCancelled(true);

        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = lastFPress.get(uuid);

        if (last != null && (now - last) <= 400L) {
            lastFPress.remove(uuid);
            openMenu(player);
        } else {
            lastFPress.put(uuid, now);
        }
    }

    /**
     * Bedrock / Mobil Kısayolu: SADECE Bedrock oyuncuları için iki el boşken Çift Eğilme (Double-Tap Sneak / Shift-Shift)
     * - Java oyuncularında asla çalışmaz, sadece Bedrock (mobil/konsol) oyuncularında çalışır.
     * - İki el tamamen boşken 450ms içinde 2 kez eğilme tuşuna basıldığında form menüsü açılır.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSneakToggle(org.bukkit.event.player.PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) return;
        if (!plugin.getConfigManager().isShortcutsEnabled()) return;

        Player player = event.getPlayer();

        // KESİN ŞART: SADECE Bedrock oyuncuları için geçerlidir (Java'yı etkilemez)
        if (plugin.getGeyserHook() == null || !plugin.getGeyserHook().isBedrockPlayer(player)) {
            return;
        }

        // KESİN ŞART: Hem sağ el hem de sol el tamamen BOŞ (AIR) olmalı
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        if (!com.veba.sticker.util.ItemUtil.isAir(main) || !com.veba.sticker.util.ItemUtil.isAir(off)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = lastSneakPress.get(uuid);

        if (last != null && (now - last) <= 450L) {
            lastSneakPress.remove(uuid);
            openMenu(player);
        } else {
            lastSneakPress.put(uuid, now);
        }
    }

    /**
     * Özel Eşya Tıklaması (Quick Access Item)
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (isQuickAccessItem(item)) {
            event.setCancelled(true);
            openMenu(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        lastMenuOpen.remove(uuid);
        lastFPress.remove(uuid);
        lastSneakPress.remove(uuid);
    }
}
