package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.manager.PlayerDataManager;
import com.veba.sticker.manager.StickerManager;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.veba.sticker.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.*;
import java.util.regex.Matcher;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import org.bukkit.command.CommandSender;

public class ChatListener implements Listener {

    private final StickerPlugin plugin;
    private final Set<UUID> soundDisabledPlayers = Collections.synchronizedSet(new HashSet<>());

    // Stores sticker-transformed components keyed by event identity so the
    // HIGHEST-priority
    // finalizer can re-apply our renderer AFTER LuckPerms/EssentialsChat/TAB have
    // set theirs.
    private final Map<UUID, StickerRenderContext> pendingRenders = Collections
            .synchronizedMap(new java.util.WeakHashMap<>());

    public ChatListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onAsyncTabComplete(AsyncTabCompleteEvent event) {
        if (!plugin.getConfigManager().isInlineStickersEnabled() || !plugin.getConfigManager().isTabCompletionEnabled()) {
            return;
        }

        String buffer = event.getBuffer();
        if (buffer == null || buffer.isEmpty()) {
            return;
        }

        int lastColon = buffer.lastIndexOf(':');
        if (lastColon == -1) {
            return;
        }

        String token = buffer.substring(lastColon);
        if (token.contains(" ")) {
            return;
        }

        CommandSender sender = event.getSender();
        Player player = (sender instanceof Player) ? (Player) sender : null;

        int lastSpace = buffer.lastIndexOf(' ');
        int wordStart = (lastSpace != -1) ? lastSpace + 1 : 0;
        String prefixBeforeColon = buffer.substring(wordStart, lastColon);

        // If cursor is right after an exact completed sticker/emoji code, allow cycling
        if (token.equals(":") && wordStart < lastColon) {
            String wholeWord = buffer.substring(wordStart);
            if (wholeWord.startsWith(":") && wholeWord.endsWith(":") && wholeWord.length() > 2) {
                Sticker existing = plugin.getStickerManager().getStickerByCode(wholeWord);
                if (existing != null) {
                    token = wholeWord;
                    prefixBeforeColon = "";
                }
            }
        }

        String lowerToken = token.toLowerCase();

        String lang = (player != null && plugin.getLanguageManager() != null)
                ? plugin.getLanguageManager().getPlayerLanguage(player)
                : "default";

        Set<String> recents = null;
        if (player != null && plugin.getPlayerDataManager() != null) {
            List<String> rList = plugin.getPlayerDataManager().getRecents(player.getUniqueId());
            if (rList != null && !rList.isEmpty()) {
                recents = new HashSet<>(rList);
            }
        }

        List<Sticker> allPreSorted = plugin.getStickerManager().getPreSortedAll();
        List<Sticker> candidates;
        if (recents == null || recents.isEmpty()) {
            candidates = allPreSorted;
        } else {
            List<Sticker> recentMatches = new ArrayList<>(recents.size());
            List<Sticker> otherMatches = new ArrayList<>(allPreSorted.size());
            for (Sticker item : allPreSorted) {
                if (recents.contains(item.getId())) {
                    recentMatches.add(item);
                } else {
                    otherMatches.add(item);
                }
            }
            candidates = new ArrayList<>(allPreSorted.size());
            candidates.addAll(recentMatches);
            candidates.addAll(otherMatches);
        }

        List<String> plainCompletions = new ArrayList<>();
        boolean hasAllPerms = player != null && (player.isOp()
                || player.hasPermission("sticker.admin")
                || player.hasPermission("sticker.use.*"));
        List<AsyncTabCompleteEvent.Completion> richCompletions = new ArrayList<>();

        for (Sticker item : candidates) {
            if (!item.getLowerCode().startsWith(lowerToken)) {
                continue;
            }
            if (!hasAllPerms && player != null && !plugin.getPermissionManager().canUseSticker(player, item)) {
                continue;
            }
            String completionStr = prefixBeforeColon + item.getCode();
            plainCompletions.add(completionStr);

                Component tooltip = item.getCachedTabTooltip(lang);
                if (tooltip == null) {
                    String visual = item.isEmoji()
                            ? (item.getFallbackChar().isEmpty() ? "" : item.getFallbackChar() + " ")
                            : (item.getLargeUnicode().isEmpty() ? "" : item.getLargeUnicode() + " ");
                    String catName = (plugin.getLanguageManager() != null && player != null)
                            ? plugin.getLanguageManager().getLocalizedCategoryName(player, item.getCategory())
                            : item.getCategory();

                    tooltip = ColorUtil.parse(
                            "<gold>" + visual + "<b>" + item.getName() + "</b></gold> " +
                            "<dark_gray>|</dark_gray> <aqua>" + item.getCode() + "</aqua> " +
                            "<dark_gray>|</dark_gray> <gray>" + catName + "</gray>"
                    );
                    item.setCachedTabTooltip(lang, tooltip);
                }
            richCompletions.add(AsyncTabCompleteEvent.Completion.completion(completionStr, tooltip));
        }

        if (!richCompletions.isEmpty()) {
            try {
                event.completions(richCompletions);
            } catch (Throwable ignored) {}
            event.setCompletions(plainCompletions);
            event.setHandled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();

        // 0. Intercept Interactive Sticker Search Mode
        if (plugin.getSearchPromptManager() != null
                && plugin.getSearchPromptManager().isSearching(player.getUniqueId())) {
            event.setCancelled(true);
            String query = PlainTextComponentSerializer.plainText().serialize(event.message());
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                plugin.getSearchPromptManager().handleSearchInput(player, query);
            });
            return;
        }

