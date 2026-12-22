package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.manager.LanguageManager;
import com.veba.sticker.manager.PlayerDataManager;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.ItemUtil;
import com.veba.sticker.util.ServerVersion;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;

/**
 * Next-Generation 54-Slot Interactive Enterprise Admin Dashboard.
 * Features full pack/category management, sticker classification/moving,
 * LuckPerms permission matrix, live configuration switches, analytics,
 * and comprehensive moderation tools.
 * 
 * Styled with zero empty slot gaps, complete top (Row 0) and bottom (Row 5) framing,
 * and modern SVG UI vector icon integration.
 */
public class AdminMenu implements InventoryHolder {

    private static Material mat(String... names) {
        return ItemUtil.resolveMaterial(names);
    }

    public enum AdminView {
        DASHBOARD,
        PACK_MANAGER,
        PACK_DETAILS,
        STICKER_BROWSER,
        STICKER_EDITOR,
        STICKER_MOVE_PICKER,
        LUCKPERMS_GROUPS,
        LUCKPERMS_GROUP_DETAILS,
        LUCKPERMS_PLAYERS,
        CONFIG_SETTINGS,
        LANGUAGES,
        STATS,
        MODERATION,
        BAN_ONLINE_SELECTOR,
        IMPORT_WIZARD
    }

    private final StickerPlugin plugin;
    private final Player player;
    private final AdminView currentView;
    private final int page;
    private final String selectedId;
    private final String filter;
    private Inventory inventory;
    private final Map<Integer, Object> slotActions = new HashMap<>();

    public AdminMenu(@NotNull StickerPlugin plugin, @NotNull Player player, @NotNull AdminView currentView, int page, @Nullable String selectedId, @Nullable String filter) {
        this.plugin = plugin;
        this.player = player;
        this.currentView = currentView;
        this.page = Math.max(0, page);
        this.selectedId = selectedId;
        this.filter = filter;
    }

    public AdminMenu(@NotNull StickerPlugin plugin, @NotNull Player player, @NotNull AdminView currentView) {
        this(plugin, player, currentView, 0, null, null);
    }

