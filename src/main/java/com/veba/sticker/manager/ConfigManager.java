package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConfigManager {

    private final StickerPlugin plugin;
    private FileConfiguration messagesConfig;
    private File messagesFile;

    // Cached config values
    private String prefix;
    private int maxStickersPerMessage;
    private double cooldownSeconds;
    private boolean inlineStickersEnabled;
    private boolean tabCompletionEnabled;
    private boolean hoverTooltipEnabled;
    private String clickAction;
    private boolean autoReplacementsEnabled;
    private final Map<String, String> autoReplacements = new HashMap<>();
    private volatile ReplacementEntry[] allReplacements = new ReplacementEntry[0];
    private volatile ReplacementEntry[] nonColonReplacements = new ReplacementEntry[0];
    private volatile boolean hasNonColonReplacements = false;

    public static final class ReplacementEntry {
        private final String trigger;
        private final String target;
        private final boolean containsColon;

        public ReplacementEntry(String trigger, String target) {
            this.trigger = trigger;
            this.target = target;
            this.containsColon = trigger.indexOf(':') != -1;
        }

        public String getTrigger() {
            return trigger;
        }

        public String getTarget() {
            return target;
        }

        public boolean containsColon() {
            return containsColon;
        }
    }

    // Sound
    private boolean soundEnabled;
    private String soundName;
    private float soundVolume;
    private float soundPitch;

    // Embedded HTTP Server
    private boolean httpServerEnabled;
    private int httpServerPort;
    private String httpServerHost;

    // Resource pack
    private boolean packSendOnJoin;
    private String packUrl;
    private String packSha1;
    private String packPrompt;
    private boolean packForce;

    // GUI
    private String guiTitle;
    private int guiSize;
    private boolean guiShowLocked;
    private String guiLockedItemMaterial;

    // Shortcuts
    private boolean shortcutsEnabled;
    private boolean shortcutsJavaDoubleF;
    private boolean shortcutsJavaShiftF;
    private boolean shortcutsBedrockEmote;

    public ConfigManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        loadConfigurations();
    }

    public void loadConfigurations() {
        // Save default config.yml & messages.yml & stickers.yml if not existing
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();

        // Load optional legacy messages.yml only if already present; otherwise load JAR defaults in-memory
        // so LanguageManager remains the canonical owner of disk languages/*.yml files.
        messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        InputStream defaultMessagesStream = plugin.getResource("messages.yml");
        if (messagesFile.exists()) {
            messagesConfig = YamlConfiguration.loadConfiguration(messagesFile);
            if (defaultMessagesStream != null) {
                YamlConfiguration defaultMessages = YamlConfiguration.loadConfiguration(new InputStreamReader(defaultMessagesStream, StandardCharsets.UTF_8));
                messagesConfig.setDefaults(defaultMessages);
            }
        } else if (defaultMessagesStream != null) {
            messagesConfig = YamlConfiguration.loadConfiguration(new InputStreamReader(defaultMessagesStream, StandardCharsets.UTF_8));
        } else {
            messagesConfig = new YamlConfiguration();
        }

        // Cache config values
        this.prefix = config.getString("prefix", "<gradient:#FF5555:#FFAA00><b>[VebaSticker]</b></gradient> <gray>»</gray> ");
        this.maxStickersPerMessage = config.getInt("settings.max-stickers-per-message", 3);
        this.cooldownSeconds = config.getDouble("settings.cooldown-seconds", 3.0);
        this.inlineStickersEnabled = config.getBoolean("settings.inline-stickers-enabled", true);
        this.tabCompletionEnabled = config.getBoolean("settings.tab-completion-enabled", true);
        this.hoverTooltipEnabled = config.getBoolean("settings.hover-tooltip-enabled", true);
        this.clickAction = config.getString("settings.click-action", "SUGGEST_COMMAND");

        this.autoReplacementsEnabled = config.getBoolean("auto-replacements.enabled", true);
        this.autoReplacements.clear();
        org.bukkit.configuration.ConfigurationSection sec = config.getConfigurationSection("auto-replacements.map");
        List<ReplacementEntry> allList = new ArrayList<>();
        List<ReplacementEntry> nonColonList = new ArrayList<>();
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                String target = sec.getString(key);
                if (target != null) {
                    this.autoReplacements.put(key, target);
                    ReplacementEntry entry = new ReplacementEntry(key, target);
                    allList.add(entry);
                    if (!entry.containsColon()) {
                        nonColonList.add(entry);
                    }
                }
            }
        }
        this.allReplacements = allList.toArray(new ReplacementEntry[0]);
        this.nonColonReplacements = nonColonList.toArray(new ReplacementEntry[0]);
        this.hasNonColonReplacements = !nonColonList.isEmpty();

        this.soundEnabled = config.getBoolean("sound.enabled", true);
        this.soundName = config.getString("sound.name", "block.note_block.chime");
        this.soundVolume = (float) config.getDouble("sound.volume", 1.0);
        this.soundPitch = (float) config.getDouble("sound.pitch", 1.6);

        // Embedded HTTP Server
        this.httpServerEnabled = config.getBoolean("http-server.enabled", true);
        this.httpServerPort = config.getInt("http-server.port", 8085);
        this.httpServerHost = config.getString("http-server.host", "auto");

        // Resource pack
        this.packSendOnJoin = config.getBoolean("resource-pack.send-on-join", true);
        this.packUrl = config.getString("resource-pack.url", "");
        this.packSha1 = config.getString("resource-pack.sha1-hash", "");
        this.packPrompt = config.getString("resource-pack.prompt-message", "<gradient:#FF8C00:#FFD700><b>✦ Veba Sticker Pack ✦</b></gradient><newline><gray>Please accept the resource pack to see HD chat stickers!</gray>");
        this.packForce = config.getBoolean("resource-pack.force-pack", false);

        this.guiTitle = config.getString("gui.title", "<gradient:#FF8C00:#FFD700><b>✦ Sticker Collection ✦</b></gradient>");
        this.guiSize = config.getInt("gui.size", 54);
        this.guiShowLocked = config.getBoolean("gui.show-locked-stickers", true);
        this.guiLockedItemMaterial = config.getString("gui.locked-item-material", "GRAY_DYE");

        this.shortcutsEnabled = config.getBoolean("shortcuts.enabled", true);
        this.shortcutsJavaDoubleF = config.getBoolean("shortcuts.java-double-f", true);
        this.shortcutsJavaShiftF = config.getBoolean("shortcuts.java-shift-f", true);
        this.shortcutsBedrockEmote = config.getBoolean("shortcuts.bedrock-emote-button", true);
    }

    /**
     * Retrieves a formatted Component message with prefix and placeholders replaced.
     */
    @NotNull
    public Component getMessage(@NotNull String path, @NotNull Map<String, String> placeholders) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getMessage(null, path, placeholders);
        }
        String msg = messagesConfig != null ? messagesConfig.getString(path, path) : path;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            msg = msg.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return ColorUtil.parse(prefix + msg);
    }

    @NotNull
    public Component getMessage(@NotNull org.bukkit.command.CommandSender sender, @NotNull String path, @NotNull Map<String, String> placeholders) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getMessage(sender, path, placeholders);
        }
        return getMessage(path, placeholders);
    }

    @NotNull
    public Component getMessage(@NotNull org.bukkit.command.CommandSender sender, @NotNull String path) {
        return getMessage(sender, path, new HashMap<>());
    }

    @NotNull
    public Component getMessage(@NotNull String path) {
        return getMessage(path, new HashMap<>());
    }

    @NotNull
    public Component getRawMessage(@NotNull String path, @NotNull Map<String, String> placeholders) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getMessageWithoutPrefix(null, path, placeholders);
        }
        String msg = messagesConfig != null ? messagesConfig.getString(path, "") : "";
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            msg = msg.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return ColorUtil.parse(msg);
    }

    @NotNull
    public Component getRawMessage(@NotNull org.bukkit.command.CommandSender sender, @NotNull String path, @NotNull Map<String, String> placeholders) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getMessageWithoutPrefix(sender, path, placeholders);
        }
        return getRawMessage(path, placeholders);
    }

    @NotNull
    public Component getRawMessage(@NotNull String path) {
        return getRawMessage(path, new HashMap<>());
    }

    public String getPrefix() {
        return prefix;
    }

    public int getMaxStickersPerMessage() {
        return maxStickersPerMessage;
    }

    public double getCooldownSeconds() {
        return cooldownSeconds;
    }

    public boolean isInlineStickersEnabled() {
        return inlineStickersEnabled;
    }

    public boolean isTabCompletionEnabled() {
        return tabCompletionEnabled;
    }

    public boolean isHoverTooltipEnabled() {
        return hoverTooltipEnabled;
    }

    public String getClickAction() {
        return clickAction;
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public String getSoundName() {
        return soundName;
    }

    public float getSoundVolume() {
        return soundVolume;
    }

    public float getSoundPitch() {
        return soundPitch;
    }

    public boolean isHttpServerEnabled() {
        return httpServerEnabled;
    }

    public int getHttpServerPort() {
        return httpServerPort;
    }

    public String getHttpServerHost() {
        return httpServerHost;
    }

    public boolean isPackSendOnJoin() {
        return packSendOnJoin;
    }

    public String getPackUrl() {
        return packUrl;
    }

    public String getPackSha1() {
        return packSha1;
    }

    public String getPackPrompt() {
        return packPrompt;
    }

    public boolean isPackForce() {
        return packForce;
    }

    public String getGuiTitle() {
        return guiTitle;
    }

    public int getGuiSize() {
        return guiSize;
    }

    public boolean isGuiShowLocked() {
        return guiShowLocked;
    }

    public String getGuiLockedItemMaterial() {
        return guiLockedItemMaterial;
    }

    public FileConfiguration getMessagesConfig() {
        return messagesConfig;
    }

    public boolean isAutoReplacementsEnabled() {
        return autoReplacementsEnabled;
    }

    public Map<String, String> getAutoReplacements() {
        return autoReplacements;
    }

    public boolean hasNonColonAutoReplacementTrigger(@Nullable String text) {
        if (!autoReplacementsEnabled || !hasNonColonReplacements || text == null || text.isEmpty()) {
            return false;
        }
        ReplacementEntry[] entries = this.nonColonReplacements;
        for (int i = 0; i < entries.length; i++) {
            if (text.contains(entries[i].trigger)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasAnyAutoReplacementTrigger(@Nullable String text) {
        if (!autoReplacementsEnabled || text == null || text.isEmpty()) {
            return false;
        }
        ReplacementEntry[] entries = this.allReplacements;
        for (int i = 0; i < entries.length; i++) {
            if (text.contains(entries[i].trigger)) {
                return true;
            }
        }
        return false;
    }

    @NotNull
    public String applyAutoReplacements(@Nullable String text) {
        if (!autoReplacementsEnabled || text == null || text.isEmpty()) {
            return text != null ? text : "";
        }
        ReplacementEntry[] entries = this.allReplacements;
        if (entries.length == 0) return text;

        for (int i = 0; i < entries.length; i++) {
            ReplacementEntry entry = entries[i];
            if (text.contains(entry.trigger)) {
                text = text.replace(entry.trigger, entry.target);
            }
        }
        return text;
    }

    public boolean isShortcutsEnabled() {
        return shortcutsEnabled;
    }

    public boolean isShortcutsJavaDoubleF() {
        return shortcutsJavaDoubleF;
    }

    public boolean isShortcutsJavaShiftF() {
        return shortcutsJavaShiftF;
    }

    public boolean isShortcutsBedrockEmote() {
        return shortcutsBedrockEmote;
    }

    public void setCooldownSeconds(double seconds) {
        this.cooldownSeconds = seconds;
        plugin.getConfig().set("settings.cooldown-seconds", seconds);
        plugin.saveConfig();
    }

    public void toggleSound() {
        this.soundEnabled = !this.soundEnabled;
        plugin.getConfig().set("sound.enabled", this.soundEnabled);
        plugin.saveConfig();
    }

    public void toggleHttpServer() {
        this.httpServerEnabled = !this.httpServerEnabled;
        plugin.getConfig().set("http-server.enabled", this.httpServerEnabled);
        plugin.saveConfig();
    }

    public void toggleInlineStickers() {
        this.inlineStickersEnabled = !this.inlineStickersEnabled;
        plugin.getConfig().set("settings.inline-stickers-enabled", this.inlineStickersEnabled);
        plugin.saveConfig();
    }

    public void toggleHoverTooltip() {
        this.hoverTooltipEnabled = !this.hoverTooltipEnabled;
        plugin.getConfig().set("settings.hover-tooltip-enabled", this.hoverTooltipEnabled);
        plugin.saveConfig();
    }

    public void togglePackSendOnJoin() {
        this.packSendOnJoin = !this.packSendOnJoin;
        plugin.getConfig().set("resource-pack.send-on-join", this.packSendOnJoin);
        plugin.saveConfig();
    }

    public void toggleGuiShowLocked() {
        this.guiShowLocked = !this.guiShowLocked;
        plugin.getConfig().set("gui.show-locked-stickers", this.guiShowLocked);
        plugin.saveConfig();
    }

    public void toggleTabCompletion() {
        this.tabCompletionEnabled = !this.tabCompletionEnabled;
        plugin.getConfig().set("settings.tab-completion-enabled", this.tabCompletionEnabled);
        plugin.saveConfig();
        if (plugin.getStickerManager() != null) {
            plugin.getStickerManager().updateAllPlayersChatCompletions();
        }
    }
}
