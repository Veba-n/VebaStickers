package com.veba.sticker.discord;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enterprise Asynchronous Discord Webhook Engine.
 * Features:
 * - Real 3D player head avatars (MC-Heads, Cravatar, Minotar).
 * - Automatic chat mirroring without bots or DiscordSRV.
 * - Sticker HD image embeds and attachments.
 * - Rate-limit guard with asynchronous background queue (0% TPS impact).
 */
public class DiscordWebhookManager {

    private final StickerPlugin plugin;
    private final BlockingQueue<DiscordWebhookPayload> queue = new LinkedBlockingQueue<>(500);
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "VebaStickers-DiscordWebhook-Worker");
        t.setDaemon(true);
        return t;
    });

    // Master & Routing
    private boolean enabled;
    private String webhookUrl;
    private String eventsWebhookUrl;
    private String botName;
    private String botAvatarUrl;
    private String avatarProvider; // MC_HEADS, CRAVATAR, MINOTAR, VISAGE, CUSTOM
    private String avatarUrlTemplate;
    private String mode; // ALL_CHAT, STICKERS_AND_EMOJIS, STICKERS_ONLY

    // Performance & Network
    private int rateLimitDelayMs;
    private int queueCapacity;
    private int connectTimeoutMs;
    private int readTimeoutMs;
    private String userAgent;

    // Embed Global Styling
    private boolean embedIncludeTimestamp;
    private String embedFooterText;
    private String embedFooterIconUrl;

    // Chat Settings
    private boolean chatEnabled;
    private boolean chatFilterMentions;
    private String chatMentionReplacement;
    private boolean chatFilterRoleMentions;
    private String chatRoleMentionReplacement;
    private boolean chatFilterUserMentions;
    private String chatUserMentionReplacement;
    private int playerMaxMessagesWindow;
    private int playerRateLimitWindowSeconds;
    private final Map<UUID, List<Long>> playerMessageTimestamps = new ConcurrentHashMap<>();
    private boolean chatFilterInvites;
    private String chatDiscordInviteReplacement;
    private boolean chatFilterWebLinks;
    private String chatWebLinkReplacement;
    private boolean chatIncludePrefix;
    private String chatUsernameFormat;
    private String chatMessageFormat;

    // Stickers & Emojis Settings
    private boolean stickersEnabled;
    private boolean stickersSendEmbed;
    private int stickersEmbedColor;
    private String stickersEmbedTitle;
    private boolean stickersShowPlayerAuthor;
    private String stickersEmbedFooter;
    private boolean emojisEnabled;

    // Events Settings
    private boolean joinEnabled;
    private boolean joinUseEmbed;
    private int joinColor;
    private String joinEmbedTitle;
    private String joinEmbedDesc;
    private boolean joinShowAvatar;
    private String joinFormat;

    private boolean quitEnabled;
    private boolean quitUseEmbed;
    private int quitColor;
    private String quitEmbedTitle;
    private String quitEmbedDesc;
    private boolean quitShowAvatar;
    private String quitFormat;

    private boolean deathEnabled;
    private boolean deathUseEmbed;
    private int deathColor;
    private String deathEmbedTitle;
    private String deathEmbedDesc;
    private boolean deathShowAvatar;
    private String deathFormat;

    private boolean advancementEnabled;
    private boolean advancementUseEmbed;
    private int advancementColor;
    private String advancementEmbedTitle;
    private String advancementEmbedDesc;
    private String advancementEmbedFooter;
    private boolean advancementShowAvatar;
    private String advancementFormat;
    private boolean advancementFilterRecipes;

    private boolean lifecycleEnabled;
    private boolean lifecycleUseEmbed;
    private String lifecycleStartTitle;
    private String lifecycleStopTitle;
    private int lifecycleColorStart;
    private int lifecycleColorStop;
    private String lifecycleStartMsg;
    private String lifecycleStopMsg;

    private volatile Map<String, String> customEmojiMap = new ConcurrentHashMap<>();

    private static final Pattern DISCORD_INVITE_PATTERN = Pattern.compile("(https?://)?(www\\.)?(discord\\.(gg|io|me|li)|discordapp\\.com/invite|discord\\.com/invite)/[a-zA-Z0-9]+");
    private static final Pattern WEB_LINK_PATTERN = Pattern.compile("https?://[\\w.-]+(?:\\.[a-zA-Z]{2,})(?:/[^\\s]*)?");
    private static final Pattern ROLE_MENTION_PATTERN = Pattern.compile("<@&[0-9]+>");
    private static final Pattern USER_MENTION_PATTERN = Pattern.compile("<@!?[0-9]+>");
    private static final Pattern CHANNEL_MENTION_PATTERN = Pattern.compile("<#[0-9]+>");
    private static final Pattern EVERYONE_HERE_PATTERN = Pattern.compile("(?i)@(everyone|here)");

    static {
        try {
            System.setProperty("http.keepAlive", "true");
            System.setProperty("http.maxConnections", "20");
        } catch (Throwable ignored) {}
    }

    public DiscordWebhookManager(StickerPlugin plugin) {
        this.plugin = plugin;
        reloadConfig();
        startQueueWorker();
    }

    public void reloadConfig() {
        this.enabled = plugin.getConfig().getBoolean("discord.webhook.enabled", false);
        this.webhookUrl = plugin.getConfig().getString("discord.webhook.url", "").trim();
        this.eventsWebhookUrl = plugin.getConfig().getString("discord.webhook.events-url", "").trim();
        this.botName = plugin.getConfig().getString("discord.webhook.bot-name", "Server Notification");
        this.botAvatarUrl = plugin.getConfig().getString("discord.webhook.bot-avatar-url", "").trim();
        this.avatarProvider = plugin.getConfig().getString("discord.webhook.avatar-provider", "MC_HEADS").toUpperCase();
        this.avatarUrlTemplate = plugin.getConfig().getString("discord.webhook.avatar-url", "https://mc-heads.net/avatar/{uuid}/128.png");
        this.mode = plugin.getConfig().getString("discord.webhook.mode", "ALL_CHAT").toUpperCase();

        // Performance & Network
        this.rateLimitDelayMs = plugin.getConfig().getInt("discord.webhook.performance.rate-limit-delay-ms", 250);
        this.queueCapacity = plugin.getConfig().getInt("discord.webhook.performance.queue-capacity", 500);
        this.connectTimeoutMs = plugin.getConfig().getInt("discord.webhook.performance.connect-timeout-ms", 5000);
        this.readTimeoutMs = plugin.getConfig().getInt("discord.webhook.performance.read-timeout-ms", 5000);
        this.userAgent = plugin.getConfig().getString("discord.webhook.performance.user-agent", "VebaStickers-DiscordBridge/2.0");

        // Embed Global Styling
        this.embedIncludeTimestamp = plugin.getConfig().getBoolean("discord.webhook.embeds.include-timestamp", true);
        this.embedFooterText = plugin.getConfig().getString("discord.webhook.embeds.footer-text", "VebaStickers Bridge");
        this.embedFooterIconUrl = plugin.getConfig().getString("discord.webhook.embeds.footer-icon-url", "");

        // Chat
        this.chatEnabled = plugin.getConfig().getBoolean("discord.webhook.chat.enabled", true);
        this.chatIncludePrefix = plugin.getConfig().getBoolean("discord.webhook.chat.include-prefix", false);
        this.chatUsernameFormat = plugin.getConfig().getString("discord.webhook.chat.username-format", "{prefix}{player}");
        this.chatMessageFormat = plugin.getConfig().getString("discord.webhook.chat.message-format", "{message}");
        this.chatFilterMentions = plugin.getConfig().getBoolean("discord.webhook.chat.filter-mentions", true);
        this.chatMentionReplacement = plugin.getConfig().getString("discord.webhook.chat.mention-replacement", "@\u200beveryone");
        this.chatFilterRoleMentions = plugin.getConfig().getBoolean("discord.webhook.chat.filter-role-mentions", true);
        this.chatRoleMentionReplacement = plugin.getConfig().getString("discord.webhook.chat.role-mention-replacement", "[Role Ping Blocked]");
        this.chatFilterUserMentions = plugin.getConfig().getBoolean("discord.webhook.chat.filter-user-mentions", true);
        this.chatUserMentionReplacement = plugin.getConfig().getString("discord.webhook.chat.user-mention-replacement", "[User Ping Blocked]");
        this.playerMaxMessagesWindow = plugin.getConfig().getInt("discord.webhook.chat.max-messages-per-player-window", 5);
        this.playerRateLimitWindowSeconds = plugin.getConfig().getInt("discord.webhook.chat.rate-limit-window-seconds", 5);
        this.chatFilterInvites = plugin.getConfig().getBoolean("discord.webhook.chat.filter-discord-invites", false);
        this.chatDiscordInviteReplacement = plugin.getConfig().getString("discord.webhook.chat.discord-invite-replacement", "[Blocked Invite]");
        this.chatFilterWebLinks = plugin.getConfig().getBoolean("discord.webhook.chat.filter-web-links", false);
        this.chatWebLinkReplacement = plugin.getConfig().getString("discord.webhook.chat.web-link-replacement", "[Link Removed]");

        // Stickers & Emojis
        this.stickersEnabled = plugin.getConfig().getBoolean("discord.webhook.stickers.enabled", true);
        this.stickersSendEmbed = plugin.getConfig().getBoolean("discord.webhook.stickers.send-embed",
                plugin.getConfig().getBoolean("discord.webhook.send-sticker-embeds", true));
        this.stickersEmbedColor = plugin.getConfig().getInt("discord.webhook.stickers.embed-color", 0xFFAA00);
        this.stickersEmbedTitle = plugin.getConfig().getString("discord.webhook.stickers.embed-title", "✦ Sticker: {name} ✦");
        this.stickersShowPlayerAuthor = plugin.getConfig().getBoolean("discord.webhook.stickers.show-player-author", true);
        this.stickersEmbedFooter = plugin.getConfig().getString("discord.webhook.stickers.embed-footer", "Sent in chat by {player}");
        this.emojisEnabled = plugin.getConfig().getBoolean("discord.webhook.emojis.enabled", true);

        // Events: Join (fallback to join-quit-messages if absent)
        boolean legacyJoinQuit = plugin.getConfig().getBoolean("discord.webhook.join-quit-messages", true);
        this.joinEnabled = plugin.getConfig().contains("discord.webhook.events.join.enabled")
                ? plugin.getConfig().getBoolean("discord.webhook.events.join.enabled") : legacyJoinQuit;
        this.joinUseEmbed = plugin.getConfig().getBoolean("discord.webhook.events.join.use-embed", true);
        this.joinColor = plugin.getConfig().getInt("discord.webhook.events.join.embed-color", 0x2ECC71);
        this.joinEmbedTitle = plugin.getConfig().getString("discord.webhook.events.join.embed-title", "🟢 Player Joined");
        this.joinEmbedDesc = plugin.getConfig().getString("discord.webhook.events.join.embed-description", "**{player}** connected to the server. `({online}/{max} online)`");
        this.joinShowAvatar = plugin.getConfig().getBoolean("discord.webhook.events.join.show-avatar", true);
        this.joinFormat = plugin.getConfig().getString("discord.webhook.events.join.format", "🟢 **{player}** joined the server! `({online}/{max})`");

        // Events: Quit
        this.quitEnabled = plugin.getConfig().contains("discord.webhook.events.quit.enabled")
                ? plugin.getConfig().getBoolean("discord.webhook.events.quit.enabled") : legacyJoinQuit;
        this.quitUseEmbed = plugin.getConfig().getBoolean("discord.webhook.events.quit.use-embed", true);
        this.quitColor = plugin.getConfig().getInt("discord.webhook.events.quit.embed-color", 0xE74C3C);
        this.quitEmbedTitle = plugin.getConfig().getString("discord.webhook.events.quit.embed-title", "🔴 Player Left");
        this.quitEmbedDesc = plugin.getConfig().getString("discord.webhook.events.quit.embed-description", "**{player}** disconnected from the server. `({online}/{max} online)`");
        this.quitShowAvatar = plugin.getConfig().getBoolean("discord.webhook.events.quit.show-avatar", true);
        this.quitFormat = plugin.getConfig().getString("discord.webhook.events.quit.format", "🔴 **{player}** left the server. `({online}/{max})`");

        // Events: Death
        boolean legacyDeath = plugin.getConfig().getBoolean("discord.webhook.death-messages", true);
        this.deathEnabled = plugin.getConfig().contains("discord.webhook.events.death.enabled")
                ? plugin.getConfig().getBoolean("discord.webhook.events.death.enabled") : legacyDeath;
        this.deathUseEmbed = plugin.getConfig().getBoolean("discord.webhook.events.death.use-embed", true);
        this.deathColor = plugin.getConfig().getInt("discord.webhook.events.death.embed-color", 0x992D22);
        this.deathEmbedTitle = plugin.getConfig().getString("discord.webhook.events.death.embed-title", "☠️ Player Death");
        this.deathEmbedDesc = plugin.getConfig().getString("discord.webhook.events.death.embed-description", "{death_message}");
        this.deathShowAvatar = plugin.getConfig().getBoolean("discord.webhook.events.death.show-avatar", true);
        this.deathFormat = plugin.getConfig().getString("discord.webhook.events.death.format", "☠️ {death_message}");

        // Events: Advancement
        boolean legacyAdv = plugin.getConfig().getBoolean("discord.webhook.advancement-messages", true);
        this.advancementEnabled = plugin.getConfig().contains("discord.webhook.events.advancement.enabled")
                ? plugin.getConfig().getBoolean("discord.webhook.events.advancement.enabled") : legacyAdv;
        this.advancementUseEmbed = plugin.getConfig().getBoolean("discord.webhook.events.advancement.use-embed", true);
        this.advancementColor = plugin.getConfig().getInt("discord.webhook.events.advancement.embed-color", 0xF1C40F);
        this.advancementEmbedTitle = plugin.getConfig().getString("discord.webhook.events.advancement.embed-title", "🏆 Achievement Unlocked!");
        this.advancementEmbedDesc = plugin.getConfig().getString("discord.webhook.events.advancement.embed-description", "**{player}** has achieved **[{title}]**!");
        this.advancementEmbedFooter = plugin.getConfig().getString("discord.webhook.events.advancement.embed-footer", "{description}");
        this.advancementShowAvatar = plugin.getConfig().getBoolean("discord.webhook.events.advancement.show-avatar", true);
        this.advancementFormat = plugin.getConfig().getString("discord.webhook.events.advancement.format", "🏆 **{player}** earned achievement: **[{title}]**");
        this.advancementFilterRecipes = plugin.getConfig().getBoolean("discord.webhook.events.advancement.filter-recipes", true);

        // Events: Server Lifecycle
        this.lifecycleEnabled = plugin.getConfig().getBoolean("discord.webhook.events.server-lifecycle.enabled", true);
        this.lifecycleUseEmbed = plugin.getConfig().getBoolean("discord.webhook.events.server-lifecycle.use-embed", true);
        this.lifecycleStartTitle = plugin.getConfig().getString("discord.webhook.events.server-lifecycle.start-title", "🟢 Server Online");
        this.lifecycleStopTitle = plugin.getConfig().getString("discord.webhook.events.server-lifecycle.stop-title", "🔴 Server Offline");
        this.lifecycleColorStart = plugin.getConfig().getInt("discord.webhook.events.server-lifecycle.color-start", 0x2ECC71);
        this.lifecycleColorStop = plugin.getConfig().getInt("discord.webhook.events.server-lifecycle.color-stop", 0xE67E22);
        this.lifecycleStartMsg = plugin.getConfig().getString("discord.webhook.events.server-lifecycle.start-message", "🟢 **Server Online** (VebaStickers & Emojis Suite v{version})");
        this.lifecycleStopMsg = plugin.getConfig().getString("discord.webhook.events.server-lifecycle.stop-message", "🔴 **Server Stopped / Offline**");

        // Custom Emojis (atomic swap for concurrent async chat readers)
        Map<String, String> nextEmojiMap = new ConcurrentHashMap<>();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("discord.webhook.custom-emoji-mapping");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                String value = sec.getString(key);
                if (value != null) {
                    nextEmojiMap.put(key.toLowerCase(), value);
                }
            }
        }
        this.customEmojiMap = nextEmojiMap;

        if (this.enabled && !this.webhookUrl.isEmpty()) {
            plugin.getLogger().info("[DiscordWebhook] Active and running in mode: " + mode);
        }
    }

    private void startQueueWorker() {
        executor.scheduleWithFixedDelay(() -> {
            try {
                DiscordWebhookPayload payload = queue.poll();
                if (payload != null && isMasterEnabled()) {
                    String target = payload.getTargetUrl() != null && !payload.getTargetUrl().isEmpty()
                            ? payload.getTargetUrl()
                            : this.webhookUrl;
                    if (target != null && !target.isEmpty()) {
                        executePostTo(target, payload);
                    }
                }
            } catch (Throwable t) {
                plugin.getLogger().fine("[DiscordWebhook] Worker loop error: " + t.getMessage());
            }
        }, 1000, Math.max(50, rateLimitDelayMs > 0 ? rateLimitDelayMs : 250), TimeUnit.MILLISECONDS);
    }

    public boolean isMasterEnabled() {
        return enabled && !webhookUrl.isEmpty();
    }

    public boolean isEnabled() {
        return isMasterEnabled();
    }

    public String getEffectiveEventsUrl() {
        if (eventsWebhookUrl != null && !eventsWebhookUrl.isEmpty()) {
            return eventsWebhookUrl;
        }
        return webhookUrl;
    }

    /**
     * Resolves player 3D head avatar URL based on configured provider.
     */
    public String getPlayerAvatarUrl(Player player) {
        return getPlayerAvatarUrl(player.getUniqueId(), player.getName());
    }

    public String getPlayerAvatarUrl(UUID uuid, String name) {
        String uuidStr = uuid.toString().replace("-", "");
        String tpl;
        switch (avatarProvider) {
            case "CRAVATAR":
                tpl = "https://cravatar.eu/helmavatar/{uuid}/128.png";
                break;
            case "MINOTAR":
                tpl = "https://minotar.net/helm/{uuid}/128.png";
                break;
            case "VISAGE":
                tpl = "https://visage.surgeplay.com/bust/128/{uuid}";
                break;
            case "CUSTOM":
                tpl = (avatarUrlTemplate != null && !avatarUrlTemplate.isEmpty())
                        ? avatarUrlTemplate
                        : "https://mc-heads.net/avatar/{uuid}/128.png";
                break;
            case "MC_HEADS":
            default:
                tpl = "https://mc-heads.net/avatar/{uuid}/128.png";
                break;
        }
        return tpl.replace("{uuid}", uuidStr).replace("{name}", name != null ? name : "Steve");
    }

    public String getCleanUsername(Player player) {
        String name = player.getName();
        String prefix = "";
        String suffix = "";

        if (chatIncludePrefix) {
            prefix = getPlayerPrefix(player);
            suffix = getPlayerSuffix(player);
        }

        String format = (chatUsernameFormat != null && !chatUsernameFormat.isEmpty())
                ? chatUsernameFormat
                : (chatIncludePrefix ? "{prefix}{player}" : "{player}");

        String result = format
                .replace("{prefix}", prefix)
                .replace("{player}", name)
                .replace("{suffix}", suffix);

        return result.replaceAll("§[0-9a-fk-orA-FK-OR]", "").replaceAll("<[^>]*>", "").trim();
    }

    public String getPlayerPrefix(Player player) {
        if (plugin.getPermissionManager() != null) {
            try {
                String p = plugin.getPermissionManager().getPlayerPrefix(player);
                if (p != null && !p.isEmpty()) {
                    return ColorUtil.stripColor(p).trim() + " ";
                }
            } catch (Throwable ignored) {}
        }
        return "";
    }

    public String getPlayerSuffix(Player player) {
        if (plugin.getPermissionManager() != null) {
            try {
                String s = plugin.getPermissionManager().getPlayerSuffix(player);
                if (s != null && !s.isEmpty()) {
                    return " " + ColorUtil.stripColor(s).trim();
                }
            } catch (Throwable ignored) {}
        }
        return "";
    }

    private void applyGlobalEmbedSettings(DiscordWebhookPayload.Embed embed) {
        if (embedIncludeTimestamp) {
            embed.setTimestamp(java.time.Instant.now().toString());
        }
        if (embedFooterText != null && !embedFooterText.isEmpty() && embed.getFooterText() == null) {
            embed.setFooter(embedFooterText, embedFooterIconUrl);
        }
    }

    public String getEffectiveBotAvatarUrl(Player fallbackPlayer) {
        if (botAvatarUrl != null && !botAvatarUrl.isEmpty()) {
            return botAvatarUrl;
        }
        if (fallbackPlayer != null) {
            return getPlayerAvatarUrl(fallbackPlayer);
        }
        return "https://mc-heads.net/avatar/MHF_Steve/128.png";
    }

    /**
     * Sends in-game chat message to Discord.
     */
    public void sendChatMessage(Player player, String rawMessage, List<Sticker> stickers) {
        if (!isMasterEnabled()) return;

        boolean hasStickers = false;
        boolean hasEmojis = false;
        if (stickers != null && !stickers.isEmpty()) {
            for (Sticker s : stickers) {
                if (s.isSticker()) hasStickers = true;
                if (s.isEmoji()) hasEmojis = true;
                if (hasStickers && hasEmojis) break;
            }
        }

        // Check if chat mirroring is disabled
        if (!chatEnabled && !hasStickers) return;

        // Check forwarding mode
        if ("STICKERS_ONLY".equals(mode) && !hasStickers) return;
        if ("STICKERS_AND_EMOJIS".equals(mode) && !hasStickers && !hasEmojis) return;

        // Anti-Flood / Rate limit protection per player for Discord forwarding
        if (player != null && !plugin.getPermissionManager().hasCooldownBypass(player)) {
            long now = System.currentTimeMillis();
            long windowMs = (playerRateLimitWindowSeconds > 0 ? playerRateLimitWindowSeconds : 5) * 1000L;
            int maxMsgs = playerMaxMessagesWindow > 0 ? playerMaxMessagesWindow : 5;
            List<Long> timestamps = playerMessageTimestamps.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
            synchronized (timestamps) {
                timestamps.removeIf(t -> now - t > windowMs);
                if (timestamps.size() >= maxMsgs) {
                    // Suppress forwarding to Discord to prevent webhook queue starvation and HTTP 429 penalties
                    return;
                }
                timestamps.add(now);
            }
        }

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(getCleanUsername(player));
        payload.setAvatarUrl(getPlayerAvatarUrl(player));
        payload.setTargetUrl(webhookUrl);

        // Filter and format message
        String discordContent = formatDiscordMessage(rawMessage);
        if (chatMessageFormat != null && !chatMessageFormat.isEmpty() && !"{message}".equals(chatMessageFormat)) {
            discordContent = chatMessageFormat
                    .replace("{player}", player.getName())
                    .replace("{message}", discordContent);
        }
        payload.setContent(discordContent);

        // Attach sticker embed if enabled
        if (stickersEnabled && stickersSendEmbed && hasStickers) {
            for (Sticker s : stickers) {
                if (s.isSticker()) {
                    DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
                    String title = (stickersEmbedTitle != null && !stickersEmbedTitle.isEmpty())
                            ? stickersEmbedTitle
                            : "✦ Sticker: {name} ✦";
                    title = title
                            .replace("{name}", stripTags(s.getName()))
                            .replace("{id}", s.getId())
                            .replace("{code}", s.getCode())
                            .replace("{player}", player.getName());
                    embed.setTitle(title);
                    embed.setColor(stickersEmbedColor);
                    if (stickersShowPlayerAuthor) {
                        embed.setAuthor(player.getName(), getPlayerAvatarUrl(player));
                    }
                    if (stickersEmbedFooter != null && !stickersEmbedFooter.isEmpty()) {
                        String footer = stickersEmbedFooter
                                .replace("{player}", player.getName())
                                .replace("{name}", stripTags(s.getName()))
                                .replace("{id}", s.getId())
                                .replace("{code}", s.getCode());
                        embed.setFooter(footer, embedFooterIconUrl);
                    }
                    applyGlobalEmbedSettings(embed);

                    String publicHttp = plugin.getConfig().getString("http-server.public-url", "").trim();
                    if (!publicHttp.isEmpty()) {
                        if (publicHttp.endsWith("/")) {
                            publicHttp = publicHttp.substring(0, publicHttp.length() - 1);
                        }
                        embed.setImageUrl(publicHttp + "/textures/" + s.getId() + ".png");
                    } else {
                        File imgFile = findStickerFile(s.getId());
                        if (imgFile != null && imgFile.exists()) {
                            payload.setFileAttachment(imgFile, s.getId() + ".png");
                            embed.setImageUrl("attachment://" + s.getId() + ".png");
                        }
                    }
                    payload.addEmbed(embed);
                    break;
                }
            }
        }

        queue.offer(payload);
    }

    public void sendJoinMessage(Player player) {
        if (!isMasterEnabled() || !joinEnabled) return;
        int online = Bukkit.getOnlinePlayers().size();
        int max = Bukkit.getMaxPlayers();

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(botName);
        payload.setAvatarUrl(getEffectiveBotAvatarUrl(player));
        payload.setTargetUrl(getEffectiveEventsUrl());

        if (joinUseEmbed) {
            DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
            String title = joinEmbedTitle
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            String desc = joinEmbedDesc
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            embed.setTitle(title);
            embed.setDescription(desc);
            embed.setColor(joinColor);
            if (joinShowAvatar) {
                embed.setThumbnail(getPlayerAvatarUrl(player));
            }
            applyGlobalEmbedSettings(embed);
            payload.addEmbed(embed);
        } else {
            String formatted = joinFormat
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            payload.setContent(formatted);
        }
        queue.offer(payload);
    }

    public void sendQuitMessage(Player player) {
        if (!isMasterEnabled() || !quitEnabled) return;
        int online = Math.max(0, Bukkit.getOnlinePlayers().size() - 1);
        int max = Bukkit.getMaxPlayers();

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(botName);
        payload.setAvatarUrl(getEffectiveBotAvatarUrl(player));
        payload.setTargetUrl(getEffectiveEventsUrl());

        if (quitUseEmbed) {
            DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
            String title = quitEmbedTitle
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            String desc = quitEmbedDesc
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            embed.setTitle(title);
            embed.setDescription(desc);
            embed.setColor(quitColor);
            if (quitShowAvatar) {
                embed.setThumbnail(getPlayerAvatarUrl(player));
            }
            applyGlobalEmbedSettings(embed);
            payload.addEmbed(embed);
        } else {
            String formatted = quitFormat
                    .replace("{player}", player.getName())
                    .replace("{online}", String.valueOf(online))
                    .replace("{max}", String.valueOf(max));
            payload.setContent(formatted);
        }
        queue.offer(payload);
    }

    public void sendDeathMessage(Player player, String deathMsg) {
        if (!isMasterEnabled() || !deathEnabled) return;
        if (deathMsg == null || deathMsg.isEmpty()) return;

        String clean = stripTags(deathMsg);

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(botName);
        payload.setAvatarUrl(getEffectiveBotAvatarUrl(player));
        payload.setTargetUrl(getEffectiveEventsUrl());

        if (deathUseEmbed) {
            DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
            String title = deathEmbedTitle
                    .replace("{player}", player.getName())
                    .replace("{death_message}", clean);
            String desc = deathEmbedDesc
                    .replace("{player}", player.getName())
                    .replace("{death_message}", clean);
            embed.setTitle(title);
            embed.setDescription(desc);
            embed.setColor(deathColor);
            if (deathShowAvatar) {
                embed.setThumbnail(getPlayerAvatarUrl(player));
            }
            applyGlobalEmbedSettings(embed);
            payload.addEmbed(embed);
        } else {
            String formatted = deathFormat
                    .replace("{player}", player.getName())
                    .replace("{death_message}", clean);
            payload.setContent(formatted);
        }
        queue.offer(payload);
    }

    public void sendAdvancementMessage(Player player, String title, String description, String frameType) {
        if (!isMasterEnabled() || !advancementEnabled) return;
        if (title == null || title.isEmpty()) return;

        String cleanTitle = stripTags(title);
        String cleanDesc = description != null ? stripTags(description) : "";
        String frame = frameType != null ? frameType : "Task";

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(botName);
        payload.setAvatarUrl(getEffectiveBotAvatarUrl(player));
        payload.setTargetUrl(getEffectiveEventsUrl());

        if (advancementUseEmbed) {
            DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
            String embTitle = advancementEmbedTitle
                    .replace("{player}", player.getName())
                    .replace("{title}", cleanTitle)
                    .replace("{description}", cleanDesc)
                    .replace("{frame}", frame);
            String embDesc = advancementEmbedDesc
                    .replace("{player}", player.getName())
                    .replace("{title}", cleanTitle)
                    .replace("{description}", cleanDesc)
                    .replace("{frame}", frame);
            embed.setTitle(embTitle);
            embed.setDescription(embDesc);
            embed.setColor(advancementColor);
            if (advancementShowAvatar) {
                embed.setThumbnail(getPlayerAvatarUrl(player));
            }
            if (advancementEmbedFooter != null && !advancementEmbedFooter.isEmpty()) {
                String footer = advancementEmbedFooter
                        .replace("{player}", player.getName())
                        .replace("{title}", cleanTitle)
                        .replace("{description}", cleanDesc)
                        .replace("{frame}", frame);
                embed.setFooter(footer, embedFooterIconUrl);
            }
            applyGlobalEmbedSettings(embed);
            payload.addEmbed(embed);
        } else {
            String formatted = advancementFormat
                    .replace("{player}", player.getName())
                    .replace("{title}", cleanTitle)
                    .replace("{description}", cleanDesc)
                    .replace("{frame}", frame);
            payload.setContent(formatted);
        }
        queue.offer(payload);
    }

    public void sendServerLifecycleMessage(boolean isStart) {
        if (!lifecycleEnabled) return;
        String ver = plugin.getDescription().getVersion();
        String text = isStart
                ? lifecycleStartMsg.replace("{version}", ver)
                : lifecycleStopMsg.replace("{version}", ver);

        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername(botName);
        if (botAvatarUrl != null && !botAvatarUrl.isEmpty()) {
            payload.setAvatarUrl(botAvatarUrl);
        }
        payload.setTargetUrl(getEffectiveEventsUrl());

        if (lifecycleUseEmbed) {
            DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
            String title = isStart ? lifecycleStartTitle : lifecycleStopTitle;
            embed.setTitle(title.replace("{version}", ver));
            embed.setDescription(text);
            embed.setColor(isStart ? lifecycleColorStart : lifecycleColorStop);
            applyGlobalEmbedSettings(embed);
            payload.addEmbed(embed);
        } else {
            payload.setContent(text);
        }

        if (isStart) {
            queue.offer(payload);
        } else {
            // Server shutting down: execute synchronously immediately
            try {
                String target = payload.getTargetUrl() != null && !payload.getTargetUrl().isEmpty()
                        ? payload.getTargetUrl()
                        : this.webhookUrl;
                if (target != null && !target.isEmpty()) {
                    executePostTo(target, payload);
                }
            } catch (Throwable t) {
                plugin.getLogger().fine("[DiscordWebhook] Shutdown dispatch error: " + t.getMessage());
            }
        }
    }

    public CompletableFuture<String> testWebhook(CommandSender sender) {
        return CompletableFuture.supplyAsync(() -> {
            if (webhookUrl == null || webhookUrl.isEmpty()) {
                return "<red>Error: discord.webhook.url is empty in config.yml! Use <yellow>/vsa discord seturl <URL></yellow> to configure it.</red>";
            }

            long start = System.currentTimeMillis();
            try {
                DiscordWebhookPayload payload = new DiscordWebhookPayload();
                payload.setUsername(botName);
                payload.setAvatarUrl("https://mc-heads.net/avatar/MHF_Steve/128.png");
                payload.setContent("🎉 **VebaStickers Discord Webhook Connected!**\n• Status: Operational\n• Emojis: :fire: :star: :heart:\n• Provider: `" + avatarProvider + "`");

                DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
                embed.setTitle("✦ VebaStickers & Emojis Suite ✦");
                embed.setDescription("The bridge between Minecraft and Discord is operational!\n• Mode: `" + mode + "`\n• Chat Mirror: " + (chatEnabled ? "ON" : "OFF"));
                embed.setColor(0x57F287);
                payload.addEmbed(embed);

                int code = executePostTo(webhookUrl, payload);
                long elapsed = System.currentTimeMillis() - start;

                if (code >= 200 && code < 300) {
                    return "<green>✔ Discord Webhook test successful! (HTTP " + code + ", " + elapsed + "ms latency) - Test message dispatched!</green>";
                } else {
                    return "<red>✖ Discord Webhook test failed! (HTTP " + code + ", " + elapsed + "ms) - Please verify the Webhook URL.</red>";
                }
            } catch (Exception e) {
                return "<red>✖ Discord Webhook test exception: " + e.getMessage() + "</red>";
            }
        });
    }

    // ── Live Config Toggles & Mutators ──

    public boolean toggleFeature(String feature) {
        boolean newVal;
        switch (feature.toLowerCase()) {
            case "master":
            case "enabled":
                this.enabled = !this.enabled;
                plugin.getConfig().set("discord.webhook.enabled", this.enabled);
                newVal = this.enabled;
                break;
            case "chat":
                this.chatEnabled = !this.chatEnabled;
                plugin.getConfig().set("discord.webhook.chat.enabled", this.chatEnabled);
                newVal = this.chatEnabled;
                break;
            case "stickers":
                this.stickersEnabled = !this.stickersEnabled;
                plugin.getConfig().set("discord.webhook.stickers.enabled", this.stickersEnabled);
                newVal = this.stickersEnabled;
                break;
            case "emojis":
                this.emojisEnabled = !this.emojisEnabled;
                plugin.getConfig().set("discord.webhook.emojis.enabled", this.emojisEnabled);
                newVal = this.emojisEnabled;
                break;
            case "join":
                this.joinEnabled = !this.joinEnabled;
                plugin.getConfig().set("discord.webhook.events.join.enabled", this.joinEnabled);
                newVal = this.joinEnabled;
                break;
            case "quit":
                this.quitEnabled = !this.quitEnabled;
                plugin.getConfig().set("discord.webhook.events.quit.enabled", this.quitEnabled);
                newVal = this.quitEnabled;
                break;
            case "death":
                this.deathEnabled = !this.deathEnabled;
                plugin.getConfig().set("discord.webhook.events.death.enabled", this.deathEnabled);
                newVal = this.deathEnabled;
                break;
            case "advancement":
            case "achievement":
                this.advancementEnabled = !this.advancementEnabled;
                plugin.getConfig().set("discord.webhook.events.advancement.enabled", this.advancementEnabled);
                newVal = this.advancementEnabled;
                break;
            case "lifecycle":
            case "server":
                this.lifecycleEnabled = !this.lifecycleEnabled;
                plugin.getConfig().set("discord.webhook.events.server-lifecycle.enabled", this.lifecycleEnabled);
                newVal = this.lifecycleEnabled;
                break;
            case "mentions":
                this.chatFilterMentions = !this.chatFilterMentions;
                plugin.getConfig().set("discord.webhook.chat.filter-mentions", this.chatFilterMentions);
                newVal = this.chatFilterMentions;
                break;
            case "embeds":
                boolean currentEmbed = this.joinUseEmbed;
                this.joinUseEmbed = !currentEmbed;
                this.quitUseEmbed = !currentEmbed;
                this.deathUseEmbed = !currentEmbed;
                this.advancementUseEmbed = !currentEmbed;
                this.lifecycleUseEmbed = !currentEmbed;
                plugin.getConfig().set("discord.webhook.events.join.use-embed", this.joinUseEmbed);
                plugin.getConfig().set("discord.webhook.events.quit.use-embed", this.quitUseEmbed);
                plugin.getConfig().set("discord.webhook.events.death.use-embed", this.deathUseEmbed);
                plugin.getConfig().set("discord.webhook.events.advancement.use-embed", this.advancementUseEmbed);
                plugin.getConfig().set("discord.webhook.events.server-lifecycle.use-embed", this.lifecycleUseEmbed);
                newVal = this.joinUseEmbed;
                break;
            case "links":
            case "weblinks":
                this.chatFilterWebLinks = !this.chatFilterWebLinks;
                plugin.getConfig().set("discord.webhook.chat.filter-web-links", this.chatFilterWebLinks);
                newVal = this.chatFilterWebLinks;
                break;
            case "roles":
            case "rolementions":
                this.chatFilterRoleMentions = !this.chatFilterRoleMentions;
                plugin.getConfig().set("discord.webhook.chat.filter-role-mentions", this.chatFilterRoleMentions);
                newVal = this.chatFilterRoleMentions;
                break;
            case "users":
            case "usermentions":
                this.chatFilterUserMentions = !this.chatFilterUserMentions;
                plugin.getConfig().set("discord.webhook.chat.filter-user-mentions", this.chatFilterUserMentions);
                newVal = this.chatFilterUserMentions;
                break;
            case "prefix":
                this.chatIncludePrefix = !this.chatIncludePrefix;
                plugin.getConfig().set("discord.webhook.chat.include-prefix", this.chatIncludePrefix);
                newVal = this.chatIncludePrefix;
                break;
            case "timestamp":
            case "timestamps":
                this.embedIncludeTimestamp = !this.embedIncludeTimestamp;
                plugin.getConfig().set("discord.webhook.embeds.include-timestamp", this.embedIncludeTimestamp);
                newVal = this.embedIncludeTimestamp;
                break;
            default:
                throw new IllegalArgumentException("Unknown feature: " + feature);
        }
        plugin.saveConfig();
        return newVal;
    }

    public void setWebhookUrl(String url) {
        this.webhookUrl = url.trim();
        plugin.getConfig().set("discord.webhook.url", this.webhookUrl);
        plugin.saveConfig();
    }

    public void setEventsWebhookUrl(String url) {
        this.eventsWebhookUrl = url.trim();
        plugin.getConfig().set("discord.webhook.events-url", this.eventsWebhookUrl);
        plugin.saveConfig();
    }

    public void setMode(String mode) {
        this.mode = mode.toUpperCase();
        plugin.getConfig().set("discord.webhook.mode", this.mode);
        plugin.saveConfig();
    }

    public void cycleMode() {
        if ("ALL_CHAT".equals(mode)) {
            setMode("STICKERS_AND_EMOJIS");
        } else if ("STICKERS_AND_EMOJIS".equals(mode)) {
            setMode("STICKERS_ONLY");
        } else {
            setMode("ALL_CHAT");
        }
    }

    public void setAvatarProvider(String provider) {
        this.avatarProvider = provider.toUpperCase();
        plugin.getConfig().set("discord.webhook.avatar-provider", this.avatarProvider);
        plugin.saveConfig();
    }

    public void cycleAvatarProvider() {
        switch (avatarProvider) {
            case "MC_HEADS":
                setAvatarProvider("CRAVATAR");
                break;
            case "CRAVATAR":
                setAvatarProvider("MINOTAR");
                break;
            case "MINOTAR":
                setAvatarProvider("VISAGE");
                break;
            case "VISAGE":
                setAvatarProvider("MC_HEADS");
                break;
            default:
                setAvatarProvider("MC_HEADS");
                break;
        }
    }

    // ── Getters for UI and commands ──

    public String getWebhookUrl() { return webhookUrl; }
    public String getEventsWebhookUrl() { return eventsWebhookUrl; }
    public String getBotName() { return botName; }
    public String getBotAvatarUrl() { return botAvatarUrl; }
    public String getAvatarProvider() { return avatarProvider; }
    public String getMode() { return mode; }
    public boolean isChatEnabled() { return chatEnabled; }
    public boolean isChatFilterMentions() { return chatFilterMentions; }
    public boolean isChatFilterRoleMentions() { return chatFilterRoleMentions; }
    public String getChatRoleMentionReplacement() { return chatRoleMentionReplacement; }
    public boolean isChatFilterUserMentions() { return chatFilterUserMentions; }
    public String getChatUserMentionReplacement() { return chatUserMentionReplacement; }
    public int getPlayerMaxMessagesWindow() { return playerMaxMessagesWindow; }
    public int getPlayerRateLimitWindowSeconds() { return playerRateLimitWindowSeconds; }
    public boolean isChatFilterInvites() { return chatFilterInvites; }
    public boolean isChatFilterWebLinks() { return chatFilterWebLinks; }
    public boolean isChatIncludePrefix() { return chatIncludePrefix; }
    public String getChatUsernameFormat() { return chatUsernameFormat; }
    public String getChatMessageFormat() { return chatMessageFormat; }
    public boolean isStickersEnabled() { return stickersEnabled; }
    public boolean isStickersSendEmbed() { return stickersSendEmbed; }
    public String getStickersEmbedTitle() { return stickersEmbedTitle; }
    public boolean isStickersShowPlayerAuthor() { return stickersShowPlayerAuthor; }
    public String getStickersEmbedFooter() { return stickersEmbedFooter; }
    public boolean isEmojisEnabled() { return emojisEnabled; }
    public boolean isJoinEnabled() { return joinEnabled; }
    public boolean isJoinUseEmbed() { return joinUseEmbed; }
    public String getJoinEmbedTitle() { return joinEmbedTitle; }
    public String getJoinEmbedDesc() { return joinEmbedDesc; }
    public boolean isJoinShowAvatar() { return joinShowAvatar; }
    public boolean isQuitEnabled() { return quitEnabled; }
    public boolean isQuitUseEmbed() { return quitUseEmbed; }
    public String getQuitEmbedTitle() { return quitEmbedTitle; }
    public String getQuitEmbedDesc() { return quitEmbedDesc; }
    public boolean isQuitShowAvatar() { return quitShowAvatar; }
    public boolean isDeathEnabled() { return deathEnabled; }
    public boolean isDeathUseEmbed() { return deathUseEmbed; }
    public String getDeathEmbedTitle() { return deathEmbedTitle; }
    public String getDeathEmbedDesc() { return deathEmbedDesc; }
    public boolean isDeathShowAvatar() { return deathShowAvatar; }
    public boolean isAdvancementEnabled() { return advancementEnabled; }
    public boolean isAdvancementUseEmbed() { return advancementUseEmbed; }
    public String getAdvancementEmbedTitle() { return advancementEmbedTitle; }
    public String getAdvancementEmbedDesc() { return advancementEmbedDesc; }
    public String getAdvancementEmbedFooter() { return advancementEmbedFooter; }
    public boolean isAdvancementShowAvatar() { return advancementShowAvatar; }
    public boolean isLifecycleEnabled() { return lifecycleEnabled; }
    public boolean isLifecycleUseEmbed() { return lifecycleUseEmbed; }
    public String getLifecycleStartTitle() { return lifecycleStartTitle; }
    public String getLifecycleStopTitle() { return lifecycleStopTitle; }
    public boolean isEmbedIncludeTimestamp() { return embedIncludeTimestamp; }
    public String getEmbedFooterText() { return embedFooterText; }
    public String getEmbedFooterIconUrl() { return embedFooterIconUrl; }
    public int getRateLimitDelayMs() { return rateLimitDelayMs; }
    public int getQueueCapacity() { return queueCapacity; }
    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public int getReadTimeoutMs() { return readTimeoutMs; }
    public String getUserAgent() { return userAgent; }

    // ── Internal Helpers ──

    private int executePostTo(String urlString, DiscordWebhookPayload payload) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(connectTimeoutMs > 0 ? connectTimeoutMs : 5000);
        conn.setReadTimeout(readTimeoutMs > 0 ? readTimeoutMs : 5000);
        conn.setRequestProperty("User-Agent", (userAgent != null && !userAgent.isEmpty()) ? userAgent : "VebaStickers-DiscordBridge/2.0");
        conn.setRequestProperty("Connection", "keep-alive");

        if (payload.getAttachedFile() != null && payload.getAttachedFile().exists()) {
            String boundary = "===VebaBoundary" + System.currentTimeMillis() + "===";
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (OutputStream os = conn.getOutputStream();
                 PrintWriter writer = new PrintWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8), true)) {

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"payload_json\"\r\n");
                writer.append("Content-Type: application/json; charset=UTF-8\r\n\r\n");
                writer.append(payload.toJson()).append("\r\n");
                writer.flush();

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"files[0]\"; filename=\"")
                        .append(payload.getAttachedFileName()).append("\"\r\n");
                writer.append("Content-Type: image/png\r\n\r\n");
                writer.flush();

                try (FileInputStream fis = new FileInputStream(payload.getAttachedFile())) {
                    byte[] buf = new byte[4096];
                    int r;
                    while ((r = fis.read(buf)) != -1) {
                        os.write(buf, 0, r);
                    }
                    os.flush();
                }

                writer.append("\r\n").append("--").append(boundary).append("--\r\n");
                writer.flush();
            }
        } else {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            byte[] body = payload.toJson().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(body.length);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }
        }

        int responseCode = conn.getResponseCode();
        // Drain response / error stream to allow Java's HttpURLConnection pool to reuse the keep-alive socket
        InputStream is = null;
        try {
            is = (responseCode >= 400) ? conn.getErrorStream() : conn.getInputStream();
            if (is != null) {
                byte[] buf = new byte[512];
                while (is.read(buf) != -1) {
                    // drain
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (Throwable ignored) {}
            }
        }
        return responseCode;
    }

    private String formatDiscordMessage(String text) {
        if (text == null) return "";
        String result = text;

        result = result.replaceAll("§[0-9a-fk-orA-FK-OR]", "");

        // Role mentions filtering (<@&role_id>)
        if (chatFilterRoleMentions) {
            String rep = (chatRoleMentionReplacement != null && !chatRoleMentionReplacement.isEmpty()) ? chatRoleMentionReplacement : "[Role Ping Blocked]";
            result = ROLE_MENTION_PATTERN.matcher(result).replaceAll(rep);
        }

        // User mentions filtering (<@user_id>, <@!user_id>)
        if (chatFilterUserMentions) {
            String rep = (chatUserMentionReplacement != null && !chatUserMentionReplacement.isEmpty()) ? chatUserMentionReplacement : "[User Ping Blocked]";
            result = USER_MENTION_PATTERN.matcher(result).replaceAll(rep);
        }

        // Channel mentions filtering (<#channel_id>)
        result = CHANNEL_MENTION_PATTERN.matcher(result).replaceAll("[Channel]");

        // Discord slash command filtering (</command:id>)
        result = result.replaceAll("</[a-zA-Z0-9_-]+:[0-9]+>", "[Slash Command]");

        // Case-insensitive @everyone and @here mention spam prevention
        if (chatFilterMentions) {
            result = EVERYONE_HERE_PATTERN.matcher(result).replaceAll(mr -> {
                String g = mr.group();
                return "@\u200b" + g.substring(1);
            });
        }

        // Invite link filtering
        if (chatFilterInvites) {
            String rep = (chatDiscordInviteReplacement != null && !chatDiscordInviteReplacement.isEmpty()) ? chatDiscordInviteReplacement : "[Blocked Invite]";
            result = DISCORD_INVITE_PATTERN.matcher(result).replaceAll(rep);
        }

        // Web links filtering
        if (chatFilterWebLinks) {
            String rep = (chatWebLinkReplacement != null && !chatWebLinkReplacement.isEmpty()) ? chatWebLinkReplacement : "[Link Removed]";
            result = WEB_LINK_PATTERN.matcher(result).replaceAll(rep);
        }

        // Convert unicode glyphs to discord codes or custom emojis
        if (emojisEnabled) {
            if (containsPuaChar(result) && plugin.getStickerManager() != null) {
                for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                    if (!s.getUnicode().isEmpty() && result.contains(s.getUnicode())) {
                        String replacement = customEmojiMap.get(s.getId().toLowerCase());
                        if (replacement == null) {
                            replacement = s.getFallbackChar().isEmpty() ? s.getCode() : s.getFallbackChar();
                        }
                        result = result.replace(s.getUnicode(), replacement);
                    }
                }
            }

            if (!customEmojiMap.isEmpty()) {
                for (Map.Entry<String, String> entry : customEmojiMap.entrySet()) {
                    result = result.replace(":" + entry.getKey() + ":", entry.getValue());
                }
            }
        }

        // Enforce maximum length safe bounds (Discord limit is 2000 chars)
        if (result.length() > 2000) {
            result = result.substring(0, 1997) + "...";
        }

        return result;
    }

    private File findStickerFile(String stickerId) {
        File f1 = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/item/stickers/" + stickerId + ".png");
        if (f1.exists()) return f1;
        File f2 = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/stickers/" + stickerId + ".png");
        if (f2.exists()) return f2;
        File f3 = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/emojis/" + stickerId + ".png");
        if (f3.exists()) return f3;
        return null;
    }

    private String stripTags(String text) {
        return text.replaceAll("<[^>]*>", "").replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim();
    }

    private static boolean containsPuaChar(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\uE000' && c <= '\uF8FF') {
                return true;
            }
        }
        return false;
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
