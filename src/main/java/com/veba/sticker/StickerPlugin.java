package com.veba.sticker;

import com.veba.sticker.command.StickerAdminCommand;
import com.veba.sticker.command.StickerCommand;
import com.veba.sticker.hook.GeyserHook;
import com.veba.sticker.listener.ChatListener;
import com.veba.sticker.listener.InventoryClickListener;
import com.veba.sticker.listener.ResourcePackListener;
import com.veba.sticker.manager.*;
import com.veba.sticker.util.ServerVersion;
import com.veba.sticker.util.UpdateChecker;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class StickerPlugin extends JavaPlugin {

    private static StickerPlugin instance;

    // bStats plugin ID (https://bstats.org/plugin/bukkit/VebaStickers/34438)
    private static final int BSTATS_PLUGIN_ID = 34438;

    private ConfigManager configManager;
    private LanguageManager languageManager;
    private PermissionManager permissionManager;
    private CooldownManager cooldownManager;
    private StickerManager stickerManager;
    private PlayerDataManager playerDataManager;
    private DynamicPackManager dynamicPackManager;
    private BedrockPackManager bedrockPackManager;
    private PackImportManager packImportManager;
    private ResourcePackManager resourcePackManager;
    private EconomyManager economyManager;
    private FloatingStickerManager floatingStickerManager;
    private com.veba.sticker.manager.SearchPromptManager searchPromptManager;
    private com.veba.sticker.listener.QuickAccessListener quickAccessListener;
    private GeyserHook geyserHook;
    private ChatListener chatListener;
    private UpdateChecker updateChecker;
    private com.veba.sticker.discord.DiscordWebhookManager discordWebhookManager;
    private com.veba.sticker.manager.SetupManager setupManager;

    @Override
    public void onEnable() {
        instance = this;

        // 0. Auto-Detect Server Platform & Minecraft Version (1.12.x to 1.21.x+)
        ServerVersion.init();
        getLogger().info("=================================================");
        getLogger().info(" VebaStickers - Universal Multi-Version Engine");
        getLogger().info(" Detected Platform : " + ServerVersion.getPlatform());
        getLogger().info(" Minecraft Version : " + ServerVersion.getFullVersion() + " (Tier: " + ServerVersion.getTier() + ")");
        getLogger().info(" Modern Materials  : " + (ServerVersion.supportsModernMaterials() ? "Enabled (1.13+)" : "Legacy Durabilities (1.12.x)"));
        getLogger().info(" CustomModelData   : " + (ServerVersion.supportsCustomModelData() ? "Enabled (1.14+)" : "OptiFine CIT Fallback (1.12-1.13)"));
        getLogger().info(" Hex Color Support : " + (ServerVersion.supportsHexColors() ? "Enabled (1.16+)" : "Downsampled to 16 Colors"));
        getLogger().info(" Display Pipeline  : " + (ServerVersion.supportsTextDisplay() ? "Modern TextDisplay (1.19.4+)" : "Invisible ArmorStand"));
        getLogger().info("=================================================");

        // 1. Load Core Managers & Hooks
        this.playerDataManager = new PlayerDataManager(this);
        this.languageManager = new LanguageManager(this);
        this.languageManager.load();
        this.configManager = new ConfigManager(this);
        this.permissionManager = new PermissionManager(this);
        for (org.bukkit.entity.Player p : getServer().getOnlinePlayers()) {
            this.permissionManager.applyPermissions(p);
        }
        this.cooldownManager = new CooldownManager(this);
        this.stickerManager = new StickerManager(this);
        this.economyManager = new EconomyManager(this);
        this.floatingStickerManager = new FloatingStickerManager(this);
        this.searchPromptManager = new com.veba.sticker.manager.SearchPromptManager(this);
        this.packImportManager = new PackImportManager(this);
        this.dynamicPackManager = new DynamicPackManager(this);
        this.bedrockPackManager = new BedrockPackManager(this);
        this.setupManager = new com.veba.sticker.manager.SetupManager(this);

        // Auto generate 3x3 models, pack sync and Bedrock mcpack
        this.dynamicPackManager.generateAndSyncPack();
        this.bedrockPackManager.exportBedrockPackAsync();

        // 2. Initialize Resource Pack Delivery (HTTP + fallback chain)
        this.resourcePackManager = new ResourcePackManager(this);
        this.resourcePackManager.initDelivery();

        this.geyserHook = new GeyserHook(this);

        // 3. Register Listeners safely (Paper vs Pure Spigot)
        final boolean isPaper = ServerVersion.isPaper();

        if (isPaper) {
            this.chatListener = new ChatListener(this);
            getServer().getPluginManager().registerEvents(this.chatListener, this);
            getLogger().info("[ChatEngine] Paper AsyncChatEvent engine active.");
        } else {
            getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.SpigotChatListener(this), this);
            getLogger().info("[ChatEngine] Spigot AsyncPlayerChatEvent legacy engine active.");
        }

        this.quickAccessListener = new com.veba.sticker.listener.QuickAccessListener(this);
        getServer().getPluginManager().registerEvents(new InventoryClickListener(this), this);
        getServer().getPluginManager().registerEvents(new ResourcePackListener(this), this);
        getServer().getPluginManager().registerEvents(this.quickAccessListener, this);

        // Universal In-Game Integrations (Signs, Anvils, Books, Commands)
        getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.SignEmojiListener(this), this);
        getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.AnvilEmojiListener(this), this);
        getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.BookEmojiListener(this), this);
        getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.CommandEmojiListener(this), this);

        // Hook PlaceholderAPI (registers both %vebastickers_...% and shorthand %veba_...%)
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new com.veba.sticker.hook.StickerExpansion(this, "vebastickers").register();
            new com.veba.sticker.hook.StickerExpansion(this, "veba").register();
            getLogger().info("[Hook] PlaceholderAPI integrated (vebastickers & veba)!");
        }

        // Native Asynchronous Discord Webhook Mirror Engine (Player 3D heads, sticker embeds, chat mirror)
        this.discordWebhookManager = new com.veba.sticker.discord.DiscordWebhookManager(this);
        getServer().getPluginManager().registerEvents(new com.veba.sticker.listener.DiscordEventListener(this), this);

        // 4. Register Commands
        PluginCommand emojiCmd = getCommand("emoji");
        if (emojiCmd != null) {
            com.veba.sticker.command.EmojiCommand cmd = new com.veba.sticker.command.EmojiCommand(this);
            emojiCmd.setExecutor(cmd);
            emojiCmd.setTabCompleter(cmd);
        }

        PluginCommand stickerCmd = getCommand("sticker");
        if (stickerCmd != null) {
            StickerCommand cmd = new StickerCommand(this);
            stickerCmd.setExecutor(cmd);
            stickerCmd.setTabCompleter(cmd);
        }

        PluginCommand sbookCmd = getCommand("sbook");
        if (sbookCmd != null) {
            sbookCmd.setExecutor((sender, command, label, args) -> {
                if (sender instanceof org.bukkit.entity.Player) {
                    new com.veba.sticker.gui.StickerBookMenu(this, (org.bukkit.entity.Player) sender).open();
                } else {
                    sender.sendMessage("§cThis command is only for players!");
                }
                return true;
            });
        }

        PluginCommand adminCmd = getCommand("stickeradmin");
        if (adminCmd != null) {
            StickerAdminCommand cmd = new StickerAdminCommand(this);
            adminCmd.setExecutor(cmd);
            adminCmd.setTabCompleter(cmd);
        }

        // 5. bStats Metrics
        if (getConfig().getBoolean("metrics.enabled", true)) {
            try {
                Metrics metrics = new Metrics(this, BSTATS_PLUGIN_ID);
                metrics.addCustomChart(new SingleLineChart("total_stickers",
                        () -> stickerManager.getAllStickers().size()));
                metrics.addCustomChart(new SimplePie("delivery_method",
                        () -> resourcePackManager.getDeliveryMethodDisplay()));
                metrics.addCustomChart(new SimplePie("chat_engine",
                        () -> isPaper ? "Paper" : "Spigot"));
                metrics.addCustomChart(new SimplePie("economy_enabled",
                        () -> economyManager.isEnabled() ? "Enabled" : "Disabled"));
            } catch (Throwable t) {
                getLogger().fine("[Metrics] bStats initialization skipped: " + t.getMessage());
            }
        }

        // 6. Update Checker (async, non-blocking)
        this.updateChecker = new UpdateChecker(this);
        this.updateChecker.checkAsync();

        if (discordWebhookManager != null) {
            discordWebhookManager.sendServerLifecycleMessage(true);
        }

        getLogger().info("=========================================");
        getLogger().info("  VebaStickers v" + getDescription().getVersion() + " successfully enabled!");
        getLogger().info("  Pack Delivery: " + resourcePackManager.getDeliveryMethodDisplay());
        getLogger().info("  Developer: Veba");
        getLogger().info("=========================================");
    }

    @Override
    public void onDisable() {
        if (discordWebhookManager != null) {
            discordWebhookManager.sendServerLifecycleMessage(false);
        }
        if (floatingStickerManager != null) {
            floatingStickerManager.cleanupAll();
        }
        if (resourcePackManager != null) {
            resourcePackManager.shutdown();
        }
        if (playerDataManager != null) {
            playerDataManager.flushAllDirtySync();
            playerDataManager.saveGlobalStats();
        }
        if (searchPromptManager != null) {
            searchPromptManager.cleanup();
        }
        if (discordWebhookManager != null) {
            discordWebhookManager.shutdown();
        }
        if (permissionManager != null) {
            permissionManager.clearAllAttachments();
        }
        com.veba.sticker.util.ItemUtil.clearCaches();
        com.veba.sticker.util.ColorUtil.clearCaches();
        getLogger().info("VebaStickers disabled.");
    }

    public static StickerPlugin getInstance() {
        return instance;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public FloatingStickerManager getFloatingStickerManager() {
        return floatingStickerManager;
    }

    public com.veba.sticker.manager.SearchPromptManager getSearchPromptManager() {
        return searchPromptManager;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public PermissionManager getPermissionManager() {
        return permissionManager;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public StickerManager getStickerManager() {
        return stickerManager;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public DynamicPackManager getDynamicPackManager() {
        return dynamicPackManager;
    }

    public ResourcePackManager getResourcePackManager() {
        return resourcePackManager;
    }

    public BedrockPackManager getBedrockPackManager() {
        return bedrockPackManager;
    }

    public PackImportManager getPackImportManager() {
        return packImportManager;
    }

    public GeyserHook getGeyserHook() {
        return geyserHook;
    }

    public LanguageManager getLanguageManager() {
        return languageManager;
    }

    public UpdateChecker getUpdateChecker() {
        return updateChecker;
    }

    public void reloadAll() {
        com.veba.sticker.util.ItemUtil.clearCaches();
        com.veba.sticker.util.ColorUtil.clearCaches();
        if (languageManager != null) languageManager.reload();
        if (configManager != null) configManager.loadConfigurations();
        if (stickerManager != null) stickerManager.loadStickers();
        if (dynamicPackManager != null) dynamicPackManager.generateAndSyncPack();
        if (resourcePackManager != null) {
            resourcePackManager.updateCachedSha1();
            // Reinitialize delivery manager (might switch methods after config change)
            if (resourcePackManager.getDeliveryManager() != null) {
                resourcePackManager.getDeliveryManager().reinitialize();
            }
        }
        if (bedrockPackManager != null) bedrockPackManager.exportBedrockPackAsync();
        if (discordWebhookManager != null) discordWebhookManager.reloadConfig();
        if (setupManager != null) setupManager.loadState();
    }

    public com.veba.sticker.manager.SetupManager getSetupManager() {
        return setupManager;
    }

    public com.veba.sticker.discord.DiscordWebhookManager getDiscordWebhookManager() {
        return discordWebhookManager;
    }

    public ChatListener getChatListener() {
        return chatListener;
    }

    public com.veba.sticker.listener.QuickAccessListener getQuickAccessListener() {
        return quickAccessListener;
    }

    public boolean isSoundEnabled(java.util.UUID uuid) {
        return playerDataManager != null && playerDataManager.isSoundEnabled(uuid);
    }

    public boolean toggleSound(java.util.UUID uuid) {
        return playerDataManager != null ? playerDataManager.toggleSound(uuid) : true;
    }
}