        if (!plugin.getConfigManager().isInlineStickersEnabled()) {
            return;
        }

        Component originalMessage = event.message();
        String plainText;
        if (originalMessage instanceof TextComponent textComp && textComp.children().isEmpty()) {
            plainText = textComp.content();
        } else {
            plainText = PlainTextComponentSerializer.plainText().serialize(originalMessage);
        }

        if (plainText == null || plainText.isEmpty()) {
            return;
        }

        // Fast-path 1: Zero colons in message and no active non-colon auto-replacement triggers
        int firstColon = plainText.indexOf(':');
        if (firstColon == -1 && !plugin.getConfigManager().hasNonColonAutoReplacementTrigger(plainText)) {
            // 99% of normal chat messages immediately bypass regex, matcher creation, and collection iteration.
            return;
        }

        // Fast-path 2: Exactly one colon and no active replacement triggers
        int lastColon = plainText.lastIndexOf(':');
        if (firstColon != -1 && firstColon == lastColon && !plugin.getConfigManager().hasAnyAutoReplacementTrigger(plainText)) {
            return;
        }

        // Auto replacement of smileys / short codes (e.g. :) -> :pepe_kek:, <3 -> :kalp:)
        if (plugin.getConfigManager().isAutoReplacementsEnabled()) {
            plainText = plugin.getConfigManager().applyAutoReplacements(plainText);
            firstColon = plainText.indexOf(':');
            if (firstColon == -1 || firstColon == plainText.lastIndexOf(':')) {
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
            return;
        }

        // 1. Check if Player is Banned from Stickers
        if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
            return;
        }

        // 2. Check limits (separate for large stickers vs compact emojis)
        long stickerCount = matches.stream().filter(m -> m.sticker.isSticker()).count();
        long emojiCount = matches.stream().filter(m -> m.sticker.isEmoji()).count();
        int maxStickers = plugin.getConfigManager().getMaxStickersPerMessage();
        int maxEmojis = plugin.getConfig().getInt("settings.max-emojis-per-message", 10);

        if ((stickerCount > maxStickers || emojiCount > maxEmojis) && !plugin.getPermissionManager().hasLimitBypass(player)) {
            event.setCancelled(true);
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("max", String.valueOf(stickerCount > maxStickers ? maxStickers : maxEmojis));
            player.sendMessage(plugin.getLanguageManager().getMessage(player, "max-limit-reached", placeholders));
            return;
        }

        // 3. Check Cooldown
        if (plugin.getCooldownManager().isOnCooldown(player)) {
            event.setCancelled(true);
            double remaining = plugin.getCooldownManager().getRemainingSeconds(player);
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("time", String.valueOf(remaining));
            player.sendMessage(plugin.getLanguageManager().getMessage(player, "cooldown-active", placeholders));
            return;
        }

