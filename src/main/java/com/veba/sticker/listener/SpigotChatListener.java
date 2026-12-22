package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.manager.PlayerDataManager;
import com.veba.sticker.manager.StickerManager;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import com.veba.sticker.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.*;
import java.util.regex.Matcher;

/**
 * Fallback Chat Listener for pure Spigot / CraftBukkit servers (MC 1.12.x - 1.21.x+)
 * where Paper's AsyncChatEvent is not available.
 */
public class SpigotChatListener implements Listener {

    private final StickerPlugin plugin;

    public SpigotChatListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpigotChat(AsyncPlayerChatEvent event) {
        if (!plugin.getConfigManager().isInlineStickersEnabled()) return;

        Player player = event.getPlayer();
        String plainText = event.getMessage();

        if (plugin.getSearchPromptManager() != null && plugin.getSearchPromptManager().isSearching(player.getUniqueId())) {
            event.setCancelled(true);
            final String query = plainText;
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                plugin.getSearchPromptManager().handleSearchInput(player, query);
            });
            return;
        }

        if (plainText == null || plainText.isEmpty()) return;

        // Fast-path 1: Zero colons and no active non-colon auto-replacement triggers
        int firstColon = plainText.indexOf(':');
        if (firstColon == -1 && !plugin.getConfigManager().hasNonColonAutoReplacementTrigger(plainText)) {
            if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
                plugin.getDiscordWebhookManager().sendChatMessage(player, plainText, Collections.emptyList());
            }
            return;
        }

        // Fast-path 2: Exactly one colon and no active replacement triggers
        int lastColon = plainText.lastIndexOf(':');
        if (firstColon != -1 && firstColon == lastColon && !plugin.getConfigManager().hasAnyAutoReplacementTrigger(plainText)) {
            if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
                plugin.getDiscordWebhookManager().sendChatMessage(player, plainText, Collections.emptyList());
            }
            return;
        }

        // Auto replacement
        if (plugin.getConfigManager().isAutoReplacementsEnabled()) {
            plainText = plugin.getConfigManager().applyAutoReplacements(plainText);
            firstColon = plainText.indexOf(':');
            if (firstColon == -1 || firstColon == plainText.lastIndexOf(':')) {
                if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
                    plugin.getDiscordWebhookManager().sendChatMessage(player, plainText, Collections.emptyList());
                }
                return;
            }
        }

        // Security: Guard against massive inputs or spamming 1000s of colons
        if (plainText.length() > 1000 && !plugin.getPermissionManager().hasLimitBypass(player)) {
            plainText = plainText.substring(0, 1000);
        }

        Matcher matcher = StickerManager.STICKER_CODE_PATTERN.matcher(plainText);
        List<StickerMatch> matches = new ArrayList<>();
        int matchCount = 0;
        while (matcher.find()) {
            if (++matchCount > 50) break; // ReDoS and match overflow protection
            String code = matcher.group();
            Sticker sticker = plugin.getStickerManager().getStickerByCode(code);
            if (sticker != null) {
                matches.add(new StickerMatch(matcher.start(), matcher.end(), code, sticker));
            }
        }

        if (matches.isEmpty()) {
            if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
                plugin.getDiscordWebhookManager().sendChatMessage(player, plainText, Collections.emptyList());
            }
            return;
        }

        // Ban check
        if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            event.setCancelled(true);
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getBannedMessage(player));
            return;
        }

        // Cooldown & Limits (separate for stickers vs emojis)
        long stickerCount = matches.stream().filter(m -> m.sticker.isSticker()).count();
        long emojiCount = matches.stream().filter(m -> m.sticker.isEmoji()).count();
        int maxStickers = plugin.getConfigManager().getMaxStickersPerMessage();
        int maxEmojis = plugin.getConfig().getInt("settings.max-emojis-per-message", 10);

        if ((stickerCount > maxStickers || emojiCount > maxEmojis) && !plugin.getPermissionManager().hasLimitBypass(player)) {
            event.setCancelled(true);
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "max-limit-reached", Collections.singletonMap("max", String.valueOf(stickerCount > maxStickers ? maxStickers : maxEmojis))));
            return;
        }

        if (plugin.getCooldownManager().isOnCooldown(player)) {
            event.setCancelled(true);
            double remaining = plugin.getCooldownManager().getRemainingSeconds(player);
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "cooldown-active", Collections.singletonMap("time", String.valueOf(remaining))));
            return;
        }

        // Permissions
        for (StickerMatch match : matches) {
            if (!plugin.getPermissionManager().canUseSticker(player, match.sticker)) {
                event.setCancelled(true);
                Map<String, String> p = new HashMap<>();
                p.put("sticker", match.sticker.getCode());
                p.put("permission", match.sticker.getPermission() != null ? match.sticker.getPermission() : ("vebastickers.pack." + match.sticker.getCategory().toLowerCase()));
                ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "sticker-no-permission", p));
                return;
            }
        }

        // Processing & Broadcast
        event.setCancelled(true);
        boolean isStandalone = matches.size() == 1 && plainText.trim().equals(matches.get(0).code) && matches.get(0).sticker.isSticker();

        Component javaMessage = buildMessage(plainText, matches, false, isStandalone);
        Component bedrockMessage = buildMessage(plainText, matches, true, isStandalone);
        Component fallbackMessage = buildFallbackMessage(plainText, matches);

        String format = event.getFormat();
        String displayName = player.getDisplayName();

        for (Player target : event.getRecipients()) {
            boolean isBedrock = plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(target);
            boolean bedrockPackDeclined = isBedrock && plugin.getPlayerDataManager() != null
                    && "DECLINED".equalsIgnoreCase(plugin.getPlayerDataManager().getPackDecision(target.getUniqueId()));
            boolean isLoaded = !isBedrock && plugin.getResourcePackManager().isLoaded(target.getUniqueId());

            Component content;
            if (isBedrock) {
                content = bedrockPackDeclined ? fallbackMessage : bedrockMessage;
            } else {
                content = isLoaded ? javaMessage : fallbackMessage;
            }

            Component line = Component.text()
                    .append(ColorUtil.parseLegacySection(String.format(format, displayName, "")))
                    .append(content)
                    .build();
            ColorUtil.sendMessage(target, line);
        }

        // Forward to Discord Webhook
        if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
            List<Sticker> sList = new ArrayList<>();
            for (StickerMatch m : matches) sList.add(m.sticker);
            plugin.getDiscordWebhookManager().sendChatMessage(player, plainText, sList);
        }

        // Record stats & hologram (hologram for stickers only)
        for (StickerMatch match : matches) {
            plugin.getPlayerDataManager().recordPlayerUsage(player.getUniqueId(), match.sticker.getId());
            plugin.getPlayerDataManager().addRecent(player.getUniqueId(), match.sticker.getId());
        }

        if (!matches.isEmpty() && plugin.getFloatingStickerManager() != null) {
            final Sticker primary = matches.get(0).sticker;
            if (primary.isSticker()) {
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    plugin.getFloatingStickerManager().spawnFloatingSticker(player, primary);
                });
            }
        }

        plugin.getCooldownManager().applyCooldown(player);

        // Play Sound Effects
        if (plugin.getConfigManager().isSoundEnabled()) {
            playStickerSound();
        }
    }

    private void playStickerSound() {
        String soundKey = plugin.getConfigManager().getSoundName();
        float vol = plugin.getConfigManager().getSoundVolume();
        float pitch = plugin.getConfigManager().getSoundPitch();

        for (Player target : plugin.getServer().getOnlinePlayers()) {
            if (plugin.isSoundEnabled(target.getUniqueId())) {
                SoundUtil.playSound(target, vol, pitch, soundKey, "BLOCK_NOTE_BLOCK_CHIME", "BLOCK_NOTE_CHIME", "NOTE_CHIME");
            }
        }
    }

    private Component buildMessage(String text, List<StickerMatch> matches, boolean isBedrock, boolean isStandalone) {
        net.kyori.adventure.text.TextComponent.Builder builder = Component.text();
        int lastIndex = 0;
        for (StickerMatch match : matches) {
            if (match.start > lastIndex) {
                builder.append(Component.text(text.substring(lastIndex, match.start)));
            }
            if (isBedrock) {
                builder.append(Component.text(match.sticker.getUnicode()));
            } else {
                builder.append(Component.text(isStandalone && !match.sticker.getLargeUnicode().isEmpty()
                        ? match.sticker.getLargeUnicode() : match.sticker.getUnicode()));
            }
            lastIndex = match.end;
        }
        if (lastIndex < text.length()) {
            builder.append(Component.text(text.substring(lastIndex)));
        }
        return builder.build();
    }

    private Component buildFallbackMessage(String text, List<StickerMatch> matches) {
        net.kyori.adventure.text.TextComponent.Builder builder = Component.text();
        int lastIndex = 0;
        for (StickerMatch match : matches) {
            if (match.start > lastIndex) {
                builder.append(Component.text(text.substring(lastIndex, match.start)));
            }
            if (match.sticker.isEmoji() && match.sticker.getFallbackChar() != null && !match.sticker.getFallbackChar().isEmpty()) {
                builder.append(Component.text(match.sticker.getFallbackChar()));
            } else {
                builder.append(ColorUtil.parse("<gold>[✦ " + match.sticker.getName() + " ✦]</gold>"));
            }
            lastIndex = match.end;
        }
        if (lastIndex < text.length()) {
            builder.append(Component.text(text.substring(lastIndex)));
        }
        return builder.build();
    }

    private static class StickerMatch {
        final int start, end;
        final String code;
        final Sticker sticker;
        StickerMatch(int start, int end, String code, Sticker sticker) {
            this.start = start; this.end = end; this.code = code; this.sticker = sticker;
        }
    }
}
