package com.veba.sticker.gui;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.discord.DiscordWebhookManager;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.ItemUtil;
import com.veba.sticker.util.MenuUtil;
import com.veba.sticker.util.SoundUtil;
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
 * 54-Slot Interactive Discord Webhook Control Panel.
 * Allows administrators to toggle, configure, and monitor all Discord features:
 * - Master Switch, Chat Mirror, Sticker Embeds, Emojis
 * - Individual Event Toggles: Joins, Quits, Deaths, Advancements, Server Lifecycle
 * - Security: @everyone / @here Mention Filter, Discord Invites
 * - Aesthetic: Embed Mode vs Plain Text, Avatar Provider
 * - Live Diagnostics: Test Webhook Ping, Webhook URL state
 */
public class DiscordSettingsMenu implements InventoryHolder {

    private final StickerPlugin plugin;
    private final Player player;
    private final boolean returnToAdmin;
    private Inventory inventory;
    private final Map<Integer, String> slotActions = new HashMap<>();

    public DiscordSettingsMenu(@NotNull StickerPlugin plugin, @NotNull Player player, boolean returnToAdmin) {
        this.plugin = plugin;
        this.player = player;
        this.returnToAdmin = returnToAdmin;
    }

    public DiscordSettingsMenu(@NotNull StickerPlugin plugin, @NotNull Player player) {
        this(plugin, player, false);
    }

    public void open() {
        this.inventory = MenuUtil.createInventory(this, 54, ColorUtil.parseGuiText("<gradient:#5865F2:#57F287><b>✦ Discord Webhook Settings ✦</b></gradient>"));
        slotActions.clear();

        fillBackground();
        renderControls();

        player.openInventory(this.inventory);
        com.veba.sticker.util.SoundUtil.playChestOpen(player);
    }

