package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.MenuUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * 54-Slot Interactive Quick Setup Wizard Panel.
 * Allows server administrators to configure essential settings with 1-click toggles:
 * - Resource Pack Delivery Mode (Auto / HTTP / External)
 * - Discord Webhook Mirror (Toggle & Test)
 * - 1-Click Default Content Management (Keep / Purge / Restore)
 * - 3D Hologram Heads
 * - Multi-Language (i18n)
 * - Health Verification
 */
public class SetupWizardMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private Inventory inventory;
    private final Map<Integer, String> slotActions = new HashMap<>();

    public SetupWizardMenu(@NotNull StickerPlugin plugin, @NotNull Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    public void open() {
        this.inventory = MenuUtil.createInventory(this, 54, ColorUtil.parseGuiText("<gradient:#FF5555:#FFAA00><b>✦ VebaStickers Setup Wizard ✦</b></gradient>"));
        slotActions.clear();

        fillBackground();
        renderControls();

        player.openInventory(this.inventory);
        com.veba.sticker.util.SoundUtil.playChestOpen(player);
    }

    private void fillBackground() {
        ItemStack borderCyan = com.veba.sticker.util.ItemUtil.createPane("CYAN", " ");
        ItemStack borderOrange = com.veba.sticker.util.ItemUtil.createPane("ORANGE", " ");
        ItemStack fillerGray = com.veba.sticker.util.ItemUtil.createPane("GRAY", " ");

        // Frame top & bottom
        for (int i = 0; i < 9; i++) {
            inventory.setItem(i, (i % 2 == 0) ? borderOrange : borderCyan);
            inventory.setItem(45 + i, (i % 2 == 0) ? borderOrange : borderCyan);
        }
        for (int row = 1; row <= 4; row++) {
            inventory.setItem(row * 9, borderCyan);
            inventory.setItem(row * 9 + 8, borderCyan);
        }

        // Fill empty background
        for (int i = 0; i < 54; i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, fillerGray);
            }
        }
    }

    private void renderControls() {
        // ── Slot 10: Pack Delivery ──
        String currentStrategy = plugin.getConfig().getString("pack-delivery.strategy", "AUTO");
        com.veba.sticker.pack.PackHttpServer httpSrv = plugin.getResourcePackManager().getHttpServer();
        boolean httpRunning = httpSrv != null && httpSrv.isRunning();
        int httpPort = httpSrv != null ? httpSrv.getPort() : plugin.getConfigManager().getHttpServerPort();
        boolean autoPrompt = plugin.getConfig().getBoolean("resource-pack.send-on-join", true);

        List<String> packLore = new ArrayList<>();
        packLore.add("<dark_gray>Delivery Strategy</dark_gray>");
        packLore.add("");
        packLore.add(" <gray>• Current Mode: <yellow><b>" + currentStrategy + "</b></yellow></gray>");
        packLore.add(" <gray>• Internal HTTP Server: " + (httpRunning ? "<green>ACTIVE (Port " + httpPort + ")</green>" : "<red>DISABLED</red>") + "</gray>");
        packLore.add(" <gray>• Prompt on Join: " + (autoPrompt ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>");
        packLore.add("");
        packLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        packLore.add("<yellow>Left-Click: <gray>Cycle Delivery Mode (AUTO ➔ HTTP ➔ EXTERNAL)</gray></yellow>");
        packLore.add("<yellow>Right-Click: <gray>Toggle Auto-Prompt on Login</gray></yellow>");

        inventory.setItem(10, createItem(Material.CHEST, "<gold><b>1. Resource Pack Delivery</b></gold>", packLore));
        slotActions.put(10, "TOGGLE_PACK_STRATEGY");

        // ── Slot 12: Discord Webhook Live Mirror ──
        boolean discordEnabled = plugin.getConfig().getBoolean("discord.webhook.enabled", false);
        String discordUrl = plugin.getConfig().getString("discord.webhook.url", "").trim();
        String discordMode = plugin.getConfig().getString("discord.webhook.mode", "ALL_CHAT");

        List<String> discordLore = new ArrayList<>();
        discordLore.add("<dark_gray>Live Chat & Sticker Mirror (No Bots!)</dark_gray>");
        discordLore.add("");
        discordLore.add(" <gray>• Status: " + (discordEnabled ? "<green><b>ENABLED</b></green>" : "<red><b>DISABLED</b></red>") + "</gray>");
        discordLore.add(" <gray>• Mode: <yellow>" + discordMode + "</yellow></gray>");
        discordLore.add(" <gray>• Webhook URL: <white>" + (discordUrl.isEmpty() ? "<red>Not Configured (Empty)</red>" : "Configured (" + (discordUrl.length() > 25 ? discordUrl.substring(0, 25) + "..." : discordUrl) + ")") + "</white></gray>");
        discordLore.add(" <gray>• Avatars: <aqua>3D Player Head (mc-heads.net)</aqua></gray>");
        discordLore.add("");
        discordLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        discordLore.add("<yellow>Left-Click: <gray>Toggle Webhook On/Off</gray></yellow>");
        discordLore.add("<yellow>Right-Click: <gray>Send Live Ping Test to Discord</gray></yellow>");
        discordLore.add("<gold>Shift-Click: <gray>Open Advanced Discord Settings Panel ⚙</gray></gold>");

        inventory.setItem(12, com.veba.sticker.util.ItemUtil.createDye("BLUE", "<aqua><b>2. Discord Webhook Integration</b></aqua>", discordLore));
        slotActions.put(12, "TOGGLE_DISCORD");

        // ── Slot 14: Default Sample Content (Stickers & Emojis) ──
        int totalStickers = plugin.getStickerManager().getAllStickers().size();
        int totalEmojis = plugin.getStickerManager().getAllEmojis().size();

        List<String> contentLore = new ArrayList<>();
        contentLore.add("<dark_gray>Sample Stickers & Emojis Manager</dark_gray>");
        contentLore.add("");
        contentLore.add(" <gray>• Registered Stickers: <white><b>" + totalStickers + "</b> items</white></gray>");
        contentLore.add(" <gray>• Registered Emojis: <white><b>" + totalEmojis + "</b> items</white></gray>");
        contentLore.add("");
        contentLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        contentLore.add("<green>Left-Click: <gray>Keep & Confirm Default Content</gray></green>");
        contentLore.add("<red>Right-Click: <gray>1-Click PURGE All Defaults (Clean Slate)</gray></red>");
        contentLore.add("<gold>Shift+Left-Click: <gray>Restore Default Sample Content</gray></gold>");

        inventory.setItem(14, createItem(Material.PAINTING, "<yellow><b>3. Default Sample Content</b></yellow>", contentLore));
        slotActions.put(14, "MANAGE_DEFAULTS");

        // ── Slot 16: 3D Hologram Heads ──
        boolean holoEnabled = plugin.getConfig().getBoolean("floating-stickers.enabled", true);
        String holoType = plugin.getConfig().getString("floating-stickers.type", "ARMOR_STAND");

        List<String> holoLore = new ArrayList<>();
        holoLore.add("<dark_gray>3D Floating Chat Holograms</dark_gray>");
        holoLore.add("");
        holoLore.add(" <gray>• Status: " + (holoEnabled ? "<green><b>ENABLED</b></green>" : "<red><b>DISABLED</b></red>") + "</gray>");
        holoLore.add(" <gray>• Engine Type: <yellow>" + holoType + "</yellow></gray>");
        holoLore.add(" <gray>• Cross-Play: <aqua>Visible to Java + Bedrock</aqua></gray>");
        holoLore.add("");
        holoLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        holoLore.add("<yellow>Left-Click: <gray>Toggle Holograms On/Off</gray></yellow>");

        inventory.setItem(16, createItem(Material.ARMOR_STAND, "<light_purple><b>4. 3D Floating Stickers</b></light_purple>", holoLore));
        slotActions.put(16, "TOGGLE_HOLO");

        // ── Slot 28: Multi-Language Selector (i18n) ──
        String currentLang = plugin.getConfig().getString("language", "en");
        List<String> langLore = new ArrayList<>();
        langLore.add("<dark_gray>Internationalization (i18n)</dark_gray>");
        langLore.add("");
        langLore.add(" <gray>• Default Server Language: <white><b>" + currentLang.toUpperCase() + "</b> (" + com.veba.sticker.manager.LanguageManager.getDisplayName(currentLang) + ")</white></gray>");
        langLore.add(" <gray>• Per-Player Locale: <green>Enabled</green></gray>");
        langLore.add("");
        langLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        langLore.add("<yellow>Click to open Language Selection Menu</yellow>");

        inventory.setItem(28, createItem(Material.BOOK, "<green><b>5. Server Language (i18n)</b></green>", langLore));
        slotActions.put(28, "OPEN_LANGUAGES");

        // ── Slot 30: Sound Feedback Effects ──
        boolean soundEnabled = plugin.getConfig().getBoolean("sound.enabled", true);
        List<String> soundLore = new ArrayList<>();
        soundLore.add("<dark_gray>Audio Feedback</dark_gray>");
        soundLore.add("");
        soundLore.add(" <gray>• Status: " + (soundEnabled ? "<green><b>ENABLED</b></green>" : "<red><b>DISABLED</b></red>") + "</gray>");
        soundLore.add(" <gray>• Sound: <yellow>" + plugin.getConfig().getString("sound.name", "block.note_block.chime") + "</yellow></gray>");
        soundLore.add("");
        soundLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        soundLore.add("<yellow>Click to toggle sound effects</yellow>");

        inventory.setItem(30, createItem(Material.NOTE_BLOCK, "<gold><b>6. Sound Feedback Effects</b></gold>", soundLore));
        slotActions.put(30, "TOGGLE_SOUND");

        // ── Slot 32: Diagnostics & Health Verification ──
        List<String> verifyLore = new ArrayList<>();
        verifyLore.add("<dark_gray>Integrity Diagnostic</dark_gray>");
        verifyLore.add("");
        verifyLore.add(" <gray>Validates HD textures, models, font JSONs,</gray>");
        verifyLore.add(" <gray>and internal HTTP server status.</gray>");
        verifyLore.add("");
        verifyLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        verifyLore.add("<yellow>Click to run health check report</yellow>");

        inventory.setItem(32, createItem(Material.COMPASS, "<aqua><b>7. Verify System Health</b></aqua>", verifyLore));
        slotActions.put(32, "RUN_VERIFY");

        // ── Slot 34: Interactive Welcome Book ──
        List<String> bookLore = new ArrayList<>();
        bookLore.add("<dark_gray>Interactive Book & Quill</dark_gray>");
        bookLore.add("");
        bookLore.add(" <gray>Open the flippable Welcome Guide Book</gray>");
        bookLore.add(" <gray>with clickable quick-action buttons.</gray>");
        bookLore.add("");
        bookLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        bookLore.add("<yellow>Click to open Setup Book</yellow>");

        inventory.setItem(34, createItem(Material.WRITTEN_BOOK, "<yellow><b>8. Read Setup Book Guide</b></yellow>", bookLore));
        slotActions.put(34, "OPEN_BOOK");

        // ── Slot 49: [✔ Complete Setup & Save Configuration] ──
        List<String> saveLore = new ArrayList<>();
        saveLore.add("<dark_gray>Finish Onboarding</dark_gray>");
        saveLore.add("");
        saveLore.add(" <green>• Saves all settings to disk</green>");
        saveLore.add(" <green>• Marks initial setup as complete</green>");
        saveLore.add(" <green>• Closes wizard dashboard</green>");
        saveLore.add("");
        saveLore.add("<dark_gray>──────────────────────────────</dark_gray>");
        saveLore.add("<yellow><b>▶ Click to Save & Finish Setup</b></yellow>");

        inventory.setItem(49, createItem(Material.EMERALD_BLOCK, "<green><b>✔ FINISH & SAVE SETUP</b></green>", saveLore));
        slotActions.put(49, "COMPLETE_SETUP");
    }

    public void handleClick(int slot, boolean isRightClick, boolean isShiftClick) {
        String action = slotActions.get(slot);
        if (action == null) return;

        switch (action) {
            case "TOGGLE_PACK_STRATEGY": {
                if (isRightClick) {
                    boolean cur = plugin.getConfig().getBoolean("resource-pack.send-on-join", true);
                    plugin.getConfig().set("resource-pack.send-on-join", !cur);
                    plugin.saveConfig();
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Resource pack send-on-join set to: <b>" + (!cur) + "</b></yellow>"));
                } else {
                    String cur = plugin.getConfig().getString("pack-delivery.strategy", "AUTO").toUpperCase();
                    String next = "AUTO".equals(cur) ? "HTTP" : "HTTP".equals(cur) ? "EXTERNAL" : "AUTO";
                    plugin.getConfig().set("pack-delivery.strategy", next);
                    plugin.saveConfig();
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Pack delivery strategy updated to: <b>" + next + "</b></yellow>"));
                }
                open();
                break;
            }

            case "TOGGLE_DISCORD": {
                if (isShiftClick) {
                    new DiscordSettingsMenu(plugin, player).open();
                    return;
                }
                if (isRightClick) {
                    player.closeInventory();
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Testing Discord Webhook connection...</yellow>"));
                    plugin.getDiscordWebhookManager().testWebhook(player).thenAccept(res -> {
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + res));
                    });
                } else {
                    boolean cur = plugin.getConfig().getBoolean("discord.webhook.enabled", false);
                    plugin.getConfig().set("discord.webhook.enabled", !cur);
                    plugin.saveConfig();
                    plugin.getDiscordWebhookManager().reloadConfig();
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Discord Webhook integration set to: <b>" + (!cur ? "ENABLED" : "DISABLED") + "</b></yellow>"));
                    open();
                }
                break;
            }

            case "MANAGE_DEFAULTS": {
                if (isRightClick) {
                    player.closeInventory();
                    plugin.getSetupManager().purgeAllDefaults(player);
                } else if (isShiftClick) {
                    player.closeInventory();
                    plugin.getSetupManager().restoreAllDefaults(player);
                } else {
                    player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Default sample content confirmed active.</green>"));
                }
                break;
            }

            case "TOGGLE_HOLO": {
                boolean cur = plugin.getConfig().getBoolean("floating-stickers.enabled", true);
                plugin.getConfig().set("floating-stickers.enabled", !cur);
                plugin.saveConfig();
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>3D Floating Stickers set to: <b>" + (!cur ? "ENABLED" : "DISABLED") + "</b></yellow>"));
                open();
                break;
            }

            case "OPEN_LANGUAGES": {
                new AdminMenu(plugin, player, AdminMenu.AdminView.LANGUAGES).open();
                break;
            }

            case "TOGGLE_SOUND": {
                boolean cur = plugin.getConfig().getBoolean("sound.enabled", true);
                plugin.getConfig().set("sound.enabled", !cur);
                plugin.saveConfig();
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Sound effects set to: <b>" + (!cur ? "ENABLED" : "DISABLED") + "</b></yellow>"));
                open();
                break;
            }

            case "RUN_VERIFY": {
                player.closeInventory();
                org.bukkit.Bukkit.dispatchCommand(player, "vsa verify");
                break;
            }

            case "OPEN_BOOK": {
                player.closeInventory();
                plugin.getSetupManager().openWelcomeBook(player);
                break;
            }

            case "COMPLETE_SETUP": {
                plugin.getSetupManager().markSetupCompleted(player);
                plugin.saveConfig();
                player.closeInventory();
                com.veba.sticker.util.SoundUtil.playSuccessChallenge(player);
                ColorUtil.sendMessage(player, plugin.getConfigManager().getPrefix() + "<green><b>✔ Setup wizard completed successfully!</b> Welcome to VebaStickers.</green>");
                break;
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
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
