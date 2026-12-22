package com.veba.sticker.command;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.gui.StickerMenu;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class StickerCommand implements CommandExecutor, TabCompleter {

    private final StickerPlugin plugin;

    public StickerCommand(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "only-players"));
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0) {
            if (!player.hasPermission("sticker.gui")) {
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "no-permission"));
                return true;
            }

            if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(player)) {
                if (plugin.getGeyserHook().openBedrockMainMenu(player)) {
                    return true;
                }
            }
            new StickerMenu(plugin, player, null, 0).open();
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "book":
            case "kitap":
                new com.veba.sticker.gui.StickerBookMenu(plugin, player).open();
                return true;

            case "katalog":
            case "whatsapp":
            case "mode":
            case "style":
            case "tarz":
                if (args.length >= 2) {
                    String chosen = args[1].toUpperCase();
                    if ("CHEST".equals(chosen) || "GALLERY".equals(chosen) || "GRID".equals(chosen)) {
                        chosen = "GRID";
                    } else if ("MEGA".equals(chosen) || "VITRIN".equals(chosen)) {
                        chosen = "MEGA";
                    }
                    if ("MEGA".equals(chosen) || "GRID".equals(chosen)) {
                        plugin.getPlayerDataManager().setMenuPreference(player.getUniqueId(), chosen);
                        String modeLabel = "MEGA".equals(chosen)
                                ? plugin.getLanguageManager().getRawMessage(player, "menu-mode-mega-label", "3x3 Mega Showcase Mode")
                                : plugin.getLanguageManager().getRawMessage(player, "menu-mode-grid-label", "28-Slot Compact Gallery Mode");
                        Map<String, String> p = Collections.singletonMap("mode", modeLabel);
                        player.sendMessage(plugin.getLanguageManager().getMessage(player, "menu-mode-set", p));
                        new StickerMenu(plugin, player, null, 0).open();
                        return true;
                    }
                }
                String current = plugin.getPlayerDataManager().getMenuPreference(player.getUniqueId());
                String next = "MEGA".equalsIgnoreCase(current) ? "GRID" : "MEGA";
                plugin.getPlayerDataManager().setMenuPreference(player.getUniqueId(), next);
                String modeLabel = "MEGA".equals(next)
                        ? plugin.getLanguageManager().getRawMessage(player, "menu-mode-mega-label", "3x3 Mega Showcase Mode")
                        : plugin.getLanguageManager().getRawMessage(player, "menu-mode-grid-label", "28-Slot Compact Gallery Mode");
                Map<String, String> p = Collections.singletonMap("mode", modeLabel);
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "menu-mode-set", p));
                new StickerMenu(plugin, player, null, 0).open();
                return true;
            case "form":
            case "mobile":
            case "bedrock":
                if (plugin.getGeyserHook() != null && plugin.getGeyserHook().openBedrockMainMenu(player)) {
                    return true;
                }
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "menu-mode-mobile-notice"));
                new StickerMenu(plugin, player, null, 0).open();
                return true;

            case "remove-cache":
            case "removecache":
            case "clearcache":
            case "clear-cache":
            case "purge-cache":
            case "purgecache":
                if (!player.hasPermission("sticker.admin")) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "no-permission"));
                    return true;
                }
                if (args.length >= 2) {
                    if ("all".equalsIgnoreCase(args[1])) {
                        plugin.getResourcePackManager().purgeCacheAndPrompt(player, null, true);
                    } else {
                        Player target = org.bukkit.Bukkit.getPlayer(args[1]);
                        if (target != null) {
                            plugin.getResourcePackManager().purgeCacheAndPrompt(player, target, false);
                        } else {
                            org.bukkit.OfflinePlayer off = org.bukkit.Bukkit.getOfflinePlayer(args[1]);
                            if (off != null && (off.hasPlayedBefore() || off.getName() != null)) {
                                plugin.getPlayerDataManager().resetPackPrompt(off.getUniqueId());
                                player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>" + (off.getName() != null ? off.getName() : args[1]) + "</b>'s preferences were reset. Setup menu will open when they join.</green>"));
                            } else {
                                player.sendMessage(plugin.getLanguageManager().getMessage(player, "player-not-found"));
                            }
                        }
                    }
                } else {
                    plugin.getResourcePackManager().purgeCacheAndPrompt(player, player, false);
                }
                return true;

            case "reload":
            case "rl":
                if (!player.hasPermission("sticker.admin")) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "no-permission"));
                    return true;
                }
                plugin.reloadAll();
                plugin.getCooldownManager().clearAll();
                for (Player onlinePlayer : org.bukkit.Bukkit.getOnlinePlayers()) {
                    plugin.getResourcePackManager().sendPack(onlinePlayer, true);
                }
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-reload-success"));
                return true;

            case "gui":
            case "chest":
            case "sandik":
            case "all":
            case "tum":
                new StickerMenu(plugin, player, null, 0).open();
                return true;

            case "fav":
            case "favorites":
            case "favoriler":
                new StickerMenu(plugin, player, "favorites", 0).open();
                return true;

            case "recent":
            case "recents":
            case "son":
                new StickerMenu(plugin, player, "recents", 0).open();
                return true;

            case "search":
            case "ara":
                if (args.length < 2) {
                    plugin.getSearchPromptManager().startSearch(player);
                    return true;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < args.length; i++) {
                    if (i > 1) sb.append(" ");
                    sb.append(args[i]);
                }
                String query = sb.toString().trim().toLowerCase();
                new StickerMenu(plugin, player, "search:" + query, 0).open();
                return true;

            case "cancelsearch":
            case "arama-iptal":
                plugin.getSearchPromptManager().cancelSearch(player);
                return true;

            case "toggle":
                boolean state = plugin.toggleSound(player.getUniqueId());
                player.sendMessage(plugin.getLanguageManager().getMessage(player, state ? "toggle-enabled" : "toggle-disabled"));
                return true;

            case "send":
                if (args.length < 2) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "help-cmd-send", Collections.singletonMap("label", label)));
                    return true;
                }

                String identifier = args[1].trim();
                Sticker sticker = plugin.getStickerManager().resolveSticker(identifier);

                if (sticker == null) {
                    Map<String, String> notFoundParams = new HashMap<>();
                    notFoundParams.put("name", identifier);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-not-found", notFoundParams));
                    return true;
                }

                // Security: Prevent banned players from triggering sticker via command
                if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                    com.veba.sticker.manager.PlayerDataManager.BanInfo ban = plugin.getPlayerDataManager().getBanInfo(player.getUniqueId());
                    String reason = ban != null ? ban.reason : plugin.getLanguageManager().getRawMessage(player, "ban-default-reason", "Inappropriate usage");
                    long rem = ban != null ? ban.getRemainingMinutes() : -1;
                    String timeText = rem > 0 ? plugin.getLanguageManager().getRawMessage(player, "ban-time-minutes", "{minutes} minutes").replace("{minutes}", String.valueOf(rem))
                            : (rem == -1 ? plugin.getLanguageManager().getRawMessage(player, "ban-time-permanent", "Permanent")
                            : plugin.getLanguageManager().getRawMessage(player, "ban-time-expired", "Expired"));
                    Map<String, String> bPh = new HashMap<>();
                    bPh.put("reason", reason);
                    bPh.put("time", timeText);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "banned-message", bPh));
                    return true;
                }

                // Security: Verify permissions
                if (!plugin.getPermissionManager().canUseSticker(player, sticker)) {
                    Map<String, String> permPh = new HashMap<>();
                    permPh.put("sticker", sticker.getCode());
                    permPh.put("permission", sticker.getPermission() != null && !sticker.getPermission().isEmpty()
                            ? sticker.getPermission() : ("vebastickers.pack." + sticker.getCategory().toLowerCase()));
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", permPh));
                    return true;
                }

                player.chat(sticker.getCode());
                return true;

            case "pack":
            case "rp":
            case "indir":
            case "resourcepack":
                if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(player)) {
                    plugin.getGeyserHook().openBedrockPackPrompt(player);
                    return true;
                }
                new com.veba.sticker.gui.PackPromptMenu(plugin, player).open();
                return true;

            case "lang":
            case "language":
            case "dil":
                if (args.length < 2 || "gui".equalsIgnoreCase(args[1]) || "menu".equalsIgnoreCase(args[1])) {
                    new com.veba.sticker.gui.LanguageMenu(plugin, player, false).open();
                    return true;
                }

                if ("list".equalsIgnoreCase(args[1])) {
                    String cur = plugin.getLanguageManager().getPlayerLanguage(player).toUpperCase();
                    Set<String> avail = plugin.getLanguageManager().getAvailableLanguages();
                    String langsStr = String.join(", ", avail).toUpperCase();
                    Map<String, String> langParams = new HashMap<>();
                    langParams.put("langs", langsStr);
                    langParams.put("current", cur + " (" + com.veba.sticker.manager.LanguageManager.getDisplayName(cur) + ")");
                    langParams.put("label", label);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "lang-list-header", langParams));
                    player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "lang-list-current", langParams));
                    return true;
                }

                String rawInput = args[1];
                String targetLang = com.veba.sticker.manager.LanguageManager.matchLanguageCode(rawInput);
                if (!plugin.getLanguageManager().getAvailableLanguages().contains(targetLang)) {
                    Map<String, String> langErr = new HashMap<>();
                    langErr.put("lang", rawInput.toUpperCase());
                    langErr.put("langs", String.join(", ", plugin.getLanguageManager().getAvailableLanguages()).toUpperCase());
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "admin-lang-invalid", langErr));
                    return true;
                }

                plugin.getLanguageManager().setPlayerLanguage(player.getUniqueId(), targetLang);
                Map<String, String> langOk = new HashMap<>();
                langOk.put("lang", com.veba.sticker.manager.LanguageManager.getFlag(targetLang) + " " + com.veba.sticker.manager.LanguageManager.getDisplayName(targetLang) + " [" + targetLang.toUpperCase() + "]");
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "player-lang-set", langOk));
                return true;

            case "inspect":
            case "info":
            case "detay":
                if (args.length < 2) {
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "help-cmd-info", Collections.singletonMap("label", label)));
                    return true;
                }
                String inspectId = args[1].toLowerCase();
                Sticker targetSticker = plugin.getStickerManager().getStickerById(inspectId);
                if (targetSticker == null) {
                    targetSticker = plugin.getStickerManager().getStickerByCode(inspectId);
                }
                if (targetSticker == null) {
                    Map<String, String> ph = new HashMap<>();
                    ph.put("name", inspectId);
                    player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-not-found", ph));
                    return true;
                }

                // If Bedrock player, open rich touch Form
                if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(player)) {
                    if (plugin.getGeyserHook().openBedrockStickerDetails(player, targetSticker)) {
                        return true;
                    }
                }

                // Java player: send interactive chat card
                boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, targetSticker);
                int usage = plugin.getPlayerDataManager().getUsageCount(targetSticker.getId());

                Map<String, String> cardPh = new HashMap<>();
                cardPh.put("name", plugin.getLanguageManager().getLocalizedItemName(player, targetSticker));
                cardPh.put("code", targetSticker.getCode());
                cardPh.put("category", plugin.getLanguageManager().getLocalizedCategoryName(player, targetSticker.getCategory()));
                cardPh.put("usages", String.valueOf(usage));
                String unlockedLabel = plugin.getLanguageManager().getRawMessage(player, "gui.unlocked-status", "<green>✔ Unlocked</green>");
                String lockedLabel = plugin.getLanguageManager().getRawMessage(player, "gui.locked-title", "<red>🔒 Locked</red>");
                cardPh.put("status", hasPerm ? unlockedLabel : lockedLabel);

                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-header"));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-title", cardPh));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-line1", cardPh));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-line2", cardPh));
                if (hasPerm) {
                    player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-send", cardPh));
                }
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "info-card-header"));
                return true;

            case "help":
            default:
                // If sub is a sticker category name, open that category tab directly
                com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(sub);
                if (cat != null && plugin.getStickerManager().getStickerCategories().contains(cat)) {
                    new StickerMenu(plugin, player, sub, 0).open();
                    return true;
                }

                // Direct sticker sending shortcut (e.g. /s happy_cat or /s :happy_cat:)
                Sticker directSticker = plugin.getStickerManager().resolveSticker(sub);
                if (directSticker != null) {
                    if (plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
                        player.sendMessage(plugin.getLanguageManager().getBannedMessage(player));
                        return true;
                    }

                    if (!plugin.getPermissionManager().canUseSticker(player, directSticker)) {
                        Map<String, String> permPh = new HashMap<>();
                        permPh.put("sticker", directSticker.getCode());
                        permPh.put("permission", directSticker.getPermission() != null && !directSticker.getPermission().isEmpty()
                                ? directSticker.getPermission() : ("vebastickers.pack." + directSticker.getCategory().toLowerCase()));
                        player.sendMessage(plugin.getLanguageManager().getMessage(player, "sticker-no-permission", permPh));
                        return true;
                    }

                    player.chat(directSticker.getCode());
                    return true;
                }

                Map<String, String> hl = Collections.singletonMap("label", label);
                player.sendMessage(plugin.getLanguageManager().getMessage(player, "help-header"));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-main", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-book", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-mode", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-lang", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-search", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-info", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-fav", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-recent", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-send", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-pack", hl));
                player.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(player, "help-cmd-toggle", hl));
                return true;
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }

        Player player = (Player) sender;

        if (args.length == 1) {
            List<String> sub = new ArrayList<>(Arrays.asList("book", "mode", "lang", "search", "fav", "recent", "send", "info", "pack", "toggle", "help"));
            if (player.hasPermission("sticker.admin")) {
                sub.add("remove-cache");
                sub.add("reload");
            }
            for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getStickerCategories()) {
                sub.add(c.getId());
            }
            String prefix = args[0].toLowerCase();
            if (player.isOp() || player.hasPermission("sticker.admin") || player.hasPermission("sticker.use.*")) {
                sub.addAll(plugin.getStickerManager().getCachedAllStickerIdsAndCodes());
            } else {
                for (Sticker s : plugin.getStickerManager().getAllStickersOnly()) {
                    boolean matchId = s.getId().toLowerCase().startsWith(prefix);
                    boolean matchCode = s.getLowerCode().startsWith(prefix);
                    if ((matchId || matchCode) && plugin.getPermissionManager().canUseSticker(player, s)) {
                        if (matchId) sub.add(s.getId());
                        if (matchCode) sub.add(s.getCode());
                    }
                }
            }
            List<String> matches = new ArrayList<>();
            for (String s : sub) {
                if (s.toLowerCase().startsWith(prefix)) {
                    matches.add(s);
                }
            }
            return matches;
        }

        if (args.length == 2 && ("lang".equalsIgnoreCase(args[0]) || "language".equalsIgnoreCase(args[0]) || "dil".equalsIgnoreCase(args[0]))) {
            List<String> result = new ArrayList<>(plugin.getLanguageManager().getAvailableLanguages());
            result.add("gui");
            result.add("list");
            return result;
        }

        if (args.length == 2 && ("mode".equalsIgnoreCase(args[0]) || "style".equalsIgnoreCase(args[0]) || "tarz".equalsIgnoreCase(args[0]))) {
            return Arrays.asList("mega", "grid", "gallery");
        }

        if (args.length == 2 && ("send".equalsIgnoreCase(args[0]) || "info".equalsIgnoreCase(args[0]) || "inspect".equalsIgnoreCase(args[0]) || "detay".equalsIgnoreCase(args[0]))) {
            String prefix = args[1].toLowerCase();
            List<String> result = new ArrayList<>();
            boolean isAllPerm = player.isOp() || player.hasPermission("sticker.admin") || player.hasPermission("sticker.use.*") || !"send".equalsIgnoreCase(args[0]);
            if (isAllPerm) {
                for (String token : plugin.getStickerManager().getCachedAllStickerIdsAndCodes()) {
                    if (token.toLowerCase().startsWith(prefix)) {
                        result.add(token);
                    }
                }
            } else {
                for (Sticker sticker : plugin.getStickerManager().getAllStickersOnly()) {
                    boolean matchId = sticker.getId().toLowerCase().startsWith(prefix);
                    boolean matchCode = sticker.getLowerCode().startsWith(prefix);
                    if ((matchId || matchCode) && plugin.getPermissionManager().canUseSticker(player, sticker)) {
                        if (matchId) result.add(sticker.getId());
                        if (matchCode) result.add(sticker.getCode());
                    }
                }
            }
            return result;
        }

        if (args.length == 2 && player.hasPermission("sticker.admin") && ("remove-cache".equalsIgnoreCase(args[0]) || "removecache".equalsIgnoreCase(args[0]) || "clearcache".equalsIgnoreCase(args[0]) || "clear-cache".equalsIgnoreCase(args[0]))) {
            List<String> options = new ArrayList<>();
            if ("all".startsWith(args[1].toLowerCase())) {
                options.add("all");
            }
            for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    options.add(p.getName());
                }
            }
            return options;
        }

        return Collections.emptyList();
    }
}