    private void fillBackground() {
        ItemStack borderBlue = com.veba.sticker.util.ItemUtil.createPane("BLUE", " ");
        ItemStack borderCyan = com.veba.sticker.util.ItemUtil.createPane("CYAN", " ");
        ItemStack fillerGray = com.veba.sticker.util.ItemUtil.createPane("GRAY", " ");

        // Frame top & bottom
        for (int i = 0; i < 9; i++) {
            inventory.setItem(i, (i % 2 == 0) ? borderBlue : borderCyan);
            inventory.setItem(45 + i, (i % 2 == 0) ? borderBlue : borderCyan);
        }
        for (int row = 1; row <= 4; row++) {
            inventory.setItem(row * 9, borderBlue);
            inventory.setItem(row * 9 + 8, borderBlue);
        }

        for (int i = 0; i < 54; i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, fillerGray);
            }
        }
    }

    public void renderControls() {
        slotActions.clear();
        DiscordWebhookManager mgr = plugin.getDiscordWebhookManager();
        if (mgr == null) return;

        // ── Slot 10: Master Switch ──
        boolean masterOn = mgr.isMasterEnabled();
        inventory.setItem(10, com.veba.sticker.util.ItemUtil.createDye(
                masterOn ? "LIME" : "GRAY",
                masterOn ? "<green><b>🔌 Master Discord Webhook: ACTIVE</b></green>" : "<red><b>🔌 Master Discord Webhook: DISABLED</b></red>",
                Arrays.asList(
                        "<gray>Master toggle for all Discord bridge features.</gray>",
                        "",
                        " <gray>• Current State: " + (masterOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Primary URL: " + (mgr.getWebhookUrl().isEmpty() ? "<red>Not Set</red>" : "<white>Configured</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Master Webhook On/Off</yellow>"
                )
        ));
        slotActions.put(10, "TOGGLE_MASTER");

        // ── Slot 12: Chat Mirroring ──
        boolean chatOn = mgr.isChatEnabled();
        inventory.setItem(12, createItem(
                chatOn ? ItemUtil.resolveMaterial("WRITABLE_BOOK", "BOOK_AND_QUILL") : Material.BOOK,
                chatOn ? "<green><b>💬 Chat Mirroring: ON</b></green>" : "<red><b>💬 Chat Mirroring: OFF</b></red>",
                Arrays.asList(
                        "<gray>Mirrors in-game player chat messages</gray>",
                        "<gray>to your Discord channel with 3D player heads.</gray>",
                        "",
                        " <gray>• State: " + (chatOn ? "<green>ACTIVE</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Prefix Support: " + (mgr.getCleanUsername(player)) + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Chat Mirroring</yellow>"
                )
        ));
        slotActions.put(12, "TOGGLE_CHAT");

        // ── Slot 14: Sticker Embeds & Images ──
        boolean stickersOn = mgr.isStickersEnabled();
        boolean embedsOn = mgr.isStickersSendEmbed();
        inventory.setItem(14, createItem(
                stickersOn ? Material.PAINTING : Material.ITEM_FRAME,
                stickersOn ? "<gold><b>🖼️ Sticker HD Embeds: ON</b></gold>" : "<red><b>🖼️ Sticker HD Embeds: OFF</b></red>",
                Arrays.asList(
                        "<gray>Sends high-resolution image embeds and</gray>",
                        "<gray>attachments when players send stickers in chat.</gray>",
                        "",
                        " <gray>• Sticker Forwarding: " + (stickersOn ? "<green>ACTIVE</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Image Attachment/Embed: " + (embedsOn ? "<green>YES</green>" : "<red>NO</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Sticker Embeds</yellow>"
                )
        ));
        slotActions.put(14, "TOGGLE_STICKERS");

        // ── Slot 16: Custom Emoji Mapping ──
        boolean emojisOn = mgr.isEmojisEnabled();
        inventory.setItem(16, createItem(
                emojisOn ? Material.NAME_TAG : ItemUtil.resolveMaterial("LEAD", "LEASH"),
                emojisOn ? "<aqua><b>😃 Emoji Conversion: ON</b></aqua>" : "<red><b>😃 Emoji Conversion: OFF</b></red>",
                Arrays.asList(
                        "<gray>Converts :emoji: and unicode symbols</gray>",
                        "<gray>into real Discord emojis (:fire: ➔ 🔥).</gray>",
                        "",
                        " <gray>• State: " + (emojisOn ? "<green>ACTIVE</green>" : "<red>DISABLED</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Emoji Conversion</yellow>"
                )
        ));
        slotActions.put(16, "TOGGLE_EMOJIS");

        // ── Slot 19: Player Join Messages ──
        boolean joinOn = mgr.isJoinEnabled();
        inventory.setItem(19, createItem(
                joinOn ? Material.EMERALD : Material.POISONOUS_POTATO,
                joinOn ? "<green><b>🟢 Join Notifications: ON</b></green>" : "<red><b>🟢 Join Notifications: OFF</b></red>",
                Arrays.asList(
                        "<gray>Sends a notification when a player connects.</gray>",
                        "",
                        " <gray>• State: " + (joinOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Mode: " + (mgr.isJoinUseEmbed() ? "<gold>Embed</gold>" : "<white>Plain Text</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Join Messages</yellow>"
                )
        ));
        slotActions.put(19, "TOGGLE_JOIN");

        // ── Slot 20: Player Quit Messages ──
        boolean quitOn = mgr.isQuitEnabled();
        inventory.setItem(20, createItem(
                quitOn ? Material.REDSTONE : Material.GUNPOWDER,
                quitOn ? "<red><b>🔴 Quit Notifications: ON</b></red>" : "<red><b>🔴 Quit Notifications: OFF</b></red>",
                Arrays.asList(
                        "<gray>Sends a notification when a player disconnects.</gray>",
                        "",
                        " <gray>• State: " + (quitOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Mode: " + (mgr.isQuitUseEmbed() ? "<gold>Embed</gold>" : "<white>Plain Text</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Quit Messages</yellow>"
                )
        ));
        slotActions.put(20, "TOGGLE_QUIT");

        // ── Slot 21: Player Death Messages ──
        boolean deathOn = mgr.isDeathEnabled();
        inventory.setItem(21, createItem(
                deathOn ? ItemUtil.resolveMaterial("SKELETON_SKULL", "SKULL_ITEM") : Material.BONE,
                deathOn ? "<dark_red><b>☠️ Death Notifications: ON</b></dark_red>" : "<red><b>☠️ Death Notifications: OFF</b></red>",
                Arrays.asList(
                        "<gray>Sends in-game death messages with player head.</gray>",
                        "",
                        " <gray>• State: " + (deathOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Mode: " + (mgr.isDeathUseEmbed() ? "<gold>Embed</gold>" : "<white>Plain Text</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Death Messages</yellow>"
                )
        ));
        slotActions.put(21, "TOGGLE_DEATH");

        // ── Slot 22: Advancements & Achievements ──
        boolean advOn = mgr.isAdvancementEnabled();
        inventory.setItem(22, createItem(
                advOn ? Material.GOLDEN_APPLE : Material.APPLE,
                advOn ? "<yellow><b>🏆 Advancements & Achievements: ON</b></yellow>" : "<red><b>🏆 Advancements: OFF</b></red>",
                Arrays.asList(
                        "<gray>Celebrates player achievements in Discord</gray>",
                        "<gray>with title, description, and accent embed.</gray>",
                        "",
                        " <gray>• State: " + (advOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Mode: " + (mgr.isAdvancementUseEmbed() ? "<gold>Embed</gold>" : "<white>Plain Text</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Advancement Messages</yellow>"
                )
        ));
        slotActions.put(22, "TOGGLE_ADVANCEMENT");

        // ── Slot 23: Server Lifecycle (Online / Offline) ──
        boolean lifeOn = mgr.isLifecycleEnabled();
        inventory.setItem(23, createItem(
                lifeOn ? Material.BEACON : Material.GLASS,
                lifeOn ? "<light_purple><b>🚀 Server Start/Stop Alerts: ON</b></light_purple>" : "<red><b>🚀 Server Alerts: OFF</b></red>",
                Arrays.asList(
                        "<gray>Notifies Discord when Minecraft server starts</gray>",
                        "<gray>and when the server stops/restarts.</gray>",
                        "",
                        " <gray>• State: " + (lifeOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Server Lifecycle Alerts</yellow>"
                )
        ));
        slotActions.put(23, "TOGGLE_LIFECYCLE");

        // ── Slot 25: Ping Protection & Mention Filter ──
        boolean mentionsFilter = mgr.isChatFilterMentions();
        inventory.setItem(25, createItem(
                mentionsFilter ? Material.SHIELD : ItemUtil.resolveMaterial("IRON_BARS", "IRON_FENCE"),
                mentionsFilter ? "<aqua><b>🛡️ Mention Spam Protection: ON</b></aqua>" : "<red><b>🛡️ Mention Filter: OFF</b></red>",
                Arrays.asList(
                        "<gray>Neutralizes @everyone and @here pings sent</gray>",
                        "<gray>from in-game chat to prevent Discord raid spam.</gray>",
                        "",
                        " <gray>• Protection: " + (mentionsFilter ? "<green>ACTIVE (Safe)</green>" : "<red>DISABLED (Vulnerable)</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Mention Filter</yellow>"
                )
        ));
        slotActions.put(25, "TOGGLE_MENTIONS");

        // ── Slot 26: Web Link Filter ──
        boolean linksFilter = mgr.isChatFilterWebLinks();
        inventory.setItem(26, createItem(
                linksFilter ? ItemUtil.resolveMaterial("CHAIN", "IRON_FENCE", "LEAD", "LEASH") : ItemUtil.resolveMaterial("LEAD", "LEASH"),
                linksFilter ? "<aqua><b>🔗 Web Link Filter: ON</b></aqua>" : "<red><b>🔗 Web Link Filter: OFF</b></red>",
                Arrays.asList(
                        "<gray>Censors raw external HTTP/HTTPS URLs sent</gray>",
                        "<gray>in chat before broadcasting to Discord.</gray>",
                        "",
                        " <gray>• State: " + (linksFilter ? "<green>ACTIVE (Filtered)</green>" : "<red>DISABLED (Raw URLs)</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Web Link Filter</yellow>"
                )
        ));
        slotActions.put(26, "TOGGLE_LINKS");

        // ── Slot 28: Embeds vs Plain Text ──
        boolean embedsMode = mgr.isJoinUseEmbed();
        inventory.setItem(28, createItem(
                Material.COMPASS,
                "<gold><b>🎨 Message Style: " + (embedsMode ? "Discord Embeds" : "Plain Text") + "</b></gold>",
                Arrays.asList(
                        "<gray>Choose whether server events (joins, deaths, etc.)</gray>",
                        "<gray>are formatted as colorful Embeds or clean text.</gray>",
                        "",
                        " <gray>• Current Style: " + (embedsMode ? "<green>Color Accent Embeds</green>" : "<yellow>Simple Plain Text</yellow>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Embeds vs Plain Text</yellow>"
                )
        ));
        slotActions.put(28, "TOGGLE_EMBEDS");

        // ── Slot 30: Avatar Provider ──
        String provider = mgr.getAvatarProvider();
        inventory.setItem(30, createItem(
                ItemUtil.resolveMaterial("PLAYER_HEAD", "SKULL_ITEM"),
                "<light_purple><b>👤 Avatar Provider: " + provider + "</b></light_purple>",
                Arrays.asList(
                        "<gray>Provider used to generate 3D/2D player head</gray>",
                        "<gray>avatars for Discord webhook messages.</gray>",
                        "",
                        " <gray>• Current: <yellow><b>" + provider + "</b></yellow></gray>",
                        " <gray>• Supported: MC_HEADS, CRAVATAR, MINOTAR, VISAGE</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to cycle Avatar Provider</yellow>"
                )
        ));
        slotActions.put(30, "CYCLE_AVATAR");

        // ── Slot 32: Forwarding Mode ──
        String fMode = mgr.getMode();
        inventory.setItem(32, createItem(
                Material.DISPENSER,
                "<aqua><b>📡 Forwarding Mode: " + fMode + "</b></aqua>",
                Arrays.asList(
                        "<gray>Controls which chat messages are forwarded:</gray>",
                        " <gray>• ALL_CHAT: Every chat message</gray>",
                        " <gray>• STICKERS_AND_EMOJIS: Only messages with stickers/emojis</gray>",
                        " <gray>• STICKERS_ONLY: Only standalone stickers</gray>",
                        "",
                        " <gray>• Current Mode: <yellow><b>" + fMode + "</b></yellow></gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to cycle Forwarding Mode</yellow>"
                )
        ));
        slotActions.put(32, "CYCLE_MODE");

        // ── Slot 34: Test Webhook Ping ──
        inventory.setItem(34, createItem(
                ItemUtil.resolveMaterial("EXPERIENCE_BOTTLE", "EXP_BOTTLE"),
                "<green><b>⚡ Send Live Test Webhook</b></green>",
                Arrays.asList(
                        "<gray>Sends an instant test ping to your Discord channel</gray>",
                        "<gray>to verify connectivity, latency, and avatar rendering.</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to dispatch test webhook now</yellow>"
                )
        ));
        slotActions.put(34, "TEST_PING");

        // ── Slot 38: Rank Prefix in Discord ──
        boolean prefixOn = mgr.isChatIncludePrefix();
        inventory.setItem(38, createItem(
                prefixOn ? Material.GOLD_INGOT : Material.IRON_INGOT,
                prefixOn ? "<gold><b>🏷️ Player Rank Prefix: ON</b></gold>" : "<red><b>🏷️ Player Rank Prefix: OFF</b></red>",
                Arrays.asList(
                        "<gray>Prefixes player display names in Discord with</gray>",
                        "<gray>their LuckPerms or Scoreboard rank prefix.</gray>",
                        "",
                        " <gray>• State: " + (prefixOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        " <gray>• Preview: <white>" + mgr.getCleanUsername(player) + "</white></gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Player Rank Prefix</yellow>"
                )
        ));
        slotActions.put(38, "TOGGLE_PREFIX");

        // ── Slot 40: Primary Webhook URL ──
        String primaryUrl = mgr.getWebhookUrl();
        inventory.setItem(40, createItem(
                Material.TRIPWIRE_HOOK,
                "<gold><b>🔗 Primary Webhook URL</b></gold>",
                Arrays.asList(
                        "<gray>Target channel for player chat and stickers.</gray>",
                        "",
                        " <gray>• URL: " + (primaryUrl.isEmpty() ? "<red>Not configured</red>" : "<white>" + (primaryUrl.length() > 30 ? primaryUrl.substring(0, 30) + "..." : primaryUrl) + "</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>To update: <gray>Use </gray><aqua>/vsa discord seturl <URL></aqua></yellow>"
                )
        ));
        slotActions.put(40, "INFO_URL");

        // ── Slot 42: Events Webhook URL ──
        String eventsUrl = mgr.getEventsWebhookUrl();
        inventory.setItem(42, createItem(
                Material.PAPER,
                "<aqua><b>📑 Events Webhook URL (Optional)</b></aqua>",
                Arrays.asList(
                        "<gray>Separate channel for server logs & player events.</gray>",
                        "",
                        " <gray>• URL: " + (eventsUrl.isEmpty() ? "<gray>None (Using Primary Webhook)</gray>" : "<white>" + (eventsUrl.length() > 30 ? eventsUrl.substring(0, 30) + "..." : eventsUrl) + "</white>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>To update: <gray>Use </gray><aqua>/vsa discord seteventsurl <URL></aqua></yellow>"
                )
        ));
        slotActions.put(42, "INFO_EVENTS_URL");

        // ── Slot 44: Embed ISO-8601 Timestamps ──
        boolean timestampOn = mgr.isEmbedIncludeTimestamp();
        inventory.setItem(44, createItem(
                timestampOn ? ItemUtil.resolveMaterial("CLOCK", "WATCH") : Material.COMPASS,
                timestampOn ? "<yellow><b>⏱️ Embed Timestamps: ON</b></yellow>" : "<red><b>⏱️ Embed Timestamps: OFF</b></red>",
                Arrays.asList(
                        "<gray>Appends real-time UTC ISO-8601 timestamps</gray>",
                        "<gray>to every Discord embed and event card.</gray>",
                        "",
                        " <gray>• State: " + (timestampOn ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>",
                        "",
                        "<dark_gray>──────────────────────────────</dark_gray>",
                        "<yellow>▶ Click to toggle Embed Timestamps</yellow>"
                )
        ));
        slotActions.put(44, "TOGGLE_TIMESTAMP");

        // ── Slot 49: Back Button ──
        if (returnToAdmin) {
            inventory.setItem(49, createItem(
                    Material.ARROW,
                    "<yellow><b>⬅ Back to Admin Dashboard</b></yellow>",
                    Collections.singletonList("<gray>Return to the enterprise admin panel.</gray>")
            ));
        } else {
            inventory.setItem(49, createItem(
                    Material.ARROW,
                    "<yellow><b>⬅ Back to Setup Wizard</b></yellow>",
                    Collections.singletonList("<gray>Return to the main configuration dashboard.</gray>")
            ));
        }
        slotActions.put(49, "BACK_NAV");
    }

    public void handleClick(int slot) {
        String action = slotActions.get(slot);
        if (action == null) return;

        DiscordWebhookManager mgr = plugin.getDiscordWebhookManager();
        if (mgr == null) return;

        switch (action) {
            case "TOGGLE_MASTER":
                boolean newMaster = mgr.toggleFeature("master");
                sendFeedback("Master Webhook", newMaster);
                break;
            case "TOGGLE_CHAT":
                boolean newChat = mgr.toggleFeature("chat");
                sendFeedback("Chat Mirroring", newChat);
                break;
            case "TOGGLE_STICKERS":
                boolean newStickers = mgr.toggleFeature("stickers");
                sendFeedback("Sticker Embeds", newStickers);
                break;
            case "TOGGLE_EMOJIS":
                boolean newEmojis = mgr.toggleFeature("emojis");
                sendFeedback("Emoji Conversion", newEmojis);
                break;
            case "TOGGLE_JOIN":
                boolean newJoin = mgr.toggleFeature("join");
                sendFeedback("Join Notifications", newJoin);
                break;
            case "TOGGLE_QUIT":
                boolean newQuit = mgr.toggleFeature("quit");
                sendFeedback("Quit Notifications", newQuit);
                break;
            case "TOGGLE_DEATH":
                boolean newDeath = mgr.toggleFeature("death");
                sendFeedback("Death Notifications", newDeath);
                break;
            case "TOGGLE_ADVANCEMENT":
                boolean newAdv = mgr.toggleFeature("advancement");
                sendFeedback("Advancement Notifications", newAdv);
                break;
            case "TOGGLE_LIFECYCLE":
                boolean newLife = mgr.toggleFeature("lifecycle");
                sendFeedback("Server Lifecycle Alerts", newLife);
                break;
            case "TOGGLE_MENTIONS":
                boolean newMentions = mgr.toggleFeature("mentions");
                sendFeedback("Mention Spam Protection", newMentions);
                break;
            case "TOGGLE_EMBEDS":
                boolean newEmbeds = mgr.toggleFeature("embeds");
                sendFeedback("Embeds Style", newEmbeds);
                break;
            case "TOGGLE_LINKS":
                boolean newLinks = mgr.toggleFeature("links");
                sendFeedback("Web Link Filter", newLinks);
                break;
            case "TOGGLE_PREFIX":
                boolean newPrefix = mgr.toggleFeature("prefix");
                sendFeedback("Player Rank Prefix", newPrefix);
                break;
            case "TOGGLE_TIMESTAMP":
                boolean newTimestamp = mgr.toggleFeature("timestamp");
                sendFeedback("Embed Timestamps", newTimestamp);
                break;
            case "CYCLE_AVATAR":
                mgr.cycleAvatarProvider();
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Avatar Provider set to: <yellow><b>" + mgr.getAvatarProvider() + "</b></yellow></green>"));
                break;
            case "CYCLE_MODE":
                mgr.cycleMode();
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Discord Forwarding Mode set to: <yellow><b>" + mgr.getMode() + "</b></yellow></green>"));
                break;
            case "TEST_PING":
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Testing Discord Webhook connection...</yellow>"));
                mgr.testWebhook(player).thenAccept(res -> {
                    com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + res));
                        SoundUtil.playExpPickup(player, 1.2f);
                    });
                });
                break;
            case "INFO_URL":
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>To set primary URL: <white>/vsa discord seturl <URL></white></yellow>"));
                break;
            case "INFO_EVENTS_URL":
                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>To set events URL: <white>/vsa discord seteventsurl <URL></white></yellow>"));
                break;
            case "BACK_NAV":
            case "BACK_SETUP":
                if (returnToAdmin) {
                    new AdminMenu(plugin, player).open();
                } else {
                    new SetupWizardMenu(plugin, player).open();
                }
                return;
        }

        SoundUtil.playButtonClick(player);

        renderControls();
    }

    private void sendFeedback(String feature, boolean status) {
        String msg = status
                ? "<green><b>✔</b> " + feature + " is now <yellow>ENABLED</yellow>!</green>"
                : "<red><b>✖</b> " + feature + " is now <yellow>DISABLED</yellow>!</red>";
        player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + msg));
    }

    private ItemStack createItem(Material material, String name, List<String> lore) {
        return com.veba.sticker.util.ItemUtil.createCachedItem(material, name, lore);
    }

    private ItemStack createItem(Material material, String name) {
        return createItem(material, name, null);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