        // 4. Check Permissions for each sticker/emoji
        for (StickerMatch match : matches) {
            if (!plugin.getPermissionManager().canUseSticker(player, match.sticker)) {
                event.setCancelled(true);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("sticker", match.sticker.getCode());
                placeholders.put("permission",
                        match.sticker.getPermission() != null ? match.sticker.getPermission() : ("vebastickers.pack." + match.sticker.getCategory().toLowerCase()));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", placeholders));
                return;
            }
        }

        // 5. Build Java (HD glyphs), Bedrock (native atlas/inline), and Fallback (native Unicode or badges)
        boolean isStandalone = matches.size() == 1 && plainText.trim().equals(matches.get(0).code) && matches.get(0).sticker.isSticker();

        Component javaTransformed = buildDecoratedMessage(plainText, matches, false);
        Component bedrockTransformed = buildDecoratedMessage(plainText, matches, true);
        Component fallbackTransformed = buildFallbackMessage(plainText, matches);

        Component bedrockGlyph = Component.empty();
        if (isStandalone) {
            Sticker solo = matches.get(0).sticker;
            String glyphChar = solo.getLargeUnicode().isEmpty() ? solo.getUnicode() : solo.getLargeUnicode();
            TextComponent.Builder bSolo = Component.text().content(glyphChar);
            if (plugin.getConfig().getBoolean("floating-stickers.bedrock-click-inspect", true)) {
                bSolo.clickEvent(ClickEvent.runCommand("/sticker info " + solo.getId()));
            }
            bedrockGlyph = bSolo.build();
        }

        event.message(javaTransformed);

        List<Sticker> matchedStickers = new ArrayList<>();
        for (StickerMatch m : matches) {
            matchedStickers.add(m.sticker);
        }

        // Store all variants; the MONITOR finalizer does the actual per-viewer broadcast.
        StickerRenderContext ctx = new StickerRenderContext(
                javaTransformed, bedrockTransformed, fallbackTransformed,
                bedrockGlyph, isStandalone, plainText, matchedStickers);
        pendingRenders.put(player.getUniqueId(), ctx);

        // 6. Record Statistics, Recents & Spawn Floating Head Sticker (stickers only)
        for (StickerMatch match : matches) {
            plugin.getPlayerDataManager().recordPlayerUsage(player.getUniqueId(), match.sticker.getId());
            plugin.getPlayerDataManager().addRecent(player.getUniqueId(), match.sticker.getId());
        }

