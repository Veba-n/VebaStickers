package com.veba.sticker.command;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.gui.EmojiMenu;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Handles /emoji, /emojis, /e player commands.
 */
public class EmojiCommand implements CommandExecutor, TabCompleter {

    private final StickerPlugin plugin;

    public EmojiCommand(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "emoji-cmd.only-players"));
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0) {
            new EmojiMenu(plugin, player, null, 0).open();
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "gui":
            case "menu":
            case "vitrin":
            case "all":
            case "tum":
                new EmojiMenu(plugin, player, null, 0).open();
                return true;

            case "send":
            case "gonder":
                if (args.length < 2) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.send-usage"));
                    return true;
                }
                String emojiId = args[1].trim();
                Sticker targetEmoji = plugin.getStickerManager().resolveEmoji(emojiId);
                if (targetEmoji == null) {
                    Map<String, String> notFoundParams = new HashMap<>();
                    notFoundParams.put("name", emojiId);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-not-found", notFoundParams));
                    return true;
                }
                if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                    player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
                    return true;
                }
                if (!plugin.getPermissionManager().canUseSticker(player, targetEmoji)) {
                    Map<String, String> permPh = new HashMap<>();
                    permPh.put("sticker", targetEmoji.getCode());
                    permPh.put("permission", targetEmoji.getPermission() != null && !targetEmoji.getPermission().isEmpty()
                            ? targetEmoji.getPermission() : "vebastickers.use");
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", permPh));
                    return true;
                }
                player.chat(targetEmoji.getCode());
                return true;

            case "search":
            case "ara":
            case "bul":
                if (args.length < 2) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.search-usage"));
                    return true;
                }
                String q = args[1].toLowerCase();
                List<Sticker> matches = plugin.getStickerManager().getAllEmojis().stream()
                        .filter(e -> {
                            String localized = plugin.getLanguageManager().getLocalizedItemName(player, e).toLowerCase();
                            return e.getId().contains(q) || e.getCode().contains(q) || e.getName().toLowerCase().contains(q) || localized.contains(q);
                        })
                        .collect(Collectors.toList());

                if (matches.isEmpty()) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.search-no-match",
                            Collections.singletonMap("query", q)));
                    return true;
                }
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.search-header",
                        Collections.singletonMap("count", String.valueOf(matches.size()))));
                Component clickHint = plugin.getLanguageManager().getMessage(player, "emoji-cmd.search-click-hint");
                for (Sticker emoji : matches) {
                    String localizedName = plugin.getLanguageManager().getLocalizedItemName(player, emoji);
                    Component line = Component.text()
                            .append(ColorUtil.parse(" <gray>• </gray>"))
                            .append(ColorUtil.parse("<gold>" + localizedName + "</gold> "))
                            .append(ColorUtil.parse("<aqua>" + emoji.getCode() + "</aqua> "))
                            .append(Component.text(emoji.getFallbackChar()))
                            .clickEvent(ClickEvent.suggestCommand(emoji.getCode()))
                            .hoverEvent(HoverEvent.showText(clickHint))
                            .build();
                    player.sendMessage(line);
                }
                return true;

            case "list":
            case "liste":
                List<Sticker> allEmojis = plugin.getStickerManager().getAllEmojis();
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.list-header",
                        Collections.singletonMap("count", String.valueOf(allEmojis.size()))));
                net.kyori.adventure.text.TextComponent.Builder listBuilder = Component.text();
                for (int i = 0; i < allEmojis.size(); i++) {
                    Sticker em = allEmojis.get(i);
                    String localizedName = plugin.getLanguageManager().getLocalizedItemName(player, em);
                    Component item = Component.text(em.getCode() + " ")
                            .clickEvent(ClickEvent.suggestCommand(em.getCode()))
                            .hoverEvent(HoverEvent.showText(ColorUtil.parse("<yellow>" + localizedName + " (" + em.getFallbackChar() + ")</yellow>")));
                    listBuilder.append(item);
                }
                player.sendMessage(listBuilder.build());
                return true;

            case "help":
            case "yardim":
            default:
                // If sub is an emoji category name, open that category
                com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(sub);
                if (cat != null && plugin.getStickerManager().getEmojiCategories().contains(cat)) {
                    new EmojiMenu(plugin, player, sub, 0).open();
                    return true;
                }

                // Direct emoji sending shortcut (e.g. /e smile or /emoji :smile:)
                Sticker directEmoji = plugin.getStickerManager().resolveEmoji(sub);
                if (directEmoji != null) {
                    if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                        player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
                        return true;
                    }
                    if (!plugin.getPermissionManager().canUseSticker(player, directEmoji)) {
                        Map<String, String> ph = Collections.singletonMap("sticker", directEmoji.getCode());
                        player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", ph));
                        return true;
                    }
                    player.chat(directEmoji.getCode());
                    return true;
                }

                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-header"));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-gui"));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-send"));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-search"));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-list"));
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "emoji-cmd.help-cat"));
                return true;
        }
    }

    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("gui", "search", "list", "send", "help"));
            for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getEmojiCategories()) {
                subs.add(c.getId());
            }
            String prefix = args[0].toLowerCase();
            if (sender instanceof Player) {
                Player p = (Player) sender;
                if (p.isOp() || p.hasPermission("sticker.admin") || p.hasPermission("sticker.use.*")) {
                    subs.addAll(plugin.getStickerManager().getCachedAllEmojiIdsAndCodes());
                } else {
                    for (Sticker em : plugin.getStickerManager().getAllEmojis()) {
                        boolean matchId = em.getId().toLowerCase().startsWith(prefix);
                        boolean matchCode = em.getLowerCode().startsWith(prefix);
                        if ((matchId || matchCode) && plugin.getPermissionManager().canUseSticker(p, em)) {
                            if (matchId) subs.add(em.getId());
                            if (matchCode) subs.add(em.getCode());
                        }
                    }
                }
            }
            List<String> matches = new ArrayList<>();
            for (String s : subs) {
                if (s.toLowerCase().startsWith(prefix)) {
                    matches.add(s);
                }
            }
            return matches;
        }

        if (args.length == 2 && ("send".equalsIgnoreCase(args[0]) || "gonder".equalsIgnoreCase(args[0]))) {
            String prefix = args[1].toLowerCase();
            List<String> options = new ArrayList<>();
            Player p = sender instanceof Player ? (Player) sender : null;
            boolean isAll = p == null || p.isOp() || p.hasPermission("sticker.admin") || p.hasPermission("sticker.use.*");
            if (isAll) {
                for (String token : plugin.getStickerManager().getCachedAllEmojiIdsAndCodes()) {
                    if (token.toLowerCase().startsWith(prefix)) {
                        options.add(token);
                    }
                }
            } else {
                for (Sticker em : plugin.getStickerManager().getAllEmojis()) {
                    boolean matchId = em.getId().toLowerCase().startsWith(prefix);
                    boolean matchCode = em.getLowerCode().startsWith(prefix);
                    if ((matchId || matchCode) && plugin.getPermissionManager().canUseSticker(p, em)) {
                        if (matchId) options.add(em.getId());
                        if (matchCode) options.add(em.getCode());
                    }
                }
            }
            return options;
        }

        if (args.length == 2 && ("search".equalsIgnoreCase(args[0]) || "ara".equalsIgnoreCase(args[0]))) {
            String prefix = args[1].toLowerCase();
            List<String> result = new ArrayList<>();
            for (Sticker em : plugin.getStickerManager().getAllEmojis()) {
                if (em.getId().toLowerCase().startsWith(prefix)) {
                    result.add(em.getId());
                }
            }
            return result;
        }

        return Collections.emptyList();
    }
}
