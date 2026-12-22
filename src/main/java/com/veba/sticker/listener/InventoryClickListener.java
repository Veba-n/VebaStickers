package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.gui.StickerMenu;
import com.veba.sticker.manager.PlayerDataManager;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import com.veba.sticker.util.ItemUtil;
import com.veba.sticker.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class InventoryClickListener implements Listener {

    private final StickerPlugin plugin;

    public InventoryClickListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory() == null) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof StickerMenu
                || holder instanceof com.veba.sticker.gui.EmojiMenu
                || holder instanceof com.veba.sticker.gui.AdminMenu
                || holder instanceof com.veba.sticker.gui.SetupWizardMenu
                || holder instanceof com.veba.sticker.gui.DiscordSettingsMenu
                || holder instanceof com.veba.sticker.gui.LanguageMenu
                || holder instanceof com.veba.sticker.gui.PackPromptMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.LanguageMenu) {
            handleLanguageMenuClick(event);
            return;
        }

        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.AdminMenu) {
            handleAdminMenuClick(event);
            return;
        }

        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.PackPromptMenu) {
            handlePackPromptClick(event);
            return;
        }

        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.EmojiMenu) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player) {
                ((com.veba.sticker.gui.EmojiMenu) event.getInventory().getHolder()).handleClick(
                        event.getRawSlot(), event.isRightClick(), event.isShiftClick());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.SetupWizardMenu) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player) {
                ((com.veba.sticker.gui.SetupWizardMenu) event.getInventory().getHolder()).handleClick(
                        event.getRawSlot(), event.isRightClick(), event.isShiftClick());
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof com.veba.sticker.gui.DiscordSettingsMenu) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player) {
                ((com.veba.sticker.gui.DiscordSettingsMenu) event.getInventory().getHolder()).handleClick(event.getRawSlot());
            }
            return;
        }

        if (!(event.getInventory().getHolder() instanceof StickerMenu)) {
            return;
        }

        event.setCancelled(true); // Prevent taking items out

        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        StickerMenu menu = (StickerMenu) event.getInventory().getHolder();

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54) {
            return;
        }

        Object action = menu.getActionForSlot(slot);
        if (action == null) {
            return;
        }

        // 1. Sticker Click (Left vs Right Click vs Shop Purchase)
        if (action instanceof Sticker) {
            Sticker sticker = (Sticker) action;

            // Check if player is banned from using stickers
            if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                player.closeInventory();
                player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
                SoundUtil.playChestLocked(player);
                return;
            }

            boolean canUse = plugin.getPermissionManager().canUseSticker(player, sticker);

            // If locked: handle shop purchase or lock message
            if (!canUse) {
                if (plugin.getEconomyManager() != null && plugin.getEconomyManager().isEnabled()) {
                    double price = plugin.getEconomyManager().getStickerPrice(sticker);
                    if (price > 0) {
                        com.veba.sticker.manager.EconomyManager.PurchaseResult result = plugin.getEconomyManager().purchaseSticker(player, sticker);
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + result.message));
                        if (result.isSuccess()) {
                            new StickerMenu(plugin, player, menu.getSelectedCategory(), menu.getPage()).open();
                        } else {
                            SoundUtil.playNoteBass(player, 1.0f, 0.5f);
                        }
                        return;
                    }
                }
                SoundUtil.playChestLocked(player);
                String req = sticker.getPermission() != null && !sticker.getPermission().isEmpty() ? sticker.getPermission() : ("vebastickers.pack." + sticker.getCategory().toLowerCase());
                Map<String, String> ph = new HashMap<>();
                ph.put("permission", req);
                ph.put("sticker", sticker.getCode());
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", ph));
                return;
            }

            // Right Click -> Toggle Favorite
            if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                boolean added = plugin.getPlayerDataManager().toggleFavorite(player.getUniqueId(), sticker.getId());
                SoundUtil.playExpPickup(player, added ? 1.8f : 1.0f);
                Map<String, String> favPh = Collections.singletonMap("name", sticker.getName());
                player.sendMessage(plugin.getLanguageManager().getMessage(player, added ? "fav-added" : "fav-removed", favPh));
                new StickerMenu(plugin, player, menu.getSelectedCategory(), menu.getPage()).open();
                return;
            }

            // Left Click -> Send into chat
            if (plugin.getCooldownManager().isOnCooldown(player)) {
                double remaining = plugin.getCooldownManager().getRemainingSeconds(player);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("time", String.valueOf(remaining));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "cooldown-active", placeholders));
                SoundUtil.playNoteBass(player, 1.0f, 0.5f);
                return;
            }

            // Shift + Left Click -> Burst Send (keep menu open)
            if (event.getClick() == ClickType.SHIFT_LEFT) {
                player.chat(sticker.getCode());
                SoundUtil.playButtonNavClick(player, 1.4f);
                return;
            }

            // Normal Left Click -> Send and close inventory
            player.closeInventory();
            player.chat(sticker.getCode());
            SoundUtil.playButtonClick(player);
            return;
        }

        // 2. Action Strings
        if (action instanceof String) {
            String act = (String) action;

            if (act.startsWith("category:")) {
                String catId = act.substring("category:".length());
                if ("all".equalsIgnoreCase(catId)) {
                    catId = null;
                }
                SoundUtil.playButtonNavClick(player, 1.0f);
                new StickerMenu(plugin, player, catId, 0).open();
            } else if ("nav:prev".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new StickerMenu(plugin, player, menu.getSelectedCategory(), menu.getPage() - 1).open();
            } else if ("nav:next".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new StickerMenu(plugin, player, menu.getSelectedCategory(), menu.getPage() + 1).open();
            } else if ("nav:close".equalsIgnoreCase(act)) {
                SoundUtil.playButtonNavClick(player, 0.8f);
                player.closeInventory();
            } else if ("nav:toggle_view".equalsIgnoreCase(act)) {
                String current = plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId());
                String next = "MEGA".equalsIgnoreCase(current) ? "GRID" : "MEGA";
                plugin.getPlayerDataManager().setMenuPreference(player.getUniqueId(), next);
                SoundUtil.playButtonNavClick(player, 1.4f);
                new StickerMenu(plugin, player, menu.getSelectedCategory(), 0).open();
            } else if ("toggle:sound".equalsIgnoreCase(act)) {
                boolean state = plugin.toggleSound(player.getUniqueId());
                SoundUtil.playButtonNavClick(player, state ? 1.5f : 0.8f);
                player.sendMessage(plugin.getLanguageManager().getMessage(player, state ? "toggle-enabled" : "toggle-disabled"));
                new StickerMenu(plugin, player, menu.getSelectedCategory(), menu.getPage()).open();
            } else if ("nav:search".equalsIgnoreCase(act)) {
                plugin.getSearchPromptManager().startSearch(player);
            } else if ("nav:change_language".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.LanguageMenu(plugin, player, false).open();
            } else if ("nav:guide".equalsIgnoreCase(act)) {
                player.closeInventory();
                SoundUtil.playPageTurn(player);
                sendInteractiveGuide(player);
            } else if ("nav:emojis".equalsIgnoreCase(act)) {
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.EmojiMenu(plugin, player, null, 0).open();
            } else if (act.startsWith("locked:")) {
                SoundUtil.playChestLocked(player);
            }
        }
    }

    private void handleAdminMenuClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) return;

        Player player = (Player) event.getWhoClicked();
        if (!player.hasPermission("sticker.admin")) {
            player.closeInventory();
            player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
            return;
        }

        com.veba.sticker.gui.AdminMenu menu = (com.veba.sticker.gui.AdminMenu) event.getInventory().getHolder();
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54) return;

        Object action = menu.getActionForSlot(slot);
        if (action instanceof String) {
            String act = (String) action;

            // --- Navigation & Core Views ---
            if ("admin:refresh".equalsIgnoreCase(act)) {
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
            } else if ("admin:back_dashboard".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
            } else if ("admin:close".equalsIgnoreCase(act)) {
                SoundUtil.playButtonNavClick(player, 0.8f);
                player.closeInventory();
            } else if ("admin:view_packs".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.PACK_MANAGER).open();
            } else if ("admin:view_settings".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:view_discord".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.DiscordSettingsMenu(plugin, player, true).open();
            } else if ("admin:view_stats".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STATS).open();
            } else if ("admin:view_languages".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LANGUAGES).open();
            } else if ("admin:view_moderation".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.MODERATION).open();
            } else if ("admin:view_ban_online".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.BAN_ONLINE_SELECTOR).open();
            } else if ("admin:view_luckperms".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUPS).open();
            } else if ("admin:lp_view_players".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_PLAYERS).open();
            } else if ("admin:help_info".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                player.sendMessage(ColorUtil.parse("<gradient:#FF5555:#FFAA00><b>⚡ VebaStickers Admin Command Reference:</b></gradient>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa</yellow> <gray>- Open this interactive dashboard</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa reload</yellow> <gray>- Reload configurations & language files</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa sync</yellow> <gray>- Recompile & sync resource pack SHA-1</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa remove-cache</yellow> <gray>- Purge cached downloads and packs</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa category create <id> <name> <icon></yellow> <gray>- Create pack</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa sticker move <id> <category></yellow> <gray>- Move sticker pack</gray>"));
                player.sendMessage(ColorUtil.parse("<yellow>/vsa ban/unban <player></yellow> <gray>- Sticker moderation</gray>"));
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
            } else if ("admin:web_server_info".equalsIgnoreCase(act)) {
                SoundUtil.playButtonClick(player);
                boolean http = plugin.getConfigManager().isHttpServerEnabled();
                int port = plugin.getConfigManager().getHttpServerPort();
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                player.sendMessage(ColorUtil.parse("<aqua><b>🌐 Built-in Web Server Status:</b></aqua>"));
                player.sendMessage(ColorUtil.parse("<gray>Status: " + (http ? "<green>ACTIVE (Port " + port + ")</green>" : "<red>DISABLED</red>") + "</gray>"));
                if (http) {
                    player.sendMessage(ColorUtil.parse("<gray>Resource Pack URL: <yellow>http://0.0.0.0:" + port + "/pack.zip</yellow></gray>"));
                }
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));

            // --- Pack Management ---
            } else if (act.startsWith("admin:pack_action:")) {
                String catId = act.substring("admin:pack_action:".length());
                if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                    if ("default".equalsIgnoreCase(catId)) {
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>The default category cannot be deleted!</red>"));
                        SoundUtil.playNoteBass(player, 1.0f, 0.5f);
                    } else {
                        plugin.getDynamicPackManager().deleteCategory(catId, "default");
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Category deleted and stickers moved to 'default': <yellow>" + catId + "</yellow></green>"));
                        SoundUtil.playExpPickup(player, 1.5f);
                        new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.PACK_MANAGER).open();
                    }
                } else {
                    SoundUtil.playButtonClick(player);
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.PACK_DETAILS, 0, catId, null).open();
                }
            } else if (act.startsWith("admin:toggle_pack_perm:")) {
                String catId = act.substring("admin:toggle_pack_perm:".length());
                com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(catId);
                if (cat != null) {
                    String newPerm = (cat.getPermission() == null || cat.getPermission().isEmpty()) ? ("vebastickers.pack." + catId.toLowerCase()) : null;
                    plugin.getDynamicPackManager().createOrUpdateCategory(catId, cat.getName(), cat.getIcon().name(), newPerm, cat.getDescription());
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Pack permission status updated: <yellow>" + (newPerm != null ? newPerm : "Public (Free)") + "</yellow></green>"));
                    SoundUtil.playExpPickup(player, 1.5f);
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.PACK_DETAILS, 0, catId, null).open();
                }
            } else if (act.startsWith("admin:delete_pack:")) {
                String catId = act.substring("admin:delete_pack:".length());
                if ("default".equalsIgnoreCase(catId)) {
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>The default pack cannot be deleted!</red>"));
                } else {
                    plugin.getDynamicPackManager().deleteCategory(catId, "default");
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Pack deleted: <yellow>" + catId + "</yellow></green>"));
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.PACK_MANAGER).open();
                }
            } else if ("admin:prompt_create_category".equalsIgnoreCase(act)) {
                player.closeInventory();
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                player.sendMessage(ColorUtil.parse("<yellow><b>Create New Category:</b></yellow>"));
                player.sendMessage(ColorUtil.parse("<gray>Command: <white>/vsa category create <id> <displayName> <iconMaterial></white></gray>"));
                player.sendMessage(ColorUtil.parse("<gray>Example: <aqua>/vsa category create anime Anime EMERALD</aqua></gray>"));
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
            } else if ("admin:prompt_import".equalsIgnoreCase(act) || "admin:view_import".equalsIgnoreCase(act)) {
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.IMPORT_WIZARD, 0, null, "AUTO:false").open();
            } else if (act.startsWith("admin:import_toggle_mode:")) {
                String[] parts = act.substring("admin:import_toggle_mode:".length()).split(":", 2);
                String curMode = parts.length > 0 ? parts[0].toUpperCase(Locale.ROOT) : "AUTO";
                String dryStr = parts.length > 1 ? parts[1] : "false";
                String nextMode = "AUTO".equals(curMode) ? "EMOJI" : ("EMOJI".equals(curMode) ? "STICKER" : "AUTO");
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.IMPORT_WIZARD, 0, null, nextMode + ":" + dryStr).open();
            } else if (act.startsWith("admin:import_toggle_dryrun:")) {
                String[] parts = act.substring("admin:import_toggle_dryrun:".length()).split(":", 2);
                String curMode = parts.length > 0 ? parts[0].toUpperCase(Locale.ROOT) : "AUTO";
                boolean nextDry = parts.length <= 1 || !Boolean.parseBoolean(parts[1]);
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.IMPORT_WIZARD, 0, null, curMode + ":" + nextDry).open();
            } else if (act.startsWith("admin:import_source:")) {
                String payload = act.substring("admin:import_source:".length());
                String[] parts = payload.split(":", 3);
                String sourceKey = parts.length > 0 ? parts[0] : "auto";
                String modeStr = parts.length > 1 ? parts[1] : "AUTO";
                boolean toggleDry = parts.length > 2 && Boolean.parseBoolean(parts[2]);
                boolean dryRun = toggleDry || event.isRightClick();
                triggerGuiImport(player, sourceKey, modeStr, dryRun, toggleDry);
            } else if (act.startsWith("admin:import_local:")) {
                String payload = act.substring("admin:import_local:".length());
                int lastColon = payload.lastIndexOf(':');
                int secondLastColon = lastColon > 0 ? payload.lastIndexOf(':', lastColon - 1) : -1;
                if (secondLastColon > 0) {
                    String fileName = payload.substring(0, secondLastColon);
                    String modeStr = payload.substring(secondLastColon + 1, lastColon);
                    boolean toggleDry = Boolean.parseBoolean(payload.substring(lastColon + 1));
                    boolean dryRun = toggleDry || event.isRightClick();
                    triggerGuiImport(player, fileName, modeStr, dryRun, toggleDry);
                }
            } else if ("admin:import_rollback_latest".equalsIgnoreCase(act)) {
                player.closeInventory();
                SoundUtil.playAnvilUse(player, 0.8f, 0.9f);
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-rollback-started",
                        Collections.singletonMap("backup", "latest")));
                plugin.getPackImportManager().rollbackImportAsync("latest").thenAccept(res -> {
                    com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                        if (res.success) {
                            Map<String, String> ph = new HashMap<>();
                            ph.put("backup", res.backupId != null ? res.backupId : "latest");
                            ph.put("time", String.valueOf(res.elapsedTimeMs));
                            player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-rollback-success", ph));
                            SoundUtil.playExpPickup(player, 1.5f);
                        } else {
                            player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-rollback-failed",
                                    Collections.singletonMap("error", res.errorMessage != null ? res.errorMessage : "Unknown error")));
                            SoundUtil.playNoteBass(player, 1.0f, 0.5f);
                        }
                        new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.IMPORT_WIZARD, 0, null, "AUTO:false").open();
                    });
                });
            } else if ("admin:import_url_help".equalsIgnoreCase(act)) {
                player.closeInventory();
                SoundUtil.playPageTurn(player);
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                player.sendMessage(ColorUtil.parse("<aqua><b>📥 Import & Migration Command Templates:</b></aqua>"));
                player.sendMessage(ColorUtil.parse("<gray>• ItemsAdder / Oraxen / Nexo:</gray> <yellow>/vsa import itemsadder --dry-run</yellow>"));
                player.sendMessage(ColorUtil.parse("<gray>• URL / Google Drive:</gray> <white>/vsa import <url> <category> --as auto</white>"));
                player.sendMessage(ColorUtil.parse("<gray>• Detect All Sources:</gray> <aqua>/vsa import detect</aqua>"));
                player.sendMessage(ColorUtil.parse("<gray>• Rollback Last Import:</gray> <red>/vsa import rollback</red>"));
                player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));

            // --- Sticker Browser & Editor ---
            } else if (act.startsWith("admin:view_stickers:")) {
                String[] parts = act.substring("admin:view_stickers:".length()).split(":");
                int p = Integer.parseInt(parts[0]);
                String f = parts.length > 1 ? parts[1] : "all";
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_BROWSER, p, null, f).open();
            } else if (act.startsWith("admin:filter_category:")) {
                String catId = act.substring("admin:filter_category:".length());
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_BROWSER, 0, null, catId).open();
            } else if (act.startsWith("admin:cycle_browser_filter:")) {
                String[] parts = act.substring("admin:cycle_browser_filter:".length()).split(":");
                int p = Integer.parseInt(parts[0]);
                String curF = parts.length > 1 ? parts[1] : "all";
                List<com.veba.sticker.model.StickerCategory> cats = new ArrayList<>(plugin.getStickerManager().getCategories());
                String nextF = "all";
                if ("all".equalsIgnoreCase(curF)) {
                    if (!cats.isEmpty()) nextF = cats.get(0).getId();
                } else {
                    for (int i = 0; i < cats.size(); i++) {
                        if (cats.get(i).getId().equalsIgnoreCase(curF)) {
                            if (i + 1 < cats.size()) {
                                nextF = cats.get(i + 1).getId();
                            } else {
                                nextF = "all";
                            }
                            break;
                        }
                    }
                }
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_BROWSER, 0, null, nextF).open();
            } else if (act.startsWith("admin:edit_sticker:")) {
                String stickerId = act.substring("admin:edit_sticker:".length());
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_EDITOR, 0, stickerId, null).open();
            } else if (act.startsWith("admin:test_sticker:")) {
                String stickerId = act.substring("admin:test_sticker:".length());
                Sticker s = plugin.getStickerManager().getStickerById(stickerId);
                if (s != null) {
                    player.closeInventory();
                    player.chat(s.getCode());
                }
            } else if (act.startsWith("admin:give_sticker_item:")) {
                String stickerId = act.substring("admin:give_sticker_item:".length());
                Sticker s = plugin.getStickerManager().getStickerById(stickerId);
                if (s != null) {
                    ItemStack is = new ItemStack(s.getIconMaterial());
                    org.bukkit.inventory.meta.ItemMeta meta = is.getItemMeta();
                    if (meta != null) {
                        ItemUtil.setDisplayName(meta, s.getName());
                        if (s.getCustomModelData() > 0) ItemUtil.setCustomModelData(meta, s.getCustomModelData());
                        is.setItemMeta(meta);
                    }
                    player.getInventory().addItem(is);
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Sticker item added to inventory: <yellow>" + s.getName() + "</yellow></green>"));
                    SoundUtil.playItemPickup(player);
                }
            } else if (act.startsWith("admin:pick_category_move:")) {
                String stickerId = act.substring("admin:pick_category_move:".length());
                SoundUtil.playPageTurn(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_MOVE_PICKER, 0, stickerId, null).open();
            } else if (act.startsWith("admin:confirm_move:")) {
                String[] parts = act.substring("admin:confirm_move:".length()).split(":");
                if (parts.length >= 2) {
                    String stickerId = parts[0];
                    String targetCat = parts[1];
                    plugin.getDynamicPackManager().moveStickerCategoryAsync(stickerId, targetCat).thenAccept(ok -> {
                        com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                            if (ok) {
                                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Sticker <yellow>" + stickerId + "</yellow> successfully moved to pack <aqua>" + targetCat + "</aqua>!</green>"));
                                SoundUtil.playExpPickup(player, 1.5f);
                            }
                            new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_EDITOR, 0, stickerId, null).open();
                        });
                    });
                }
            } else if (act.startsWith("admin:cycle_sticker_perm:")) {
                String stickerId = act.substring("admin:cycle_sticker_perm:".length());
                Sticker s = plugin.getStickerManager().getStickerById(stickerId);
                if (s != null) {
                    String nextPerm = (s.getPermission() == null || s.getPermission().isEmpty()) ? ("sticker.use." + stickerId.toLowerCase()) : null;
                    plugin.getDynamicPackManager().updateStickerPermissionAsync(stickerId, nextPerm).thenAccept(ok -> {
                        com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                            player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Sticker permission updated: <yellow>" + (nextPerm != null ? nextPerm : "Inherit Pack Perm") + "</yellow></green>"));
                            SoundUtil.playExpPickup(player, 1.5f);
                            new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_EDITOR, 0, stickerId, null).open();
                        });
                    });
                }
            } else if (act.startsWith("admin:delete_sticker:")) {
                String stickerId = act.substring("admin:delete_sticker:".length());
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<aqua>Deleting sticker and updating resource pack...</aqua>"));
                plugin.getDynamicPackManager().deleteStickerAsync(stickerId).thenAccept(ok -> {
                    com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Sticker deleted: <yellow>" + stickerId + "</yellow></green>"));
                        SoundUtil.playAnvilUse(player, 0.8f, 1.2f);
                        new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.STICKER_BROWSER, 0, null, "all").open();
                    });
                });

            // --- LuckPerms Handlers ---
            } else if (act.startsWith("admin:lp_group_details:")) {
                String group = act.substring("admin:lp_group_details:".length());
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUP_DETAILS, 0, group, null).open();
            } else if (act.startsWith("admin:lp_pack_groups:")) {
                String catId = act.substring("admin:lp_pack_groups:".length());
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUPS, 0, catId, null).open();
            } else if (act.startsWith("admin:lp_sticker_groups:")) {
                String stickerId = act.substring("admin:lp_sticker_groups:".length());
                SoundUtil.playButtonClick(player);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUPS, 0, "sticker:" + stickerId, null).open();
            } else if (act.startsWith("admin:lp_toggle_group_sticker:")) {
                String[] parts = act.substring("admin:lp_toggle_group_sticker:".length()).split(":", 2);
                if (parts.length >= 2) {
                    String grp = parts[0];
                    String stickerId = parts[1];
                    String node = "sticker.use." + stickerId.toLowerCase();
                    plugin.getPermissionManager().toggleGroupPermission(grp, node);
                    SoundUtil.playExpPickup(player, 1.5f);
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Permission <yellow>" + node + "</yellow> updated for group <gold>" + grp.toUpperCase() + "</gold>!</green>"));
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUPS, 0, "sticker:" + stickerId, null).open();
                }
            } else if (act.startsWith("admin:lp_toggle_group_pack:")) {
                String[] parts = act.substring("admin:lp_toggle_group_pack:".length()).split(":");
                if (parts.length >= 2) {
                    String grp = parts[0];
                    String catId = parts[1];
                    String node = "vebastickers.pack." + catId.toLowerCase();
                    boolean res = plugin.getPermissionManager().toggleGroupPermission(grp, node);
                    SoundUtil.playExpPickup(player, 1.5f);
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Permission <yellow>" + node + "</yellow> updated for group <gold>" + grp.toUpperCase() + "</gold>!</green>"));
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUP_DETAILS, 0, grp, null).open();
                }
            } else if (act.startsWith("admin:lp_toggle_group_bypass:")) {
                String grp = act.substring("admin:lp_toggle_group_bypass:".length());
                plugin.getPermissionManager().toggleGroupPermission(grp, "sticker.bypass.cooldown");
                SoundUtil.playExpPickup(player, 1.5f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUP_DETAILS, 0, grp, null).open();
            } else if (act.startsWith("admin:lp_toggle_group_admin:")) {
                String grp = act.substring("admin:lp_toggle_group_admin:".length());
                plugin.getPermissionManager().toggleGroupPermission(grp, "sticker.admin");
                SoundUtil.playExpPickup(player, 1.5f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LUCKPERMS_GROUP_DETAILS, 0, grp, null).open();
            } else if (act.startsWith("admin:lp_player_actions:")) {
                String targetPlayerName = act.substring("admin:lp_player_actions:".length());
                Player target = Bukkit.getPlayerExact(targetPlayerName);
                if (target != null) {
                    plugin.getPermissionManager().grantPermission(target, "vebastickers.pack.*");
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>All pack permissions granted for player <gold>" + target.getName() + "</gold>!</green>"));
                    SoundUtil.playExpPickup(player, 1.5f);
                }

            // --- Live Config Setters ---
            } else if ("admin:cfg_toggle_hologram".equalsIgnoreCase(act)) {
                if (plugin.getFloatingStickerManager() != null) {
                    plugin.getFloatingStickerManager().setEnabled(!plugin.getFloatingStickerManager().isEnabled());
                }
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_economy".equalsIgnoreCase(act)) {
                if (plugin.getEconomyManager() != null) {
                    plugin.getEconomyManager().setEnabled(!plugin.getEconomyManager().isEnabled());
                }
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_http".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleHttpServer();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_sound".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleSound();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_inline".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleInlineStickers();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_cycle_cooldown".equalsIgnoreCase(act)) {
                double cd = plugin.getConfigManager().getCooldownSeconds();
                double nextCd = (cd <= 1.0) ? 2.0 : (cd <= 2.0) ? 3.0 : (cd <= 3.0) ? 5.0 : 1.0;
                plugin.getConfigManager().setCooldownSeconds(nextCd);
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_pack_join".equalsIgnoreCase(act)) {
                plugin.getConfigManager().togglePackSendOnJoin();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_locked_gui".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleGuiShowLocked();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_tooltip".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleHoverTooltip();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();
            } else if ("admin:cfg_toggle_tab_comp".equalsIgnoreCase(act)) {
                plugin.getConfigManager().toggleTabCompletion();
                SoundUtil.playButtonNavClick(player, 1.4f);
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.CONFIG_SETTINGS).open();

            // --- Moderation Handlers ---
            } else if (act.startsWith("admin:ban_click:")) {
                String targetName = act.substring("admin:ban_click:".length());
                Player target = Bukkit.getPlayerExact(targetName);
                if (target != null) {
                    long durationMins = (event.getClick() == ClickType.SHIFT_LEFT) ? 0 : (event.getClick() == ClickType.RIGHT ? 1440 : 30);
                    plugin.getPlayerDataManager().banPlayer(target.getUniqueId(), durationMins, "Admin Panel Restriction");
                    SoundUtil.playLightningThunder(player);
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Player <yellow>" + target.getName() + "</yellow> restricted from using stickers (" + (durationMins == 0 ? "Permanent" : durationMins + " mins") + ").</green>"));
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.MODERATION).open();
                }
            } else if (act.startsWith("admin:unban:")) {
                String uuidStr = act.substring("admin:unban:".length());
                try {
                    UUID targetUuid = UUID.fromString(uuidStr);
                    plugin.getPlayerDataManager().unbanPlayer(targetUuid);
                    SoundUtil.playExpPickup(player, 1.4f);
                    OfflinePlayer offPlayer = Bukkit.getOfflinePlayer(targetUuid);
                    String name = offPlayer.getName() != null ? offPlayer.getName() : uuidStr;
                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("player", name);
                    player.sendMessage(plugin.getConfigManager().getMessage("admin-unban-success", placeholders));
                    new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.MODERATION).open();
                } catch (Exception ignored) {}
            } else if ("admin:download_update".equalsIgnoreCase(act)) {
                SoundUtil.playBeaconActivate(player);
                player.closeInventory();
                plugin.getUpdateChecker().downloadAndApplyUpdateAsync(player);
            } else if ("admin:check_update".equalsIgnoreCase(act)) {
                SoundUtil.playButtonClick(player);
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Checking GitHub for updates...</yellow>"));
                plugin.getUpdateChecker().checkAsync().thenAccept(avail -> {
                    com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                        new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
                        if (avail) {
                            player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>New update available: <gold>v" + plugin.getUpdateChecker().getLatestVersion() + "</gold></green>"));
                        } else {
                            player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>VebaStickers is up to date.</green>"));
                        }
                    });
                });
            } else if ("admin:reload_all".equalsIgnoreCase(act)) {
                SoundUtil.playAnvilUse(player, 0.8f, 1.5f);
                plugin.reloadAll();
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-reload-success"));
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
            } else if ("admin:rebuild_pack".equalsIgnoreCase(act)) {
                SoundUtil.playAnvilUse(player, 0.8f, 1.2f);
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<aqua>Rebuilding resource pack and synchronizing SHA-1 checksum...</aqua>"));
                com.veba.sticker.util.SchedulerUtil.runAsync(plugin, () -> {
                    plugin.getDynamicPackManager().generateAndSyncPack();
                    plugin.getBedrockPackManager().exportBedrockPackAsync();
                    if (plugin.getResourcePackManager() != null) {
                        plugin.getResourcePackManager().updateCachedSha1();
                    }
                    com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                        player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-sync-success"));
                        new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
                    });
                });
            } else if (act.startsWith("admin:set_lang:")) {
                String langCode = act.substring("admin:set_lang:".length());
                String matched = com.veba.sticker.manager.LanguageManager.matchLanguageCode(langCode);
                plugin.getLanguageManager().setServerLanguage(matched);
                plugin.getLanguageManager().setPlayerLanguage(player.getUniqueId(), matched);
                SoundUtil.playLevelUp(player);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("lang", com.veba.sticker.manager.LanguageManager.getFlag(matched) + " " + com.veba.sticker.manager.LanguageManager.getDisplayName(matched) + " [" + matched.toUpperCase() + "]");
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-lang-set", placeholders));
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LANGUAGES).open();
            }
        }
    }

    private void handleLanguageMenuClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) return;

        Player player = (Player) event.getWhoClicked();
        com.veba.sticker.gui.LanguageMenu menu = (com.veba.sticker.gui.LanguageMenu) event.getInventory().getHolder();

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54) return;

        String act = menu.getActionForSlot(slot);
        if (act == null) return;

        if (act.startsWith("lang:")) {
            String langCode = act.substring("lang:".length());
            String matched = com.veba.sticker.manager.LanguageManager.matchLanguageCode(langCode);

            boolean isRightClick = event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT;
            if (isRightClick && (player.hasPermission("sticker.admin") || menu.isAdminMode())) {
                plugin.getLanguageManager().setServerLanguage(matched);
                plugin.getLanguageManager().setPlayerLanguage(player.getUniqueId(), matched);
                SoundUtil.playLevelUp(player);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("lang", com.veba.sticker.manager.LanguageManager.getFlag(matched) + " " + com.veba.sticker.manager.LanguageManager.getDisplayName(matched) + " [" + matched.toUpperCase() + "]");
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-lang-set", placeholders));
            } else {
                plugin.getLanguageManager().setPlayerLanguage(player.getUniqueId(), matched);
                SoundUtil.playLevelUp(player);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("lang", com.veba.sticker.manager.LanguageManager.getFlag(matched) + " " + com.veba.sticker.manager.LanguageManager.getDisplayName(matched) + " [" + matched.toUpperCase() + "]");
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "player-lang-set", placeholders));
            }

            if (menu.isAdminMode()) {
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.LANGUAGES).open();
            } else {
                new StickerMenu(plugin, player, null, 0).open();
            }
        } else if ("nav:back".equalsIgnoreCase(act)) {
            SoundUtil.playPageTurn(player);
            if (menu.isAdminMode()) {
                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.DASHBOARD).open();
            } else {
                new StickerMenu(plugin, player, null, 0).open();
            }
        } else if ("nav:close".equalsIgnoreCase(act)) {
            player.closeInventory();
        }
    }

    private void sendInteractiveGuide(Player player) {
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.header", "<dark_gray>========================================</dark_gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.title", "       <gradient:#FF8C00:#FFD700><b>✦ STICKER USAGE GUIDE ✦</b></gradient>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.header", "<dark_gray>========================================</dark_gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step1-title", "<gold>1. How to Send?</gold>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step1-line1", "   <gray>• <green>Left Click</green> a sticker inside the <yellow>/sticker</yellow> menu.</gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step1-line2", "   <gray>• Or type <white>:code:</white> directly into chat (e.g., <white>:pepe_kek:</white>).</gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step2-title", "<gold>2. Favorites System ⭐</gold>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step2-line1", "   <gray>• <yellow>Right Click</yellow> any sticker in the menu to add or remove favorites.</gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step3-title", "<gold>3. Locked Stickers 🔒</gold>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step3-line1", "   <gray>• Some stickers require VIP rank or special permissions.</gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step4-title", "<gold>4. Sounds & Settings 🔊</gold>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.step4-line1", "   <gray>• Use <yellow>/sticker toggle</yellow> to toggle notification audio.</gray>", null));
        player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "guide.header", "<dark_gray>========================================</dark_gray>", null));
    }

    private void handlePackPromptClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) return;

        Player player = (Player) event.getWhoClicked();
        com.veba.sticker.gui.PackPromptMenu menu = (com.veba.sticker.gui.PackPromptMenu) event.getInventory().getHolder();

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 27) return;

        String act = menu.getActionForSlot(slot);
        if (act == null) return;

        UUID uuid = player.getUniqueId();

        if ("pack:toggle_remember".equalsIgnoreCase(act)) {
            boolean current = plugin.getPlayerDataManager().isPackPromptRemembered(uuid);
            plugin.getPlayerDataManager().setPackPromptRemembered(uuid, !current);
            SoundUtil.playButtonNavClick(player, 1.4f);
            new com.veba.sticker.gui.PackPromptMenu(plugin, player).open();
            return;
        }

        if ("pack:full_gui".equalsIgnoreCase(act)) {
            SoundUtil.playLevelUp(player);
            player.closeInventory();
            plugin.getPlayerDataManager().setPackDecision(uuid, "FULL_GUI");
            plugin.getPlayerDataManager().setHasPromptedPack(uuid, true);
            player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-choice-full-success"));
            plugin.getResourcePackManager().sendPack(player, plugin.getConfigManager().isPackForce());
            return;
        }

        if ("pack:stickers_only".equalsIgnoreCase(act)) {
            SoundUtil.playSound(player, 0.8f, 1.2f, "ENTITY_PLAYER_LEVELUP", "LEVEL_UP");
            player.closeInventory();
            plugin.getPlayerDataManager().setPackDecision(uuid, "STICKERS_ONLY");
            plugin.getPlayerDataManager().setHasPromptedPack(uuid, true);
            player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-choice-stickers-success"));
            plugin.getResourcePackManager().sendPack(player, plugin.getConfigManager().isPackForce());
            return;
        }

        if ("pack:decline".equalsIgnoreCase(act)) {
            SoundUtil.playNoteBass(player, 0.8f, 0.7f);
            player.closeInventory();
            plugin.getPlayerDataManager().setPackDecision(uuid, "DECLINED");
            plugin.getPlayerDataManager().setHasPromptedPack(uuid, true);
            plugin.getResourcePackManager().clearPack(player);
            player.sendMessage(plugin.getLanguageManager().getMessage(player, "pack-declined-warning"));
            return;
        }
    }

    private void triggerGuiImport(Player player, String rawSource, String modeStr, boolean dryRun, boolean guiToggleDryRun) {
        player.closeInventory();
        SoundUtil.playButtonClick(player);

        com.veba.sticker.manager.PackImportManager.ImportOptions opts = new com.veba.sticker.manager.PackImportManager.ImportOptions();
        opts.rawSource = rawSource;
        opts.targetMode = com.veba.sticker.manager.PackImportManager.ImportTargetMode.fromString(modeStr);
        opts.dryRun = dryRun;

        player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-started",
                Collections.singletonMap("source", rawSource)));

        plugin.getPackImportManager().importAdvancedAsync(opts).thenAccept(res -> {
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (!res.success) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-failed",
                            Collections.singletonMap("error", res.errorMessage != null ? res.errorMessage : "Unknown error")));
                    SoundUtil.playNoteBass(player, 1.0f, 0.5f);
                    return;
                }

                if (res.dryRun) {
                    Map<String, String> ph = new HashMap<>();
                    ph.put("source", res.detectedSourceType.getDisplayName());
                    ph.put("stickers", String.valueOf(res.stickerCount));
                    ph.put("emojis", String.valueOf(res.emojiCount));
                    ph.put("skipped", String.valueOf(res.skippedCount));
                    ph.put("missing", String.valueOf(res.missingTextureCount));
                    ph.put("time", String.valueOf(res.elapsedTimeMs));
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-dryrun-success", ph));
                    SoundUtil.playExpPickup(player, 1.4f);
                } else {
                    Map<String, String> ph = new HashMap<>();
                    ph.put("count", String.valueOf(res.importedCount));
                    ph.put("stickers", String.valueOf(res.stickerCount));
                    ph.put("emojis", String.valueOf(res.emojiCount));
                    ph.put("source", res.detectedSourceType.getDisplayName());
                    ph.put("category", res.emojiCategory != null && !res.emojiCategory.equals(res.category)
                            ? (res.category + " / " + res.emojiCategory) : res.category);
                    ph.put("time", String.valueOf(res.elapsedTimeMs));
                    ph.put("backup", res.backupId != null ? res.backupId : "none");
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-import-migration-success", ph));
                    SoundUtil.playLevelUp(player);
                }

                new com.veba.sticker.gui.AdminMenu(plugin, player, com.veba.sticker.gui.AdminMenu.AdminView.IMPORT_WIZARD, 0, null, modeStr + ":" + guiToggleDryRun).open();
            });
        });
    }
}