        if (!matches.isEmpty() && plugin.getFloatingStickerManager() != null) {
            final Sticker primarySticker = matches.get(0).sticker;
            if (primarySticker.isSticker()) {
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    plugin.getFloatingStickerManager().spawnFloatingSticker(player, primarySticker);
                });
            }
        }

        // 7. Apply Cooldown
        plugin.getCooldownManager().applyCooldown(player);

        // 8. Play Sound Effects
        if (plugin.getConfigManager().isSoundEnabled()) {
            playStickerSound(player);
        }
    }

    // -----------------------------------------------------------------------
    // MONITOR priority: TAB / LuckPerms / EssentialsChat have ALL finished.
    // We cancel the server's broadcast and manually send each player their
    // own version (Bedrock glyph vs Java glyph). This is the only approach
    // that is guaranteed to work regardless of other plugins' renderers.
    // -----------------------------------------------------------------------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAsyncChatMonitor(AsyncChatEvent event) {
        Player sender = event.getPlayer();
        StickerRenderContext ctx = pendingRenders.remove(sender.getUniqueId());
        if (ctx == null) {
            // Normal message without stickers: forward to Discord if enabled
            if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
                String plain;
                if (event.message() instanceof TextComponent textComp && textComp.children().isEmpty()) {
                    plain = textComp.content();
                } else {
                    plain = PlainTextComponentSerializer.plainText().serialize(event.message());
                }
                plugin.getDiscordWebhookManager().sendChatMessage(sender, plain, Collections.emptyList());
            }
            return;
        }

        // Forward sticker/emoji message to Discord Webhook
        if (plugin.getDiscordWebhookManager() != null && plugin.getDiscordWebhookManager().isEnabled()) {
            plugin.getDiscordWebhookManager().sendChatMessage(sender, ctx.originalText, ctx.stickers);
        }

        // Cancel vanilla broadcast – we handle delivery ourselves.
        event.setCancelled(true);

        // Use whatever renderer TAB/LuckPerms set (it applies prefix/suffix to
        // displayName).
        ChatRenderer finalRenderer = event.renderer();
        Component displayName = sender.displayName();

        Collection<Player> targetViewers = new ArrayList<>();
        for (net.kyori.adventure.audience.Audience aud : event.viewers()) {
            if (aud instanceof Player pViewer) {
                targetViewers.add(pViewer);
            }
        }
        if (targetViewers.isEmpty()) {
            targetViewers.addAll(org.bukkit.Bukkit.getOnlinePlayers());
        }

        for (Player viewer : targetViewers) {
            boolean isBedrock = plugin.getGeyserHook().isBedrockPlayer(viewer);
            boolean bedrockPackDeclined = isBedrock && plugin.getPlayerDataManager() != null
                    && "DECLINED".equalsIgnoreCase(plugin.getPlayerDataManager().getPackDecision(viewer.getUniqueId()));
            boolean isLoaded = !isBedrock && plugin.getResourcePackManager().isLoaded(viewer.getUniqueId());

            if (isBedrock && !bedrockPackDeclined && ctx.isStandalone) {
                // ── SINGLE protected block for Bedrock standalone stickers ────────────
                // We merge name + glyph into ONE sendMessage() so Bedrock renders them
                // as one contiguous chat entry. Trailing blank lines act as a "guard zone"
                // so the next chat message cannot visually overlap the sticker image.
                //
                // Layout:
                // VenusHolms: ← sender name (TAB prefix/suffix via displayName())
                // [sticker image] ← large F0 glyph
                // (blank) ← guard zone line 1
                // (blank) ← guard zone line 2
                Component stickerBlock = Component.text()
                        .append(displayName)
                        .append(Component.text(": "))
                        .append(Component.newline()).append(Component.text(" "))
                        .append(Component.newline()).append(Component.text(" "))
                        .append(Component.newline()).append(Component.text(" "))
                        .append(Component.newline()).append(Component.text(" "))
                        .append(ctx.bedrockGlyph)
                        .append(Component.newline()).append(Component.text(" "))
                        .append(Component.newline()).append(Component.text(" "))
                        .append(Component.newline()).append(Component.text(" "))
                        .build();
                viewer.sendMessage(stickerBlock);

            } else {
                // ── SINGLE-MESSAGE for all other cases ────────────────────────────────
                // Bedrock inline | Java (loaded/unloaded) → normal per-viewer render.
                Component messageContent = (isBedrock && !bedrockPackDeclined) ? ctx.bedrockTransformed
                        : !isLoaded ? ctx.fallbackTransformed
                                : ctx.javaTransformed;
                Component rendered = finalRenderer.render(sender, displayName, messageContent, viewer);
                viewer.sendMessage(rendered);
            }
        }

        // Console: always clean text so server logs are readable and not spammed with blank padding lines.
        try {
            Component consoleMsg = finalRenderer.render(
                    sender, displayName, Component.text(ctx.originalText), org.bukkit.Bukkit.getConsoleSender());
            org.bukkit.Bukkit.getConsoleSender().sendMessage(consoleMsg);
        } catch (Exception ignored) {
            /* some renderers reject non-Player audiences */ }
    }

    // Data holder for all pre-built sticker message variants.
    private static final class StickerRenderContext {
        final Component javaTransformed;
        final Component bedrockTransformed; // inline Bedrock (E0/E1 small glyph)
        final Component fallbackTransformed;
        final Component bedrockGlyph; // standalone Bedrock (large F0 glyph, sent separately)
        final boolean isStandalone; // true when the entire message is just one sticker code
        final String originalText;
        final List<Sticker> stickers;

        StickerRenderContext(Component j, Component b, Component f, Component g, boolean standalone,
                             String originalText, List<Sticker> stickers) {
            this.javaTransformed = j;
            this.bedrockTransformed = b;
            this.fallbackTransformed = f;
            this.bedrockGlyph = g;
            this.isStandalone = standalone;
            this.originalText = originalText;
            this.stickers = stickers;
        }
    }

    private Component buildDecoratedMessage(String text, List<StickerMatch> matches, boolean isBedrock) {
        TextComponent.Builder builder = Component.text();
        int lastIndex = 0;

        boolean isStandalone = matches.size() == 1
                && matches.get(0).sticker.isSticker()
                && text.trim().equals(matches.get(0).code);

        if (isBedrock && isStandalone && !matches.isEmpty()) {
            // Bedrock standalone is now handled via the two-message approach in
            // onAsyncChatMonitor.
            // buildDecoratedMessage is called for Bedrock inline only;
            // for standalone we return empty so the body of message 1 is blank.
            return Component.empty();
        }

        for (StickerMatch match : matches) {
            if (match.start > lastIndex) {
                builder.append(Component.text(text.substring(lastIndex, match.start)));
            }

            if (isBedrock) {
                // Bedrock inline: Standard compact glyph (glyph_E0/E1) with tap-to-inspect
                String glyph = match.sticker.getUnicode();
                TextComponent.Builder bInline = Component.text().content(glyph);
                if (plugin.getConfig().getBoolean("floating-stickers.bedrock-click-inspect", true)) {
                    bInline.clickEvent(ClickEvent.runCommand("/sticker info " + match.sticker.getId()));
                }
                builder.append(bInline);
            } else {
                // Java: Full HD font unicode glyph with hover and click interactions
                Component stickerComponent = createStickerComponent(match.sticker, isStandalone && match.sticker.isSticker());
                builder.append(stickerComponent);
            }

            lastIndex = match.end;
        }

        if (lastIndex < text.length()) {
            builder.append(Component.text(text.substring(lastIndex)));
        }

        // Expand vertical spacing so large standalone stickers don't overlap text lines
        // below (Java Edition) - ONLY for actual stickers, NEVER for emojis!
        if (isStandalone && !matches.isEmpty() && !isBedrock) {
            Sticker standaloneSticker = matches.get(0).sticker;
            Component hoverComp = buildHoverComponent(standaloneSticker);
            ClickEvent clickEv = buildClickEvent(standaloneSticker);

            int standalonePad = Math.max(6, standaloneSticker.getNewlinePadding());
            for (int p = 0; p < standalonePad; p++) {
                builder.append(Component.newline());
                TextComponent.Builder hitline = Component.text().content("                              ");
                if (plugin.getConfigManager().isHoverTooltipEnabled() && hoverComp != null) {
                    hitline.hoverEvent(HoverEvent.showText(hoverComp));
                }
                if (clickEv != null) {
                    hitline.clickEvent(clickEv);
                }
                builder.append(hitline.build());
            }
        } else if (!isStandalone && !isBedrock) {
            int maxPadding = 0;
            for (StickerMatch match : matches) {
                if (match.sticker.isSticker()) {
                    int pad = match.sticker.getNewlinePadding();
                    if (pad > maxPadding) {
                        maxPadding = pad;
                    }
                }
            }
            for (int p = 0; p < maxPadding; p++) {
                builder.append(Component.newline());
            }
        }

        return builder.build();
    }

    private Component buildFallbackMessage(String text, List<StickerMatch> matches) {
        TextComponent.Builder builder = Component.text();
        int lastIndex = 0;

        for (StickerMatch match : matches) {
            if (match.start > lastIndex) {
                builder.append(Component.text(text.substring(lastIndex, match.start)));
            }

            if (match.sticker.isEmoji() && match.sticker.getFallbackChar() != null && !match.sticker.getFallbackChar().isEmpty()) {
                // EMOJI ZERO-PACK FALLBACK: Clean native UTF-8 Unicode character (🔥, 💀, ❤️, etc.)
                TextComponent.Builder eb = Component.text().content(match.sticker.getFallbackChar());
                if (plugin.getConfigManager().isHoverTooltipEnabled()) {
                    Component hoverComp = buildHoverComponent(match.sticker);
                    if (hoverComp != null) {
                        eb.hoverEvent(HoverEvent.showText(hoverComp));
                    }
                }
                ClickEvent clickAction = buildClickEvent(match.sticker);
                if (clickAction != null) {
                    eb.clickEvent(clickAction);
                }
                builder.append(eb.build());
            } else {
                // STICKER FALLBACK: High aesthetic text badge
                Component badge = ColorUtil
                        .parse("<gradient:#FF8C00:#FFD700><b>[✦ " + match.sticker.getName() + " ✦]</b></gradient>")
                        .hoverEvent(HoverEvent.showText(plugin.getLanguageManager().getMessageWithoutPrefix(null, "pack-fallback-badge-hover", Collections.singletonMap("name", match.sticker.getName()))))
                        .clickEvent(ClickEvent.runCommand("/sticker pack"));
                builder.append(badge);
            }

            lastIndex = match.end;
        }

        if (lastIndex < text.length()) {
            builder.append(Component.text(text.substring(lastIndex)));
        }

        return builder.build();
    }

    public Component createStickerComponent(Sticker sticker, boolean isStandalone) {
        TextComponent.Builder stickerBuilder = Component.text();

        String displayGlyph;
        if (isStandalone && !sticker.getLargeUnicode().isEmpty()) {
            displayGlyph = sticker.getLargeUnicode();
        } else if (!sticker.getUnicode().isEmpty()) {
            displayGlyph = sticker.getUnicode();
        } else {
            displayGlyph = sticker.getCode();
        }
        stickerBuilder.content(displayGlyph);

        if (plugin.getConfigManager().isHoverTooltipEnabled()) {
            Component hoverComp = buildHoverComponent(sticker);
            if (hoverComp != null) {
                stickerBuilder.hoverEvent(HoverEvent.showText(hoverComp));
            }
        }

        ClickEvent clickAction = buildClickEvent(sticker);
        if (clickAction != null) {
            stickerBuilder.clickEvent(clickAction);
        }

        return stickerBuilder.build();
    }

    private Component buildBedrockBadge(Sticker sticker) {
        // Extract clean text from sticker name
        String plainName = ColorUtil.toPlainText(ColorUtil.parse(sticker.getName())).trim();
        if (plainName.isEmpty()) {
            plainName = sticker.getId();
        }
        // Clean badge: [Cat Vibe] — simple, no pipe separators
        String badgeText = "<gold>[</gold><yellow>" + plainName + "</yellow><gold>]</gold>";
        return ColorUtil.parse(badgeText);
    }

    private Component buildHoverComponent(Sticker sticker) {
        return buildHoverComponent(null, sticker);
    }

    private Component buildHoverComponent(Player sender, Sticker sticker) {
        TextComponent.Builder hoverBuilder = Component.text();
        List<String> lines = plugin.getLanguageManager() != null ?
                plugin.getLanguageManager().getLocalizedHoverText(sender, sticker) : sticker.getHoverText();
        if (lines == null || lines.isEmpty()) {
            String name = plugin.getLanguageManager() != null ?
                    plugin.getLanguageManager().getLocalizedItemName(sender, sticker) : sticker.getName();
            hoverBuilder.append(ColorUtil.parse(name + " <gray>(" + sticker.getCode() + ")</gray>"));
        } else {
            for (int i = 0; i < lines.size(); i++) {
                hoverBuilder.append(ColorUtil.parse(lines.get(i)));
                if (i < lines.size() - 1) {
                    hoverBuilder.append(Component.newline());
                }
            }
        }
        return hoverBuilder.build();
    }

    private ClickEvent buildClickEvent(Sticker sticker) {
        String clickAction = plugin.getConfigManager().getClickAction();
        if ("SUGGEST_COMMAND".equalsIgnoreCase(clickAction)) {
            return ClickEvent.suggestCommand(sticker.getCode());
        } else if ("RUN_COMMAND".equalsIgnoreCase(clickAction)) {
            return ClickEvent.runCommand("/sticker");
        }
        return null;
    }

    private void playStickerSound(Player sender) {
        String soundKey = plugin.getConfigManager().getSoundName();
        float vol = plugin.getConfigManager().getSoundVolume();
        float pitch = plugin.getConfigManager().getSoundPitch();

        for (Player target : plugin.getServer().getOnlinePlayers()) {
            if (plugin.isSoundEnabled(target.getUniqueId())) {
                SoundUtil.playSound(target, vol, pitch, soundKey, "BLOCK_NOTE_BLOCK_CHIME", "BLOCK_NOTE_CHIME", "NOTE_CHIME");
            }
        }
    }

    public boolean toggleSound(UUID uuid) {
        return plugin.toggleSound(uuid);
    }

    public boolean isSoundEnabled(UUID uuid) {
        return plugin.isSoundEnabled(uuid);
    }

    private static class StickerMatch {
        final int start;
        final int end;
        final String code;
        final Sticker sticker;

        StickerMatch(int start, int end, String code, Sticker sticker) {
            this.start = start;
            this.end = end;
            this.code = code;
            this.sticker = sticker;
        }
    }
}