    public AdminMenu(@NotNull StickerPlugin plugin, @NotNull Player player) {
        this(plugin, player, AdminView.DASHBOARD, 0, null, null);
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
            if (list != null && !list.isEmpty()) {
                return list;
            }
        }
        return def;
    }

    private List<String> replaceLore(List<String> lines, Map<String, String> ph) {
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            String r = line;
            for (Map.Entry<String, String> e : ph.entrySet()) {
                r = r.replace("{" + e.getKey() + "}", e.getValue());
            }
            out.add(r);
        }
        return out;
    }

    public void open() {
        String title = getViewTitle();
        this.inventory = com.veba.sticker.util.MenuUtil.createInventory(this, 54, ColorUtil.parseGuiText(title));

        fillBackground();

        switch (currentView) {
            case DASHBOARD -> renderDashboard();
            case PACK_MANAGER -> renderPackManager();
            case PACK_DETAILS -> renderPackDetails();
            case STICKER_BROWSER -> renderStickerBrowser();
            case STICKER_EDITOR -> renderStickerEditor();
            case STICKER_MOVE_PICKER -> renderStickerMovePicker();
            case LUCKPERMS_GROUPS -> renderLuckPermsGroups();
            case LUCKPERMS_GROUP_DETAILS -> renderLuckPermsGroupDetails();
            case LUCKPERMS_PLAYERS -> renderLuckPermsPlayers();
            case CONFIG_SETTINGS -> renderConfigSettings();
            case LANGUAGES -> renderLanguagesView();
            case STATS -> renderStatsView();
            case MODERATION -> renderModerationView();
            case BAN_ONLINE_SELECTOR -> renderBanOnlineSelector();
            case IMPORT_WIZARD -> renderImportWizard();
        }

        player.openInventory(inventory);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 1) + "…";
    }

    private String getViewTitle() {
        String sel = selectedId != null ? truncate(selectedId.replace("_", " "), 14) : "";
        return switch (currentView) {
            case DASHBOARD -> msg("admin-gui.title", "<gradient:#FF5555:#FFAA00><b>✦ VebaStickers Admin Dashboard ✦</b></gradient>");
            case PACK_MANAGER -> "<gradient:#4E65FF:#92EFFD><b>Packs</b></gradient> <dark_gray>»</dark_gray> <gray>Manage</gray>";
            case PACK_DETAILS -> "<gradient:#4E65FF:#92EFFD><b>Pack</b></gradient> <dark_gray>»</dark_gray> <yellow>" + sel + "</yellow>";
            case STICKER_BROWSER -> "<gradient:#FF8C00:#FFD700><b>Stickers</b></gradient> <dark_gray>»</dark_gray> <gray>Browse</gray>";
            case STICKER_EDITOR -> "<gradient:#FF8C00:#FFD700><b>Edit</b></gradient> <dark_gray>»</dark_gray> <yellow>" + sel + "</yellow>";
            case STICKER_MOVE_PICKER -> "<gradient:#FFAA00:#FF5555><b>Move</b></gradient> <dark_gray>»</dark_gray> <gray>Target Pack</gray>";
            case LUCKPERMS_GROUPS -> "<gradient:#A8FF78:#78FFD6><b>Groups</b></gradient> <dark_gray>»</dark_gray> <gray>Permissions</gray>";
            case LUCKPERMS_GROUP_DETAILS -> "<gradient:#A8FF78:#78FFD6><b>Group</b></gradient> <dark_gray>»</dark_gray> <yellow>" + sel + "</yellow>";
            case LUCKPERMS_PLAYERS -> "<gradient:#A8FF78:#78FFD6><b>Players</b></gradient> <dark_gray>»</dark_gray> <gray>Permissions</gray>";
            case CONFIG_SETTINGS -> "<gradient:#FFD700:#FFA500><b>Settings</b></gradient> <dark_gray>»</dark_gray> <gray>Live Config</gray>";
            case LANGUAGES -> "<gradient:#E0C3FC:#8EC5FC><b>Language</b></gradient> <dark_gray>»</dark_gray> <gray>Server</gray>";
            case STATS -> "<gradient:#FFD700:#FFA500><b>Analytics</b></gradient> <dark_gray>»</dark_gray> <gray>Overview</gray>";
            case MODERATION -> "<gradient:#FF416C:#FF4B2B><b>Moderation</b></gradient> <dark_gray>»</dark_gray> <gray>Restrictions</gray>";
            case BAN_ONLINE_SELECTOR -> "<gradient:#FF416C:#FF4B2B><b>Restrict</b></gradient> <dark_gray>»</dark_gray> <gray>Players</gray>";
            case IMPORT_WIZARD -> "<gradient:#00D2FF:#3A7BD5><b>Import</b></gradient> <dark_gray>»</dark_gray> <gray>Migration Hub</gray> <gold>[BETA]</gold>";
        };
    }

    /**
     * Fills the base inventory with clean dark stained glass panes.
     */
    private void fillBackground() {
        ItemStack bg = ItemUtil.createPane("GRAY", " ");
        for (int i = 0; i < 54; i++) {
            inventory.setItem(i, bg);
        }
    }

    /**
     * Standardized Enterprise Header Bar (Row 0: slots 0-8).
     * Ensures every slot in the top row is intentional, beautifully styled, and full.
     */
    private void renderHeader(@NotNull String viewBadgeTitle, @Nullable Material badgeIcon, @Nullable List<String> badgeLore) {
        int totalStickers = plugin.getStickerManager().getAllStickers().size();

        // Slot 0: System Identity & Quick Status
        List<String> identityLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Plugin: <yellow>VebaStickers</yellow></gray>",
                "<gray>Version: <gold>v" + plugin.getDescription().getVersion() + "</gold></gray>",
                "<gray>Total Stickers: <aqua>" + totalStickers + "</aqua></gray>",
                "<dark_gray>────────────────────</dark_gray>",
                "<yellow>▶ Click to refresh</yellow>"
        );
        inventory.setItem(0, createGuiItem(Material.NETHER_STAR, "<gradient:#FF5555:#FFAA00><b>⚡ VebaStickers Enterprise</b></gradient>", identityLore, true));
        slotActions.put(0, "admin:refresh");

        // Slots 1, 2, 3: Left Separators
        ItemStack sep = ItemUtil.createPane("GRAY", "<dark_gray>✦</dark_gray>");
        inventory.setItem(1, sep);
        inventory.setItem(2, sep);
        inventory.setItem(3, sep);
        slotActions.put(1, "noop");
        slotActions.put(2, "noop");
        slotActions.put(3, "noop");

        // Slot 4: Current View Breadcrumb / Badge
        Material icon = badgeIcon != null ? badgeIcon : Material.COMPASS;
        List<String> lore = badgeLore != null ? badgeLore : Collections.singletonList("<gray>Active view in enterprise console.</gray>");
        inventory.setItem(4, createGuiItem(icon, viewBadgeTitle, lore, true));
        slotActions.put(4, "noop");

        // Slots 5, 6, 7: Right Separators
        inventory.setItem(5, sep);
        inventory.setItem(6, sep);
        inventory.setItem(7, sep);
        slotActions.put(5, "noop");
        slotActions.put(6, "noop");
        slotActions.put(7, "noop");

        // Slot 8: Quick Refresh Action
        inventory.setItem(8, createGuiItem(mat("SPYGLASS", "COMPASS"), "<gradient:#4E65FF:#92EFFD><b>🔄 Quick Refresh</b></gradient>", Collections.singletonList("<gray>Click to reload active view.</gray>"), false, 90004));
        slotActions.put(8, "admin:refresh");
    }

    /**
     * Standardized Enterprise Footer Control Bar (Row 5: slots 45-53).
     * Symmetrically balanced with persistent navigation arrows (never leaves empty slot holes).
     */
    private void renderFooter(boolean hasBack, @Nullable String backAction, boolean hasPaging, int curPage, int maxPages, @Nullable String pageActionBase, @Nullable ItemStack centerItem, @Nullable String centerAction) {
        ItemStack sep = ItemUtil.createPane("GRAY", "<dark_gray>✦</dark_gray>");

        // Slot 45: Back Navigation Button
        if (hasBack && backAction != null) {
            inventory.setItem(45, createGuiItem(Material.ARROW, "<yellow><b>◀ Back</b></yellow>", Collections.singletonList("<gray>Return to previous view.</gray>"), false, 90008));
            slotActions.put(45, backAction);
        } else {
            inventory.setItem(45, sep);
            slotActions.put(45, "noop");
        }

        // Slot 46: Separator
        inventory.setItem(46, sep);
        slotActions.put(46, "noop");

        // Slot 47: Previous Page (Always populated to prevent asymmetric holes)
        if (hasPaging && pageActionBase != null) {
            if (curPage > 0) {
                inventory.setItem(47, createGuiItem(Material.SPECTRAL_ARROW, "<yellow><b>◀ Previous Page (" + curPage + "/" + maxPages + ")</b></yellow>", Collections.emptyList(), false, 90008));
                slotActions.put(47, pageActionBase + ":" + (curPage - 1));
            } else {
                inventory.setItem(47, ItemUtil.createDye("GRAY", "<dark_gray>◀ First Page</dark_gray>", Collections.singletonList("<gray>You are at the start.</gray>")));
                slotActions.put(47, "noop");
            }
        } else {
            inventory.setItem(47, sep);
            slotActions.put(47, "noop");
        }

        // Slot 48: Separator
        inventory.setItem(48, sep);
        slotActions.put(48, "noop");

        // Slot 49: Center Action / Info Item
        if (centerItem != null) {
            inventory.setItem(49, centerItem);
            if (centerAction != null) {
                slotActions.put(49, centerAction);
            }
        } else {
            inventory.setItem(49, sep);
            slotActions.put(49, "noop");
        }

        // Slot 50: Separator
        inventory.setItem(50, sep);
        slotActions.put(50, "noop");

        // Slot 51: Next Page (Always populated to prevent asymmetric holes)
        if (hasPaging && pageActionBase != null) {
            if (curPage < maxPages - 1) {
                inventory.setItem(51, createGuiItem(Material.SPECTRAL_ARROW, "<yellow><b>Next Page (" + (curPage + 2) + "/" + maxPages + ") ▶</b></yellow>", Collections.emptyList(), false, 90009));
                slotActions.put(51, pageActionBase + ":" + (curPage + 1));
            } else {
                inventory.setItem(51, ItemUtil.createDye("GRAY", "<dark_gray>Last Page ▶</dark_gray>", Collections.singletonList("<gray>You are at the end.</gray>")));
                slotActions.put(51, "noop");
            }
        } else {
            inventory.setItem(51, sep);
            slotActions.put(51, "noop");
        }

        // Slot 52: Separator
        inventory.setItem(52, sep);
        slotActions.put(52, "noop");

        // Slot 53: Close Button (Always present and styled)
        inventory.setItem(53, createGuiItem(Material.BARRIER, "<red><b>Close</b></red>", Collections.singletonList("<gray>Exit admin panel.</gray>"), false, 90010));
        slotActions.put(53, "admin:close");
    }

    /**
     * Draws a clean separator dividing line across an entire row.
     */
    private void renderSeparatorRow(int row) {
        ItemStack line = ItemUtil.createPane("GRAY", "<dark_gray>─</dark_gray>");
        int start = row * 9;
        for (int i = 0; i < 9; i++) {
            inventory.setItem(start + i, line);
            slotActions.put(start + i, "noop");
        }
    }

    // ==========================================
    // 1. MAIN DASHBOARD
    // ==========================================
    private void renderDashboard() {
        int totalStickers = plugin.getStickerManager().getAllStickers().size();
        int totalCategories = plugin.getStickerManager().getCategories().size();
        String activeLang = plugin.getLanguageManager().getServerLanguage().toUpperCase();
        String sha1 = plugin.getResourcePackManager() != null ? plugin.getResourcePackManager().getCachedSha1() : "N/A";
        String shortSha1 = sha1.length() > 10 ? sha1.substring(0, 10) + "..." : sha1;
        long packSizeKb = 0;
        File zip = new File(plugin.getDataFolder(), "VebaStickers_ResourcePack.zip");
        if (zip.exists()) {
            packSizeKb = zip.length() / 1024;
        }
        String httpStatus = plugin.getConfigManager().isHttpServerEnabled() ? ("<green>ONLINE (" + plugin.getConfigManager().getHttpServerPort() + ")</green>") : "<red>OFFLINE</red>";
        boolean lp = plugin.getPermissionManager().isLuckPermsHooked();
        boolean updateAvail = plugin.getUpdateChecker() != null && plugin.getUpdateChecker().isUpdateAvailable();

        // Row 0: Full Enterprise Header
        renderHeader("<gradient:#FF5555:#FFAA00><b>⚡ Admin Dashboard</b></gradient>", Material.NETHER_STAR, Arrays.asList(
                "<gray>System Status: <green>Operational</green></gray>",
                "<yellow>▶ Click to refresh</yellow>"
        ));

        // Row 1: Content & Architecture Modules
        // Slot 10: Pack Manager
        List<String> packLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Browse available packs,</gray>",
                "<gray>create new categories and</gray>",
                "<gray>manage VIP permissions.</gray>",
                "",
                "<yellow>▶ Click to Manage Packs</yellow>"
        );
        inventory.setItem(10, createGuiItem(mat("CHEST_MINECART", "STORAGE_MINECART"), "<gradient:#4E65FF:#92EFFD><b>📦 Pack & Category Manager</b></gradient>", packLore, false));
        slotActions.put(10, "admin:view_packs");

        // Slot 12: Sticker Browser
        List<String> stickerLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Visually inspect all stickers,</gray>",
                "<gray>move between categories, adjust</gray>",
                "<gray>permissions and size profiles.</gray>",
                "",
                "<yellow>▶ Open Sticker Browser</yellow>"
        );
        inventory.setItem(12, createGuiItem(Material.ITEM_FRAME, "<gradient:#FF8C00:#FFD700><b>🖼️ Sticker Browser & Inspector</b></gradient>", stickerLore, false));
        slotActions.put(12, "admin:view_stickers:0:all");

        // Slot 14: LuckPerms Matrix
        List<String> lpLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>LuckPerms Status: " + (lp ? "<green>Connected ✔</green>" : "<red>Not Connected ✖</red>") + "</gray>",
                "<gray>Grant pack access to groups</gray>",
                "<gray>(default, vip, mvp) with 1-click.</gray>",
                "",
                "<yellow>▶ Open Permission Hub</yellow>"
        );
        inventory.setItem(14, createGuiItem(mat("TOTEM_OF_UNDYING", "TOTEM"), "<gradient:#A8FF78:#78FFD6><b>👑 LuckPerms & Permissions</b></gradient>", lpLore, lp));
        slotActions.put(14, "admin:view_luckperms");

        // Slot 16: Live Settings
        List<String> cfgLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Toggle HTTP server, cooldowns,</gray>",
                "<gray>sound effects and chat settings</gray>",
                "<gray>instantly in-game.</gray>",
                "",
                "<yellow>▶ Manage Live Settings</yellow>"
        );
        inventory.setItem(16, createGuiItem(mat("COMPARATOR", "REDSTONE_COMPARATOR"), "<gradient:#FFD700:#FFA500><b>⚙️ Live Plugin Settings</b></gradient>", cfgLore, false));
        slotActions.put(16, "admin:view_settings");

        // Row 2: Diagnostics & Operations Modules
        // Slot 20: Server Language Selector
        List<String> langLore = replaceLore(msgList("admin-gui.lang-lore", Arrays.asList(
                "<gray>Current: <white>{current}</white></gray>",
                "<yellow>▶ Click to switch server language</yellow>"
        )), Collections.singletonMap("current", activeLang));
        inventory.setItem(20, createGuiItem(Material.BOOK, msg("admin-gui.lang-title", "<light_purple><b>🌐 Server Language Selector</b></light_purple>"), langLore, false, 90007));
        slotActions.put(20, "admin:view_languages");

        // Slot 22 (Centerpiece): System Health & Diagnostics Hub
        Map<String, String> statusPh = new HashMap<>();
        statusPh.put("lang", activeLang);
        statusPh.put("stickers", String.valueOf(totalStickers));
        statusPh.put("categories", String.valueOf(totalCategories));
        statusPh.put("http", httpStatus);
        statusPh.put("sha1", shortSha1);
        statusPh.put("size", String.valueOf(packSizeKb));
        List<String> statusLore = replaceLore(msgList("admin-gui.status-lore", Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Active Language: <white>{lang}</white></gray>",
                "<gray>Total Stickers: <gold>{stickers}</gold></gray>",
                "<gray>Total Categories: <gold>{categories}</gold></gray>",
                "<gray>HTTP Server: <white>{http}</white></gray>",
                "<gray>SHA-1 Hash: <yellow>{sha1}</yellow></gray>",
                "<gray>Pack Size: <aqua>{size} KB</aqua></gray>",
                "<dark_gray>────────────────────</dark_gray>"
        )), statusPh);
        inventory.setItem(22, createGuiItem(Material.BEACON, msg("admin-gui.status-title", "<gradient:#4E65FF:#92EFFD><b>⚡ System Overview & Health</b></gradient>"), statusLore, true));
        slotActions.put(22, "admin:refresh");

        // Slot 24: Usage Analytics
        List<String> statsLore = msgList("admin-gui.stats-lore", Arrays.asList(
                "<gray>View top sent stickers across server.</gray>",
                "<yellow>▶ Click to view leaderboard</yellow>"
        ));
        inventory.setItem(24, createGuiItem(Material.GOLD_INGOT, msg("admin-gui.stats-title", "<yellow><b>📊 Live Usage Analytics</b></yellow>"), statsLore, false));
        slotActions.put(24, "admin:view_stats");

        // Row 3: Moderation, Players, Discord & Commands
        // Slot 28: Player-Based Permissions
        List<String> playerPermLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Grant/revoke pack or sticker</gray>",
                "<gray>permissions for online players.</gray>",
                "",
                "<yellow>▶ Open Player Permissions</yellow>"
        );
        inventory.setItem(28, createGuiItem(mat("PLAYER_HEAD", "SKULL_ITEM"), "<aqua><b>👤 Player Permission Matrix</b></aqua>", playerPermLore, false));
        slotActions.put(28, "admin:lp_view_players");
        slotActions.put(29, "admin:lp_view_players");

        // Slot 30: Moderation & Bans
        List<String> modLore = msgList("admin-gui.moderation-lore", Arrays.asList(
                "<gray>View and unban players restricted from stickers.</gray>",
                "<yellow>▶ Click to view banned players</yellow>"
        ));
        inventory.setItem(30, createGuiItem(mat("IRON_BARS", "IRON_FENCE"), msg("admin-gui.moderation-title", "<red><b>🔨 Moderation & Ban List</b></red>"), modLore, false));
        slotActions.put(30, "admin:view_moderation");
        slotActions.put(31, "admin:view_moderation");

        // Slot 32: Discord Webhook Hub
        boolean discordMaster = plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isMasterEnabled();
        String discordUrl = plugin.getDiscordWebhookManager() != null ? plugin.getDiscordWebhookManager().getWebhookUrl() : "";
        List<String> discordLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Master Bridge: " + (discordMaster ? "<green>ACTIVE</green>" : "<red>DISABLED</red>") + "</gray>",
                "<gray>Target Channel: " + (discordUrl.isEmpty() ? "<red>Not Configured</red>" : "<white>Configured</white>") + "</gray>",
                "<gray>Chat Mirroring, Sticker Embeds,</gray>",
                "<gray>Advancements, Deaths, Joins/Quits</gray>",
                "",
                "<yellow>▶ Open 54-Slot Discord Settings</yellow>"
        );
        inventory.setItem(32, createGuiItem(mat("ECHO_SHARD", "ENDER_PEARL", "EMERALD"), "<gradient:#5865F2:#57F287><b>✦ Discord Webhook Hub ✦</b></gradient>", discordLore, discordMaster));
        slotActions.put(32, "admin:view_discord");

        // Slot 34: Documentation & Help Guide
        List<String> docLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>View command reference and</gray>",
                "<gray>configuration instructions.</gray>",
                "",
                "<yellow>▶ Print Chat Help Guide</yellow>"
        );
        inventory.setItem(34, createGuiItem(mat("WRITABLE_BOOK", "BOOK_AND_QUILL"), "<light_purple><b>📖 Command Reference Guide</b></light_purple>", docLore, false));
        slotActions.put(33, "admin:help_info");
        slotActions.put(34, "admin:help_info");

        // Row 4: Framing Divider Line
        renderSeparatorRow(4);

        // Row 5: Action Bar Controls
        // Slot 45: Rebuild Pack
        List<String> rebuildLore = msgList("admin-gui.rebuild-lore", Arrays.asList(
                "<gray>Regenerates Java textures, 3x3 tiles,</gray>",
                "<gray>Bedrock .mcpack, and updates SHA-1.</gray>",
                "<yellow>▶ Click to execute sync</yellow>"
        ));
        inventory.setItem(45, createGuiItem(Material.ANVIL, msg("admin-gui.rebuild-title", "<green><b>🔄 Rebuild & Sync Resource Pack</b></green>"), rebuildLore, false));
        slotActions.put(45, "admin:rebuild_pack");

        // Slot 46: Import & Migration Hub
        List<String> importLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gold>⚠ BETA Feature</gold> <gray>- Back up first!</gray>",
                "<gray>Migrate from ItemsAdder, Oraxen,</gray>",
                "<gray>Nexo, local ZIPs or URL/GDrive.</gray>",
                "<gray>Includes Dry-Run & Rollback!</gray>",
                "",
                "<yellow>▶ Open Import & Migration Hub</yellow>"
        );
        inventory.setItem(46, createGuiItem(Material.HOPPER, "<aqua><b>📥 Import & Migration Hub</b></aqua> <gold><b>[BETA]</b></gold>", importLore, false));
        slotActions.put(46, "admin:view_import");

        // Slot 47: Reload Configs
        List<String> reloadLore = msgList("admin-gui.reload-lore", Arrays.asList(
                "<gray>Reloads config.yml, stickers.yml, and languages.</gray>",
                "<yellow>▶ Click to reload</yellow>"
        ));
        inventory.setItem(47, createGuiItem(mat("REDSTONE_TORCH", "REDSTONE_TORCH_ON"), msg("admin-gui.reload-title", "<gold><b>⚙ Reload Configurations</b></gold>"), reloadLore, false));
        slotActions.put(47, "admin:reload_all");

        // Slot 48: Separator
        ItemStack sep = ItemUtil.createPane("GRAY", "<dark_gray>✦</dark_gray>");
        inventory.setItem(48, sep);
        slotActions.put(48, "noop");

        // Slot 49: GitHub Update Center
        List<String> updateLore = new ArrayList<>();
        updateLore.add("<dark_gray>────────────────────</dark_gray>");
        updateLore.add("<gray>Current Version: <white>v" + plugin.getDescription().getVersion() + "</white></gray>");
        if (updateAvail) {
            updateLore.add("<gray>Latest Release: <gold>v" + plugin.getUpdateChecker().getLatestVersion() + "</gold></gray>");
            updateLore.add("<green>✔ Update is ready to install!</green>");
            updateLore.add("<dark_gray>────────────────────</dark_gray>");
            updateLore.add("<gold><b>▶ Click to 1-Click Download & Update</b></gold>");
        } else {
            updateLore.add("<green>✔ You are running the latest version.</green>");
            updateLore.add("<dark_gray>────────────────────</dark_gray>");
            updateLore.add("<yellow>▶ Click to re-check GitHub</yellow>");
        }
        inventory.setItem(49, createGuiItem(updateAvail ? Material.EMERALD : Material.COMPASS,
                updateAvail ? "<gradient:#FFD700:#FFA500><b>⚡ 1-Click Update Available!</b></gradient>" : "<gradient:#4E65FF:#92EFFD><b>⚡ Check for Updates</b></gradient>",
                updateLore, updateAvail));
        slotActions.put(49, updateAvail ? "admin:download_update" : "admin:check_update");

        // Slot 50: Separator
        inventory.setItem(50, sep);
        slotActions.put(50, "noop");

        // Slot 51: Web Server Info
        List<String> webLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Status: " + httpStatus + "</gray>",
                "",
                "<yellow>▶ Click to view web server details</yellow>"
        );
        inventory.setItem(51, createGuiItem(Material.DAYLIGHT_DETECTOR, "<aqua><b>🌐 Web Server Status</b></aqua>", webLore, false));
        slotActions.put(51, "admin:web_server_info");

        // Slot 52: Separator
        inventory.setItem(52, sep);
        slotActions.put(52, "noop");

        // Slot 53: Close Menu
        inventory.setItem(53, createGuiItem(Material.BARRIER, "<red><b>Close</b></red>", Collections.singletonList("<gray>Exit admin dashboard.</gray>"), false, 90010));
        slotActions.put(53, "admin:close");
    }

    // ==========================================
    // 2. PACK & CATEGORY MANAGER
    // ==========================================
    private void renderPackManager() {
        List<StickerCategory> cats = new ArrayList<>(plugin.getStickerManager().getCategories());
        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        renderHeader("<gradient:#4E65FF:#92EFFD><b>📦 Pack & Category Manager (" + cats.size() + ")</b></gradient>", mat("CHEST_MINECART", "STORAGE_MINECART"), Arrays.asList(
                "<gray>Define categories, adjust permissions</gray>",
                "<gray>and configure VIP access.</gray>"
        ));

        for (int i = 0; i < cats.size() && i < gridSlots.length; i++) {
            StickerCategory cat = cats.get(i);
            int count = plugin.getStickerManager().getStickersByCategory(cat.getId()).size();
            String perm = cat.getPermission();
            String permText = (perm != null && !perm.isEmpty()) ? ("<gold>" + perm + "</gold>") : "<green>Public (No Perm)</green>";

            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>ID: <yellow>" + cat.getId() + "</yellow></gray>",
                    "<gray>Stickers: <white>" + count + " items</white></gray>",
                    "<gray>Required Perm: " + permText + "</gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Left Click: Details & Permissions</yellow>",
                    "<red>▶ Right Click: Delete Category</red>"
            );

            inventory.setItem(gridSlots[i], createGuiItem(cat.getIcon(), cat.getName(), lore, false));
            slotActions.put(gridSlots[i], "admin:pack_action:" + cat.getId());
        }

        renderSeparatorRow(4);

        // Footer Actions
        ItemStack createItem = createGuiItem(Material.EMERALD, "<green><b>➕ Create New Category</b></green>", Arrays.asList(
                "<gray>Define a new empty category</gray>",
                "<gray>or VIP sticker pack.</gray>",
                "",
                "<yellow>▶ Click to Create</yellow>"
        ), false);

        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, createItem, "admin:prompt_create_category");

        // Custom Slot 51 in Pack Manager: Import & Migration Hub
        inventory.setItem(51, createGuiItem(Material.HOPPER, "<aqua><b>📥 Import & Migrate</b></aqua> <gold><b>[BETA]</b></gold>", Arrays.asList(
                "<gold>⚠ BETA:</gold> <gray>Back up configs before importing.</gray>",
                "<gray>ItemsAdder, Oraxen, Nexo,</gray>",
                "<gray>local ZIPs or remote URLs.</gray>"
        ), false));
        slotActions.put(51, "admin:view_import");
    }

    // ==========================================
    // 3. PACK DETAILS
    // ==========================================
    private void renderPackDetails() {
        if (selectedId == null) return;
        StickerCategory cat = plugin.getStickerManager().getCategory(selectedId);
        if (cat == null) return;

        List<Sticker> stickers = plugin.getStickerManager().getStickersByCategory(cat.getId());
        String perm = cat.getPermission();
        String permText = (perm != null && !perm.isEmpty()) ? ("<gold>" + perm + "</gold>") : "<green>Public (No Perm)</green>";

        renderHeader("<gradient:#4E65FF:#92EFFD><b>📦 Pack: " + cat.getName() + "</b></gradient>", cat.getIcon(), Arrays.asList(
                "<gray>ID: <yellow>" + cat.getId() + "</yellow></gray>",
                "<gray>Stickers: <white>" + stickers.size() + " items</white></gray>",
                "<gray>Permission: " + permText + "</gray>"
        ));

        // Slot 13: Pack Overview Badge
        List<String> infoLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>ID: <yellow>" + cat.getId() + "</yellow></gray>",
                "<gray>Sticker Count: <white>" + stickers.size() + " stickers</white></gray>",
                "<gray>Permission Node: " + permText + "</gray>",
                "<dark_gray>────────────────────</dark_gray>"
        );
        inventory.setItem(13, createGuiItem(cat.getIcon(), cat.getName(), infoLore, true));
        slotActions.put(13, "noop");

        // Slot 20: View Stickers inside Pack
        List<String> viewStickersLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Browse and inspect the " + stickers.size() + "</gray>",
                "<gray>stickers belonging to this pack.</gray>",
                "",
                "<yellow>▶ View Stickers</yellow>"
        );
        inventory.setItem(20, createGuiItem(Material.ITEM_FRAME, "<gold><b>🖼️ View Pack Stickers</b></gold>", viewStickersLore, false));
        slotActions.put(20, "admin:filter_category:" + cat.getId());

        // Slot 22: Configure Rank Permissions (LuckPerms)
        List<String> lpLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Pack Node: <yellow>vebastickers.pack." + cat.getId().toLowerCase() + "</yellow></gray>",
                "<gray>Toggle access permissions for</gray>",
                "<gray>ranks (VIP, MVP, etc.) with 1-click.</gray>",
                "",
                "<yellow>▶ Manage Group Permissions</yellow>"
        );
        inventory.setItem(22, createGuiItem(mat("TOTEM_OF_UNDYING", "TOTEM"), "<green><b>👑 Configure Rank Permissions</b></green>", lpLore, false));
        slotActions.put(22, "admin:lp_pack_groups:" + cat.getId());

        // Slot 24: Toggle Public / VIP Requirement
        boolean isVip = (perm != null && !perm.isEmpty());
        List<String> permToggleLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Current State: " + (isVip ? "<gold>VIP / Permission Protected</gold>" : "<green>Public (Free)</green>") + "</gray>",
                "",
                isVip ? "<yellow>▶ Click to Make Public</yellow>" : "<yellow>▶ Click to Add VIP Perm (vebastickers.pack." + cat.getId() + ")</yellow>"
        );
        inventory.setItem(24, createGuiItem(isVip ? mat("GOLDEN_HELMET", "GOLD_HELMET") : mat("CHAINMAIL_HELMET", "CHAINMAIL_HELMET"), "<yellow><b>🔑 Toggle Permission Requirement</b></yellow>", permToggleLore, isVip));
        slotActions.put(24, "admin:toggle_pack_perm:" + cat.getId());

        // Slot 31: Delete Category
        List<String> deleteLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Deletes this category and moves</gray>",
                "<gray>contained stickers to 'default'.</gray>",
                "",
                "<red>▶ Permanently Delete Pack</red>"
        );
        inventory.setItem(31, createGuiItem(Material.TNT, "<red><b>🗑️ Delete Pack</b></red>", deleteLore, false));
        slotActions.put(31, "admin:delete_pack:" + cat.getId());

        renderSeparatorRow(4);
        renderFooter(true, "admin:view_packs", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 4. STICKER BROWSER (Paginated & Filterable)
    // ==========================================
    private void renderStickerBrowser() {
        List<Sticker> all;
        if (filter != null && !filter.isEmpty() && !"all".equalsIgnoreCase(filter)) {
            all = plugin.getStickerManager().getStickersByCategory(filter);
        } else {
            all = new ArrayList<>(plugin.getStickerManager().getAllStickers());
        }

        int pageSize = 28;
        int maxPages = Math.max(1, (int) Math.ceil((double) all.size() / pageSize));
        int curPage = Math.min(page, maxPages - 1);
        int startIndex = curPage * pageSize;
        int endIndex = Math.min(startIndex + pageSize, all.size());

        String activeFilterName = (filter != null && !filter.isEmpty() && !"all".equalsIgnoreCase(filter)) ? filter.toUpperCase() : "ALL";

        renderHeader("<gradient:#FF8C00:#FFD700><b>🖼️ Stickers: " + activeFilterName + " (" + all.size() + ")</b></gradient>", Material.ITEM_FRAME, Arrays.asList(
                "<gray>Page " + (curPage + 1) + " of " + maxPages + "</gray>",
                "<gray>Filter: <yellow>" + activeFilterName + "</yellow></gray>"
        ));

        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };

        for (int i = startIndex; i < endIndex; i++) {
            int slotIdx = i - startIndex;
            if (slotIdx >= gridSlots.length) break;

            Sticker s = all.get(i);
            int usages = plugin.getPlayerDataManager().getUsageCount(s.getId());
            String perm = s.getPermission() != null ? ("<gold>" + s.getPermission() + "</gold>") : "<gray>Inherit Pack</gray>";

            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>ID: <white>" + s.getId() + "</white></gray>",
                    "<gray>Code: <aqua>" + s.getCode() + "</aqua></gray>",
                    "<gray>Pack: <yellow>" + s.getCategory() + "</yellow></gray>",
                    "<gray>Perm: " + perm + "</gray>",
                    "<gray>CMD: <gold>" + s.getCustomModelData() + "</gold></gray>",
                    "<gray>Usages: <white>" + usages + " times</white></gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Click to Edit / Move</yellow>"
            );

            inventory.setItem(gridSlots[slotIdx], createGuiItem(s.getIconMaterial(), s.getName(), lore, false, s.getCustomModelData()));
            slotActions.put(gridSlots[slotIdx], "admin:edit_sticker:" + s.getId());
        }

        // Fill remaining grid slots in page with subtle spacer so no jagged holes
        for (int slotIdx = (endIndex - startIndex); slotIdx < gridSlots.length; slotIdx++) {
            inventory.setItem(gridSlots[slotIdx], ItemUtil.createPane("GRAY", " "));
            slotActions.put(gridSlots[slotIdx], "noop");
        }

        // Center Filter Button in Footer
        List<String> filterLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Active Filter: <yellow>" + activeFilterName + "</yellow></gray>",
                "<gray>Matching Results: <gold>" + all.size() + " stickers</gold></gray>",
                "",
                "<yellow>▶ Click to Cycle Filter</yellow>"
        );
        ItemStack filterBtn = createGuiItem(Material.COMPASS, "<gold><b>🔍 Filter: " + activeFilterName + "</b></gold>", filterLore, false, 90004);

        renderFooter(true, "admin:back_dashboard", true, curPage, maxPages, "admin:view_stickers", filterBtn, "admin:cycle_browser_filter:" + curPage + ":" + (filter != null ? filter : "all"));
    }

    // ==========================================
    // 5. STICKER EDITOR & INSPECTOR
    // ==========================================
    private void renderStickerEditor() {
        if (selectedId == null) return;
        Sticker s = plugin.getStickerManager().getStickerById(selectedId);
        if (s == null) return;

        int usages = plugin.getPlayerDataManager().getUsageCount(s.getId());
        String perm = s.getPermission() != null ? ("<gold>" + s.getPermission() + "</gold>") : "<green>Inherit Pack Perm (Default)</green>";

        renderHeader("<gradient:#FF8C00:#FFD700><b>🖼️ Edit: " + s.getName() + "</b></gradient>", s.getIconMaterial(), Arrays.asList(
                "<gray>ID: <white>" + s.getId() + "</white></gray>",
                "<gray>Code: <aqua>" + s.getCode() + "</aqua></gray>",
                "<gray>Category: <yellow>" + s.getCategory() + "</yellow></gray>"
        ));

        // Slot 13: Large Sticker Preview
        List<String> displayLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>ID: <white>" + s.getId() + "</white></gray>",
                "<gray>Code: <aqua>" + s.getCode() + "</aqua></gray>",
                "<gray>Current Pack: <yellow>" + s.getCategory() + "</yellow></gray>",
                "<gray>CustomModelData: <gold>" + s.getCustomModelData() + "</gold></gray>",
                "<gray>Total Sent: <white>" + usages + " times</white></gray>",
                "<dark_gray>────────────────────</dark_gray>"
        );
        inventory.setItem(13, createGuiItem(s.getIconMaterial(), s.getName(), displayLore, true, s.getCustomModelData()));
        slotActions.put(13, "noop");

        // Slot 20: Test in Chat
        List<String> testLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Send sticker directly to chat</gray>",
                "<gray>to test alignment and size.</gray>",
                "",
                "<yellow>▶ Test in Chat</yellow>"
        );
        inventory.setItem(20, createGuiItem(mat("WRITABLE_BOOK", "BOOK_AND_QUILL"), "<aqua><b>💬 Test in Chat</b></aqua>", testLore, false));
        slotActions.put(20, "admin:test_sticker:" + s.getId());

        // Slot 21: Give Item to Hand
        List<String> giveLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Spawns the HD custom model item</gray>",
                "<gray>directly into your inventory.</gray>",
                "",
                "<yellow>▶ Give Model Item</yellow>"
        );
        inventory.setItem(21, createGuiItem(Material.DIAMOND, "<gold><b>🎁 Get Model Item in Hand</b></gold>", giveLore, false));
        slotActions.put(21, "admin:give_sticker_item:" + s.getId());

        // Slot 23: Move to Another Pack
        List<String> moveLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Current Pack: <yellow>" + s.getCategory() + "</yellow></gray>",
                "<gray>Move sticker to another category</gray>",
                "<gray>or VIP pack with 1-click.</gray>",
                "",
                "<yellow>▶ Move to Another Pack</yellow>"
        );
        inventory.setItem(23, createGuiItem(Material.ENDER_CHEST, "<light_purple><b>📂 Move to Another Pack</b></light_purple>", moveLore, false));
        slotActions.put(23, "admin:pick_category_move:" + s.getId());

        // Slot 24: Permission Mode
        List<String> permLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Current Perm: " + perm + "</gray>",
                "",
                "<yellow>▶ Click to Cycle Permission Node</yellow>",
                "<gray>(Inherit Pack <-> sticker.use." + s.getId() + ")</gray>"
        );
        inventory.setItem(24, createGuiItem(Material.TRIPWIRE_HOOK, "<yellow><b>🔑 Edit Permission Mode</b></yellow>", permLore, false));
        slotActions.put(24, "admin:cycle_sticker_perm:" + s.getId());

        // Slot 29: LuckPerms Quick Grant
        List<String> lpGrantLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Grant or revoke this sticker's</gray>",
                "<gray>permission on LuckPerms groups.</gray>",
                "",
                "<yellow>▶ LuckPerms Quick Grant</yellow>"
        );
        inventory.setItem(29, createGuiItem(mat("TOTEM_OF_UNDYING", "TOTEM"), "<green><b>👑 Grant / Revoke on Groups</b></green>", lpGrantLore, false));
        slotActions.put(29, "admin:lp_sticker_groups:" + s.getId());

        // Slot 33: Delete Sticker
        List<String> deleteLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Permanently deletes the sticker,</gray>",
                "<gray>textures, and rebuilds the pack.</gray>",
                "",
                "<red>▶ Delete Sticker Permanently</red>"
        );
        inventory.setItem(33, createGuiItem(Material.LAVA_BUCKET, "<red><b>🗑️ Delete Sticker</b></red>", deleteLore, false));
        slotActions.put(33, "admin:delete_sticker:" + s.getId());

        renderSeparatorRow(4);
        renderFooter(true, "admin:view_stickers:0:all", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 6. STICKER MOVE PICKER (Category Selector)
    // ==========================================
    private void renderStickerMovePicker() {
        if (selectedId == null) return;
        Sticker s = plugin.getStickerManager().getStickerById(selectedId);
        if (s == null) return;

        List<StickerCategory> cats = new ArrayList<>(s.isSticker()
                ? plugin.getStickerManager().getStickerCategories()
                : plugin.getStickerManager().getEmojiCategories());
        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        renderHeader("<gradient:#FFAA00:#FF5555><b>📂 Move: " + s.getId() + "</b></gradient>", Material.ENDER_CHEST, Arrays.asList(
                "<gray>Select target pack for sticker:</gray>",
                "<yellow>" + s.getName() + " (" + s.getCode() + ")</yellow>"
        ));

        for (int i = 0; i < cats.size() && i < gridSlots.length; i++) {
            StickerCategory cat = cats.get(i);
            boolean isCurrent = cat.getId().equalsIgnoreCase(s.getCategory());

            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Category: <yellow>" + cat.getId() + "</yellow></gray>",
                    isCurrent ? "<green>✔ Already in this pack</green>" : "<yellow>▶ Click to Move to this Pack</yellow>",
                    "<dark_gray>────────────────────</dark_gray>"
            );

            inventory.setItem(gridSlots[i], createGuiItem(cat.getIcon(), cat.getName(), lore, isCurrent));
            if (!isCurrent) {
                slotActions.put(gridSlots[i], "admin:confirm_move:" + s.getId() + ":" + cat.getId());
            } else {
                slotActions.put(gridSlots[i], "noop");
            }
        }

        renderSeparatorRow(4);
        renderFooter(true, "admin:edit_sticker:" + s.getId(), false, 0, 1, null, null, null);
    }

    // ==========================================
    // 7. LUCKPERMS GROUPS MATRIX
    // ==========================================
    private void renderLuckPermsGroups() {
        List<String> groups = plugin.getPermissionManager().getLuckPermsGroups();
        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25
        };

        String stickerTarget = (selectedId != null && selectedId.startsWith("sticker:"))
                ? selectedId.substring("sticker:".length())
                : null;

        renderHeader("<gradient:#A8FF78:#78FFD6><b>👑 LuckPerms Groups (" + groups.size() + ")</b></gradient>", mat("TOTEM_OF_UNDYING", "TOTEM"),
                stickerTarget != null
                        ? Arrays.asList("<gray>Toggle permission <yellow>sticker.use." + stickerTarget + "</yellow></gray>", "<gray>directly for each LuckPerms group.</gray>")
                        : Arrays.asList("<gray>Configure group permissions,</gray>", "<gray>bypass nodes and pack access.</gray>"));

        for (int i = 0; i < groups.size() && i < gridSlots.length; i++) {
            String grp = groups.get(i);
            boolean hasAll = plugin.getPermissionManager().hasGroupPermission(grp, "sticker.use.*") || plugin.getPermissionManager().hasGroupPermission(grp, "vebastickers.pack.*");
            boolean hasBypass = plugin.getPermissionManager().hasGroupPermission(grp, "sticker.bypass.cooldown");
            boolean hasAdmin = plugin.getPermissionManager().hasGroupPermission(grp, "sticker.admin");

            List<String> lore;
            String actionToken;
            boolean glow;
            if (stickerTarget != null) {
                String sNode = "sticker.use." + stickerTarget;
                boolean hasSticker = plugin.getPermissionManager().hasGroupPermission(grp, sNode);
                lore = Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Group Name: <gold>" + grp.toUpperCase() + "</gold></gray>",
                        "<gray>Permission: <yellow>" + sNode + "</yellow></gray>",
                        "<gray>Status: " + (hasSticker ? "<green>GRANTED ✔</green>" : "<red>NOT GRANTED ✖</red>") + "</gray>",
                        "<dark_gray>────────────────────</dark_gray>",
                        "<yellow>▶ Click to Toggle Sticker Permission</yellow>"
                );
                actionToken = "admin:lp_toggle_group_sticker:" + grp + ":" + stickerTarget;
                glow = hasSticker;
            } else {
                lore = Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Group Name: <gold>" + grp.toUpperCase() + "</gold></gray>",
                        "<gray>All Stickers (*): " + (hasAll ? "<green>YES</green>" : "<red>NO</red>") + "</gray>",
                        "<gray>Cooldown Bypass: " + (hasBypass ? "<green>YES</green>" : "<red>NO</red>") + "</gray>",
                        "<gray>Admin Privileges: " + (hasAdmin ? "<green>YES</green>" : "<red>NO</red>") + "</gray>",
                        "<dark_gray>────────────────────</dark_gray>",
                        "<yellow>▶ Click to Configure Pack Perms</yellow>"
                );
                actionToken = "admin:lp_group_details:" + grp;
                glow = hasAll;
            }

            Material mat = switch (grp.toLowerCase()) {
                case "admin", "owner" -> mat("NETHERITE_HELMET", "DIAMOND_HELMET");
                case "mvp", "vip+", "vip" -> mat("GOLDEN_HELMET", "GOLD_HELMET");
                default -> Material.IRON_HELMET;
            };

            inventory.setItem(gridSlots[i], createGuiItem(mat, "<gold><b>Group: " + grp.toUpperCase() + "</b></gold>", lore, glow));
            slotActions.put(gridSlots[i], actionToken);
        }

        // Slot 31: Online Players Matrix
        List<String> playersLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Grant/revoke pack or sticker</gray>",
                "<gray>permissions for online players.</gray>",
                "",
                "<yellow>▶ Open Player Permissions</yellow>"
        );
        inventory.setItem(31, createGuiItem(mat("PLAYER_HEAD", "SKULL_ITEM"), "<aqua><b>👤 Player-Based Permissions</b></aqua>", playersLore, false));
        slotActions.put(31, "admin:lp_view_players");

        renderSeparatorRow(4);
        String backAction = stickerTarget != null ? ("admin:edit_sticker:" + stickerTarget) : "admin:back_dashboard";
        renderFooter(true, backAction, false, 0, 1, null, null, null);
    }

    // ==========================================
    // 8. LUCKPERMS GROUP DETAILS (Pack Access Matrix)
    // ==========================================
    private void renderLuckPermsGroupDetails() {
        if (selectedId == null) return;
        String group = selectedId;
        List<StickerCategory> cats = new ArrayList<>(plugin.getStickerManager().getCategories());

        renderHeader("<gradient:#A8FF78:#78FFD6><b>👑 Group: " + group.toUpperCase() + "</b></gradient>", mat("GOLDEN_HELMET", "GOLD_HELMET"), Arrays.asList(
                "<gray>Toggle pack access for group <gold>" + group.toUpperCase() + "</gold></gray>"
        ));

        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25
        };

        for (int i = 0; i < cats.size() && i < gridSlots.length; i++) {
            StickerCategory cat = cats.get(i);
            String node = "vebastickers.pack." + cat.getId().toLowerCase();
            boolean has = plugin.getPermissionManager().hasGroupPermission(group, node) || plugin.getPermissionManager().hasGroupPermission(group, "sticker.use.*");

            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Pack: <yellow>" + cat.getId() + "</yellow></gray>",
                    "<gray>Permission Node: <white>" + node + "</white></gray>",
                    "<gray>Status: " + (has ? "<green>✔ GRANTED</green>" : "<red>✖ NOT GRANTED</red>") + "</gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Click to Toggle Permission</yellow>"
            );

            ItemStack dyeItem = has ?
                    ItemUtil.createDye("LIME", (has ? "<green>" : "<red>") + "<b>" + cat.getName() + "</b>", lore) :
                    ItemUtil.createDye("GRAY", (has ? "<green>" : "<red>") + "<b>" + cat.getName() + "</b>", lore);
            inventory.setItem(gridSlots[i], dyeItem);
            slotActions.put(gridSlots[i], "admin:lp_toggle_group_pack:" + group + ":" + cat.getId());
        }

        // Slot 28: Toggle Cooldown Bypass
        boolean hasBypass = plugin.getPermissionManager().hasGroupPermission(group, "sticker.bypass.cooldown");
        inventory.setItem(28, createGuiItem(ItemUtil.getClockMaterial(), "<yellow><b>Cooldown Bypass</b></yellow>", Arrays.asList(
                "<gray>Node: <white>sticker.bypass.cooldown</white></gray>",
                "<gray>Status: " + (hasBypass ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), hasBypass));
        slotActions.put(28, "admin:lp_toggle_group_bypass:" + group);

        // Slot 34: Toggle Admin Perm
        boolean hasAdmin = plugin.getPermissionManager().hasGroupPermission(group, "sticker.admin");
        inventory.setItem(34, createGuiItem(Material.COMMAND_BLOCK, "<gold><b>Admin Privileges</b></gold>", Arrays.asList(
                "<gray>Node: <white>sticker.admin</white></gray>",
                "<gray>Status: " + (hasAdmin ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), hasAdmin));
        slotActions.put(34, "admin:lp_toggle_group_admin:" + group);

        renderSeparatorRow(4);
        renderFooter(true, "admin:view_luckperms", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 9. LUCKPERMS PLAYERS VIEW
    // ==========================================
    private void renderLuckPermsPlayers() {
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        renderHeader("<gradient:#A8FF78:#78FFD6><b>👤 Online Players (" + online.size() + ")</b></gradient>", mat("PLAYER_HEAD", "SKULL_ITEM"), Arrays.asList(
                "<gray>Select an online player to view</gray>",
                "<gray>or modify their sticker permissions.</gray>"
        ));

        for (int i = 0; i < online.size() && i < gridSlots.length; i++) {
            Player p = online.get(i);
            String grp = plugin.getPermissionManager().getPrimaryGroup(p);

            ItemStack skull = ItemUtil.createPlayerHead("<gold><b>" + p.getName() + "</b></gold>", Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Primary Group: <yellow>" + (grp != null ? grp : "default") + "</yellow></gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Grant VIP Pack Permission</yellow>"
            ));
            ItemMeta meta = skull.getItemMeta();
            if (meta instanceof SkullMeta) {
                ((SkullMeta) meta).setOwningPlayer(p);
                skull.setItemMeta(meta);
            }
            inventory.setItem(gridSlots[i], skull);
            slotActions.put(gridSlots[i], "admin:lp_player_actions:" + p.getName());
        }

        renderSeparatorRow(4);
        renderFooter(true, "admin:view_luckperms", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 10. LIVE CONFIG SETTINGS
    // ==========================================
    private void renderConfigSettings() {
        boolean http = plugin.getConfigManager().isHttpServerEnabled();
        boolean sound = plugin.getConfigManager().isSoundEnabled();
        boolean inline = plugin.getConfigManager().isInlineStickersEnabled();
        double cd = plugin.getConfigManager().getCooldownSeconds();
        boolean packJoin = plugin.getConfigManager().isPackSendOnJoin();
        boolean showLocked = plugin.getConfigManager().isGuiShowLocked();
        boolean tooltip = plugin.getConfigManager().isHoverTooltipEnabled();

        boolean eco = plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled();
        boolean holo = plugin.getFloatingStickerManager() != null && plugin.getFloatingStickerManager().isEnabled();

        renderHeader("<gradient:#FFD700:#FFA500><b>⚙️ Live Plugin Settings</b></gradient>", mat("COMPARATOR", "REDSTONE_COMPARATOR"), Arrays.asList(
                "<gray>Toggle plugin features and</gray>",
                "<gray>mechanics live in-game.</gray>"
        ));

        // Row 1: Gameplay Switches
        // Slot 10: Holograms
        inventory.setItem(10, createGuiItem(holo ? mat("AMETHYST_CLUSTER", "DIAMOND") : mat("AMETHYST_SHARD", "EMERALD"), "<gradient:#FF5555:#FFAA00><b>Floating Head Holograms</b></gradient>", Arrays.asList(
                "<gray>Spawn floating sticker above head</gray>",
                "<gray>when sending a sticker in chat.</gray>",
                "<gray>Status: " + (holo ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), holo));
        slotActions.put(10, "admin:cfg_toggle_hologram");

        // Slot 12: Economy
        inventory.setItem(12, createGuiItem(eco ? Material.GOLD_INGOT : mat("RAW_GOLD", "GOLD_NUGGET"), "<gradient:#FFD700:#FFA500><b>Sticker Economy & Shop</b></gradient>", Arrays.asList(
                "<gray>Enable Vault & PlayerPoints shop</gray>",
                "<gray>for buying stickers & packs.</gray>",
                "<gray>Status: " + (eco ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), eco));
        slotActions.put(12, "admin:cfg_toggle_economy");

        // Slot 14: HTTP Server
        inventory.setItem(14, createGuiItem(http ? Material.BEACON : Material.DISPENSER, "<aqua><b>Built-in HTTP Server</b></aqua>", Arrays.asList(
                "<gray>Port: <white>" + plugin.getConfigManager().getHttpServerPort() + "</white></gray>",
                "<gray>Status: " + (http ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), http));
        slotActions.put(14, "admin:cfg_toggle_http");

        // Slot 16: Sound
        inventory.setItem(16, createGuiItem(sound ? Material.NOTE_BLOCK : Material.JUKEBOX, "<light_purple><b>Sticker Sound Effects</b></light_purple>", Arrays.asList(
                "<gray>Sound effect played on sticker send.</gray>",
                "<gray>Status: " + (sound ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), sound, sound ? 90005 : 90006));
        slotActions.put(16, "admin:cfg_toggle_sound");

        // Row 2: Chat & Delay Switches
        // Slot 20: Inline Chat
        inventory.setItem(20, createGuiItem(inline ? Material.BOOKSHELF : mat("CHISELED_BOOKSHELF", "BOOKSHELF"), "<gold><b>Inline Chat Stickers</b></gold>", Arrays.asList(
                "<gray>Auto-replace :code: in chat messages.</gray>",
                "<gray>Status: " + (inline ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), inline));
        slotActions.put(20, "admin:cfg_toggle_inline");

        // Slot 22: Cooldown
        inventory.setItem(22, createGuiItem(ItemUtil.getClockMaterial(), "<yellow><b>Default Cooldown</b></yellow>", Arrays.asList(
                "<gray>Cooldown delay between stickers.</gray>",
                "<gray>Current: <gold>" + cd + " seconds</gold></gray>",
                "",
                "<yellow>▶ Cycle (1s ➔ 2s ➔ 3s ➔ 5s)</yellow>"
        ), false));
        slotActions.put(22, "admin:cfg_cycle_cooldown");

        // Slot 24: Resource Pack on Join
        inventory.setItem(24, createGuiItem(packJoin ? mat("ENDER_EYE", "EYE_OF_ENDER") : Material.ENDER_PEARL, "<green><b>Send Pack on Join</b></green>", Arrays.asList(
                "<gray>Prompt pack download on player join.</gray>",
                "<gray>Status: " + (packJoin ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), packJoin));
        slotActions.put(24, "admin:cfg_toggle_pack_join");

        // Slot 26: Chat Tab Autocomplete
        boolean tabComp = plugin.getConfigManager().isTabCompletionEnabled();
        inventory.setItem(26, createGuiItem(tabComp ? mat("WRITABLE_BOOK", "BOOK_AND_QUILL") : Material.BOOK, "<gradient:#4E65FF:#92EFFD><b>Chat Tab Autocomplete</b></gradient>", Arrays.asList(
                "<gray>Suggest :emoji: & :sticker: codes</gray>",
                "<gray>in chat when typing ':' with tooltips.</gray>",
                "<gray>Status: " + (tabComp ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), tabComp));
        slotActions.put(26, "admin:cfg_toggle_tab_comp");

        // Row 3: Visual & Hover Settings
        // Slot 28: Show Locked in Player GUI
        inventory.setItem(28, createGuiItem(showLocked ? mat("IRON_DOOR", "IRON_DOOR_BLOCK") : mat("OAK_DOOR", "WOOD_DOOR", "WOODEN_DOOR"), "<gold><b>Show Locked Stickers in GUI</b></gold>", Arrays.asList(
                "<gray>Display locked icon for missing perms.</gray>",
                "<gray>Status: " + (showLocked ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), showLocked));
        slotActions.put(28, "admin:cfg_toggle_locked_gui");

        // Slot 30: Hover Tooltip
        inventory.setItem(30, createGuiItem(tooltip ? mat("KNOWLEDGE_BOOK", "BOOK") : Material.BOOK, "<aqua><b>Chat Hover Tooltips</b></aqua>", Arrays.asList(
                "<gray>Display sticker info on chat hover.</gray>",
                "<gray>Status: " + (tooltip ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>",
                "",
                "<yellow>▶ Click to Toggle</yellow>"
        ), tooltip));
        slotActions.put(30, "admin:cfg_toggle_tooltip");

        // Slot 32: Reload Config from Disk
        inventory.setItem(32, createGuiItem(mat("REDSTONE_TORCH", "REDSTONE_TORCH_ON"), "<gold><b>Reload All from Disk</b></gold>", Arrays.asList(
                "<gray>Reloads config.yml and language files.</gray>",
                "",
                "<yellow>▶ Click to Reload</yellow>"
        ), false));
        slotActions.put(32, "admin:reload_all");

        // Slot 34: Discord Webhook Integration Controls
        boolean discordMaster = plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isMasterEnabled();
        inventory.setItem(34, createGuiItem(mat("ECHO_SHARD", "ENDER_PEARL", "EMERALD"), "<gradient:#5865F2:#57F287><b>Discord Webhook Settings</b></gradient>", Arrays.asList(
                "<gray>Live chat mirror, sticker embeds,</gray>",
                "<gray>announcements & avatar settings.</gray>",
                "<gray>Status: " + (discordMaster ? "<green>ACTIVE</green>" : "<red>DISABLED</red>") + "</gray>",
                "",
                "<yellow>▶ Open 54-Slot Discord Menu</yellow>"
        ), discordMaster));
        slotActions.put(34, "admin:view_discord");

        renderSeparatorRow(4);
        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 11. LANGUAGES VIEW
    // ==========================================
    private void renderLanguagesView() {
        Set<String> langs = plugin.getLanguageManager().getAvailableLanguages();
        String current = plugin.getLanguageManager().getServerLanguage().toLowerCase();

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        renderHeader("<gradient:#E0C3FC:#8EC5FC><b>🌐 Server Language (" + langs.size() + ")</b></gradient>", Material.BOOK, Arrays.asList(
                "<gray>Active: <white>" + current.toUpperCase() + "</white></gray>",
                "<gray>Click any language to set default.</gray>"
        ));

        int index = 0;
        for (String lang : langs) {
            if (index >= slots.length) break;
            boolean active = lang.equalsIgnoreCase(current);
            Material mat = active ? Material.ENCHANTED_BOOK : Material.BOOK;
            String flag = LanguageManager.getFlag(lang);
            String displayName = LanguageManager.getDisplayName(lang);

            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Language Code: <white>" + lang.toUpperCase() + "</white></gray>",
                    "<gray>Language Name: <yellow>" + displayName + "</yellow></gray>",
                    active ? "<green>✔ Active Server Default</green>" : "<yellow>▶ Click to Set as Server Default</yellow>",
                    "<dark_gray>────────────────────</dark_gray>"
            );

            inventory.setItem(slots[index], createGuiItem(mat, "<gold><b>" + flag + " " + displayName + " [" + lang.toUpperCase() + "]</b></gold>", lore, active));
            slotActions.put(slots[index], "admin:set_lang:" + lang);
            index++;
        }

        renderSeparatorRow(4);
        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 12. STATS VIEW
    // ==========================================
    private void renderStatsView() {
        List<Map.Entry<String, Integer>> top = plugin.getPlayerDataManager().getTopStickers(28);

        renderHeader("<gradient:#FFD700:#FFA500><b>📊 Usage Analytics</b></gradient>", Material.GOLD_INGOT, Arrays.asList(
                "<gray>Real-time sticker usage metrics.</gray>"
        ));

        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };

        if (top.isEmpty()) {
            inventory.setItem(22, createGuiItem(Material.PAPER, "<gray>No usage records found yet.</gray>", Collections.emptyList(), false));
            slotActions.put(22, "noop");
        } else {
            for (int i = 0; i < top.size() && i < gridSlots.length; i++) {
                Map.Entry<String, Integer> entry = top.get(i);
                Sticker sticker = plugin.getStickerManager().getStickerById(entry.getKey());
                String name = sticker != null ? sticker.getName() : entry.getKey();
                String code = sticker != null ? sticker.getCode() : (":" + entry.getKey() + ":");
                int cmd = sticker != null ? sticker.getCustomModelData() : 0;
                Material mat = sticker != null ? sticker.getIconMaterial() : Material.PAPER;

                List<String> lore = Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Rank: <gold>#" + (i + 1) + "</gold></gray>",
                        "<gray>Code: <aqua>" + code + "</aqua></gray>",
                        "<gray>Total Sent: <white>" + entry.getValue() + " times</white></gray>",
                        "<dark_gray>────────────────────</dark_gray>"
                );

                inventory.setItem(gridSlots[i], createGuiItem(mat, "<yellow><b>" + name + "</b></yellow>", lore, i == 0, cmd));
                slotActions.put(gridSlots[i], "noop");
            }
        }

        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 13. MODERATION & BANS
    // ==========================================
    private void renderModerationView() {
        File userDir = new File(plugin.getDataFolder(), "userdata");
        List<UUID> bannedPlayers = new ArrayList<>();
        if (userDir.exists() && userDir.isDirectory()) {
            File[] files = userDir.listFiles((dir, name) -> name.endsWith(".yml"));
            if (files != null) {
                for (File f : files) {
                    try {
                        String idStr = f.getName().replace(".yml", "");
                        UUID uuid = UUID.fromString(idStr);
                        if (plugin.getPlayerDataManager().isBanned(uuid)) {
                            bannedPlayers.add(uuid);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        renderHeader("<gradient:#FF416C:#FF4B2B><b>🔨 Moderation Hub (" + bannedPlayers.size() + " active)</b></gradient>", mat("IRON_BARS", "IRON_FENCE"), Arrays.asList(
                "<gray>Manage restricted players or</gray>",
                "<gray>apply quick mutes and bans.</gray>"
        ));

        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        if (bannedPlayers.isEmpty()) {
            inventory.setItem(22, ItemUtil.createDye("LIME", "<green><b>No Active Restrictions</b></green>", Collections.singletonList("<gray>No players are currently restricted from sending stickers.</gray>")));
            slotActions.put(22, "noop");
        } else {
            for (int i = 0; i < bannedPlayers.size() && i < gridSlots.length; i++) {
                UUID uuid = bannedPlayers.get(i);
                PlayerDataManager.BanInfo info = plugin.getPlayerDataManager().getBanInfo(uuid);
                OfflinePlayer offPlayer = Bukkit.getOfflinePlayer(uuid);
                String pName = offPlayer.getName() != null ? offPlayer.getName() : uuid.toString();
                String remaining = info != null && info.expireTime > 0 ? (info.getRemainingMinutes() + " mins") : "Permanent";
                String reason = info != null ? info.reason : "Not specified";

                ItemStack skull = ItemUtil.createPlayerHead("<red><b>" + pName + "</b></red>", Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Reason: <yellow>" + reason + "</yellow></gray>",
                        "<gray>Remaining: <white>" + remaining + "</white></gray>",
                        "<dark_gray>────────────────────</dark_gray>",
                        "<green>▶ CLICK TO REVOKE BAN (UNBAN)</green>"
                ));
                ItemMeta meta = skull.getItemMeta();
                if (meta instanceof SkullMeta) {
                    ((SkullMeta) meta).setOwningPlayer(offPlayer);
                    skull.setItemMeta(meta);
                }

                inventory.setItem(gridSlots[i], skull);
                slotActions.put(gridSlots[i], "admin:unban:" + uuid);
            }
        }

        renderSeparatorRow(4);

        ItemStack banOnlineBtn = createGuiItem(Material.BARRIER, "<red><b>🚫 Restrict Online Player</b></red>", Arrays.asList(
                "<gray>Select an online player to apply</gray>",
                "<gray>quick sticker restrictions.</gray>",
                "",
                "<yellow>▶ Restrict Online Player</yellow>"
        ), false);

        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, banOnlineBtn, "admin:view_ban_online");
    }

    // ==========================================
    // 14. BAN ONLINE PLAYER SELECTOR
    // ==========================================
    private void renderBanOnlineSelector() {
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        int[] gridSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        renderHeader("<gradient:#FF416C:#FF4B2B><b>🚫 Restrict Online Player</b></gradient>", Material.BARRIER, Arrays.asList(
                "<gray>Select a player to restrict from chat stickers.</gray>"
        ));

        for (int i = 0; i < online.size() && i < gridSlots.length; i++) {
            Player p = online.get(i);
            boolean isBanned = plugin.getPlayerDataManager().isBanned(p.getUniqueId());

            ItemStack skull = ItemUtil.createPlayerHead("<gold><b>" + p.getName() + "</b></gold>", Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Status: " + (isBanned ? "<red>Already Restricted</red>" : "<green>Active</green>") + "</gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Left Click: Restrict 30 Minutes</yellow>",
                    "<yellow>▶ Right Click: Restrict 1 Day</yellow>",
                    "<red>▶ Shift+Left Click: Permanent Ban</red>"
            ));
            ItemMeta meta = skull.getItemMeta();
            if (meta instanceof SkullMeta) {
                ((SkullMeta) meta).setOwningPlayer(p);
                skull.setItemMeta(meta);
            }
            inventory.setItem(gridSlots[i], skull);
            slotActions.put(gridSlots[i], "admin:ban_click:" + p.getName());
        }

        renderSeparatorRow(4);
        renderFooter(true, "admin:view_moderation", false, 0, 1, null, null, null);
    }

    // ==========================================
    // 15. IMPORT & MIGRATION WIZARD
    // ==========================================
    private void renderImportWizard() {
        String mode = "AUTO";
        boolean dryRun = false;
        if (filter != null && filter.contains(":")) {
            String[] parts = filter.split(":", 2);
            mode = parts[0].toUpperCase(Locale.ROOT);
            if (!"AUTO".equals(mode) && !"EMOJI".equals(mode) && !"STICKER".equals(mode)) {
                mode = "AUTO";
            }
            dryRun = Boolean.parseBoolean(parts[1]);
        }
        String state = mode + ":" + dryRun;

        com.veba.sticker.manager.PackImportManager importer = plugin.getPackImportManager();
        List<com.veba.sticker.manager.PackImportManager.DetectedPluginSource> detected =
                importer != null ? importer.detectAvailableSources() : Collections.emptyList();
        List<File> localArchives =
                importer != null ? importer.detectLocalImportArchives() : Collections.emptyList();
        List<com.veba.sticker.manager.PackImportManager.ImportBackupInfo> backups =
                importer != null ? importer.listImportBackups() : Collections.emptyList();

        Map<com.veba.sticker.manager.PackImportManager.ImportSourceType, com.veba.sticker.manager.PackImportManager.DetectedPluginSource> byType = new HashMap<>();
        for (com.veba.sticker.manager.PackImportManager.DetectedPluginSource s : detected) {
            byType.put(s.type, s);
        }

        renderHeader("<gradient:#00D2FF:#3A7BD5><b>📥 Import & Migration Hub</b></gradient> <gold><b>[BETA]</b></gold>", Material.HOPPER, Arrays.asList(
                "<gold>⚠ BETA Notice: Back up plugins/VebaStickers before live import!</gold>",
                "<gray>Tip: Run <aqua>Dry-Run Preview</aqua> first to verify items safely.</gray>",
                "<gray>Classification: <aqua>" + mode + "</aqua> | Mode: " + (dryRun ? "<yellow>DRY-RUN</yellow>" : "<green>LIVE</green>") + "</gray>",
                "<gray>Detected Plugins: <gold>" + detected.size() + "</gold></gray>"
        ));

        // Row 1: Plugin Sources (Slots 10, 12, 14, 16)
        renderPluginSourceCard(10, "ItemsAdder",
                byType.get(com.veba.sticker.manager.PackImportManager.ImportSourceType.ITEMSADDER),
                mat("NETHER_STAR"), "itemsadder", state, dryRun);
        renderPluginSourceCard(12, "Oraxen",
                byType.get(com.veba.sticker.manager.PackImportManager.ImportSourceType.ORAXEN),
                mat("EMERALD"), "oraxen", state, dryRun);
        renderPluginSourceCard(14, "Nexo",
                byType.get(com.veba.sticker.manager.PackImportManager.ImportSourceType.NEXO),
                mat("DIAMOND"), "nexo", state, dryRun);

        // Slot 16: Auto-Detect All Installed Plugins
        List<String> autoLore = Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gold>⚠ BETA: Back up configs & test Dry-Run first</gold>",
                "<gray>Detected Sources: <gold>" + detected.size() + "</gold></gray>",
                "<gray>Scans ItemsAdder, Oraxen, Nexo</gray>",
                "<gray>and local imports/ automatically.</gray>",
                "<dark_gray>────────────────────</dark_gray>",
                "<yellow>▶ Left Click: " + (dryRun ? "Run Dry-Run Preview" : "Run Auto Migration") + "</yellow>",
                "<aqua>▶ Right Click: Force Dry-Run Preview</aqua>"
        );
        inventory.setItem(16, createGuiItem(Material.COMPASS, "<gradient:#00D2FF:#3A7BD5><b>⚡ Auto-Migrate All</b></gradient> <gold><b>[BETA]</b></gold>", autoLore, !detected.isEmpty()));
        slotActions.put(16, "admin:import_source:auto:" + state);

        // Row 2: Local imports/ Archive & Folder Scanner (Slots 19..25)
        int[] archiveSlots = {19, 20, 21, 22, 23, 24, 25};
        if (localArchives.isEmpty()) {
            inventory.setItem(22, createGuiItem(Material.CHEST, "<gray><b>📂 Local imports/ Folder Empty</b></gray>", Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Drop any ItemsAdder/Oraxen/Nexo</gray>",
                    "<gray>or Sticker <white>.zip</white> / folder into:</gray>",
                    "<aqua>plugins/VebaStickers/imports/</aqua>",
                    "<dark_gray>────────────────────</dark_gray>"
            ), false));
            slotActions.put(22, "noop");
        } else {
            for (int i = 0; i < localArchives.size() && i < archiveSlots.length; i++) {
                File f = localArchives.get(i);
                String kind = f.isDirectory() ? "Folder" : "Archive (.zip)";
                List<String> fLore = Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Type: <white>" + kind + "</white></gray>",
                        "<gray>Mode: <aqua>" + mode + "</aqua></gray>",
                        "<dark_gray>────────────────────</dark_gray>",
                        "<yellow>▶ Left Click: " + (dryRun ? "Dry-Run Preview" : "Import Now") + "</yellow>",
                        "<aqua>▶ Right Click: Force Dry-Run Preview</aqua>"
                );
                inventory.setItem(archiveSlots[i], createGuiItem(f.isDirectory() ? Material.CHEST : Material.PAPER,
                        "<gold><b>📦 " + truncate(f.getName(), 22) + "</b></gold>", fLore, false));
                slotActions.put(archiveSlots[i], "admin:import_local:" + f.getName() + ":" + state);
            }
        }

        // Row 3: Mode & Safety Controls
        // Slot 29: Classification Mode (--as)
        inventory.setItem(29, createGuiItem(Material.NAME_TAG, "<aqua><b>🏷 Classification: " + mode + "</b></aqua>", Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Current: <gold>" + mode + "</gold></gray>",
                "<gray>• AUTO: Small/font -> Emoji, HD -> Sticker</gray>",
                "<gray>• EMOJI: Force all into emojis.yml</gray>",
                "<gray>• STICKER: Force all into stickers.yml</gray>",
                "<dark_gray>────────────────────</dark_gray>",
                "<yellow>▶ Click to Cycle Mode</yellow>"
        ), false));
        slotActions.put(29, "admin:import_toggle_mode:" + state);

        // Slot 31: Dry-Run Mode Toggle
        inventory.setItem(31, createGuiItem(dryRun ? mat("SPYGLASS", "COMPASS") : Material.ANVIL,
                dryRun ? "<yellow><b>🔍 Mode: DRY-RUN PREVIEW</b></yellow>" : "<green><b>⚡ Mode: LIVE IMPORT (Auto-Backup)</b></green>",
                Arrays.asList(
                        "<dark_gray>────────────────────</dark_gray>",
                        "<gray>Status: " + (dryRun ? "<yellow>Safe Preview Only</yellow>" : "<green>Writes + Snapshot Backup</green>") + "</gray>",
                        "<gold>⚠ BETA Tip: Test Dry-Run & keep a manual backup!</gold>",
                        "<dark_gray>────────────────────</dark_gray>",
                        "<yellow>▶ Click to Toggle Dry-Run</yellow>"
                ), dryRun));
        slotActions.put(31, "admin:import_toggle_dryrun:" + state);

        // Slot 33: URL / Google Drive CLI Guide
        inventory.setItem(33, createGuiItem(mat("WRITABLE_BOOK", "BOOK_AND_QUILL"), "<light_purple><b>🌐 Remote URL / GDrive Guide</b></light_purple>", Arrays.asList(
                "<dark_gray>────────────────────</dark_gray>",
                "<gray>Print clickable command examples</gray>",
                "<gray>for HTTP ZIP & Google Drive links.</gray>",
                "<dark_gray>────────────────────</dark_gray>",
                "<yellow>▶ Print Command Templates</yellow>"
        ), false));
        slotActions.put(33, "admin:import_url_help");

        renderSeparatorRow(4);

        // Footer Center: Rollback Last Import
        ItemStack rollbackItem;
        String rollbackAction;
        if (backups.isEmpty()) {
            rollbackItem = createGuiItem(ItemUtil.getClockMaterial(), "<gray><b>↺ No Backups Yet</b></gray>",
                    Collections.singletonList("<gray>Backups are created automatically on import.</gray>"), false);
            rollbackAction = "noop";
        } else {
            com.veba.sticker.manager.PackImportManager.ImportBackupInfo latest = backups.get(0);
            rollbackItem = createGuiItem(Material.TNT, "<red><b>↺ Rollback Last Import</b></red>", Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Snapshot: <yellow>" + latest.backupId + "</yellow></gray>",
                    "<gray>Source: <white>" + latest.sourceType + " (" + latest.importedCount + " items)</white></gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<red>▶ Click to Undo Last Import</red>"
            ), false);
            rollbackAction = "admin:import_rollback_latest";
        }

        renderFooter(true, "admin:back_dashboard", false, 0, 1, null, rollbackItem, rollbackAction);
    }

    private void renderPluginSourceCard(int slot, String title,
                                        @Nullable com.veba.sticker.manager.PackImportManager.DetectedPluginSource src,
                                        Material icon, String sourceKey, String state, boolean dryRun) {
        if (src != null) {
            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Status: <green>DETECTED ✔</green></gray>",
                    "<gray>YAML Configs: <white>" + src.yamlFilesCount + "</white></gray>",
                    "<gray>Parsed Glyphs: <gold>~" + src.estimatedEntriesCount + "</gold></gray>",
                    "<gray>PNG Textures: <aqua>" + src.textureFilesCount + "</aqua></gray>",
                    "<dark_gray>────────────────────</dark_gray>",
                    "<yellow>▶ Left Click: " + (dryRun ? "Dry-Run Preview" : "Import Now") + "</yellow>",
                    "<aqua>▶ Right Click: Force Dry-Run Preview</aqua>"
            );
            inventory.setItem(slot, createGuiItem(icon, "<green><b>✔ " + title + "</b></green>", lore, true));
            slotActions.put(slot, "admin:import_source:" + sourceKey + ":" + state);
        } else {
            List<String> lore = Arrays.asList(
                    "<dark_gray>────────────────────</dark_gray>",
                    "<gray>Status: <red>Not Detected</red></gray>",
                    "<gray>Place plugin folder in <white>plugins/" + title + "</white></gray>",
                    "<gray>or drop a ZIP into <aqua>imports/</aqua>.</gray>",
                    "<dark_gray>────────────────────</dark_gray>"
            );
            inventory.setItem(slot, ItemUtil.createDye("GRAY", "<gray>✖ " + title + " (Not Found)</gray>", lore));
            slotActions.put(slot, "noop");
        }
    }

    // ==========================================
    // UTILITY BUILDERS
    // ==========================================
    private ItemStack createGuiItem(Material material, String name, List<String> lore, boolean glowing, int customModelData) {
        return ItemUtil.createCachedItem(material, name, lore, glowing, customModelData);
    }

    private ItemStack createGuiItem(Material material, String name, List<String> lore, boolean glowing) {
        return ItemUtil.createCachedItem(material, name, lore, glowing, 0);
    }

    public Object getActionForSlot(int slot) {
        return slotActions.get(slot);
    }

    public AdminView getCurrentView() {
        return currentView;
    }

    public String getSelectedId() {
        return selectedId;
    }

    public int getPage() {
        return page;
    }

    public String getFilter() {
        return filter;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
