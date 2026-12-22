package com.veba.sticker.command;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerSizeProfile;
import com.veba.sticker.util.ColorUtil;
import com.veba.sticker.util.ServerVersion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;

public class StickerAdminCommand implements CommandExecutor, TabCompleter {

    private final StickerPlugin plugin;

    public StickerAdminCommand(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("sticker.admin")) {
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "no-permission"));
            return true;
        }

        if (args.length == 0) {
            if (sender instanceof Player) {
                new com.veba.sticker.gui.AdminMenu(plugin, (Player) sender).open();
                return true;
            }
            sendHelp(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "gui":
            case "menu":
            case "dashboard":
            case "panel":
                if (sender instanceof Player) {
                    new com.veba.sticker.gui.AdminMenu(plugin, (Player) sender).open();
                } else {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-only-players-gui"));
                }
                return true;

            case "welcome":
            case "book":
            case "guide":
                if (sender instanceof Player) {
                    plugin.getSetupManager().openWelcomeBook((Player) sender);
                } else {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-only-players-command"));
                }
                return true;

            case "setup":
            case "wizard":
            case "quicksetup":
                if (sender instanceof Player) {
                    new com.veba.sticker.gui.SetupWizardMenu(plugin, (Player) sender).open();
                } else {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-only-players-command"));
                }
                return true;

            case "purge":
                if (args.length >= 2 && "defaults".equalsIgnoreCase(args[1])) {
                    plugin.getSetupManager().purgeAllDefaults(sender);
                } else {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " purge defaults</red>"));
                }
                return true;

            case "restore":
                if (args.length >= 2 && "defaults".equalsIgnoreCase(args[1])) {
                    plugin.getSetupManager().restoreAllDefaults(sender);
                } else {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " restore defaults</red>"));
                }
                return true;

            case "complete":
            case "dismiss":
                if (sender instanceof Player) {
                    plugin.getSetupManager().markSetupCompleted((Player) sender);
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-setup-completed"));
                } else {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-setup-completed"));
                }
                return true;

            case "toggleholo":
                boolean holo = plugin.getConfig().getBoolean("floating-stickers.enabled", true);
                plugin.getConfig().set("floating-stickers.enabled", !holo);
                plugin.saveConfig();
                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>3D Floating Stickers set to: <b>" + (!holo ? "ENABLED" : "DISABLED") + "</b></yellow>"));
                return true;

            case "import":
            case "downloadpack": {
                handleImportCommand(sender, label, args);
                return true;
            }

            case "importemojis":
            case "importemoji": {
                // /stickeradmin importemojis <url/gdrive> <category> [permission] [display_name]
                if (args.length < 3) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " importemojis <url/gdrive_link> <category_id> [permission] [display_name]</red>"));
                    return true;
                }
                String importUrl = args[1];
                String importCat = args[2].toLowerCase();
                String importPerm = args.length >= 4 && !args[3].equalsIgnoreCase("none") ? args[3] : ("vebastickers.pack." + importCat);
                String importDispName = args.length >= 5 ? String.join(" ", Arrays.copyOfRange(args, 4, args.length)) : null;

                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Downloading archive and processing emojis: <white>" + importUrl + "</white>...</yellow>"));

                plugin.getPackImportManager().importEmojisAsync(importUrl, importCat, importPerm, importDispName).thenAccept(res -> {
                    if (res.success) {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Successfully imported <white>" + res.importedCount + "</white> emojis into category <gold>" + res.category + "</gold> in " + res.elapsedTimeMs + "ms!</green>"));
                    } else {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Emoji import failed: " + res.errorMessage + "</red>"));
                    }
                });
                return true;
            }

            case "importimage":
            case "imgimport": {
                // /stickeradmin importimage <url> <stickerId> <category> [price] [currency] [displayName]
                if (args.length < 4) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " importimage <image_url> <sticker_id> <category> [price] [currency] [displayName]</red>"));
                    return true;
                }
                String imgUrl = args[1];
                String sId = args[2].toLowerCase();
                String cat = args[3].toLowerCase();
                double price = 0.0;
                String currency = "VAULT";
                if (args.length >= 5) {
                    try {
                        price = Double.parseDouble(args[4]);
                    } catch (NumberFormatException ignored) {}
                }
                if (args.length >= 6) {
                    currency = args[5].toUpperCase();
                }
                String dName = (args.length >= 7) ? String.join(" ", Arrays.copyOfRange(args, 6, args.length)) : null;

                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Downloading image from URL and creating sticker <white>" + sId + "</white>...</yellow>"));
                plugin.getPackImportManager().importSingleImageAsync(imgUrl, sId, cat, dName, "sticker.use." + sId, price, currency).thenAccept(res -> {
                    if (res.success) {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Sticker <yellow>" + sId + "</yellow> imported and added to pack <aqua>" + cat + "</aqua>! Pack synchronized.</green>"));
                    } else {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Import failed: " + res.errorMessage + "</red>"));
                    }
                });
                return true;
            }

            case "price": {
                // /stickeradmin price <sticker|pack> <id> <price> [currency]
                if (args.length < 4) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " price <sticker|pack> <id> <amount> [currency]</red>"));
                    return true;
                }
                String type = args[1].toLowerCase();
                String targetId = args[2].toLowerCase();
                double amount;
                try {
                    amount = Double.parseDouble(args[3]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Invalid price amount!</red>"));
                    return true;
                }
                String cur = args.length >= 5 ? args[4].toUpperCase() : "VAULT";

                if (plugin.getEconomyManager() == null) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Economy system not initialized.</red>"));
                    return true;
                }

                if ("sticker".equalsIgnoreCase(type)) {
                    plugin.getEconomyManager().setStickerPrice(targetId, amount, cur);
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Set price for sticker <yellow>" + targetId + "</yellow> to <gold>" + amount + " " + cur + "</gold>!</green>"));
                } else if ("pack".equalsIgnoreCase(type) || "category".equalsIgnoreCase(type)) {
                    plugin.getEconomyManager().setPackPrice(targetId, amount, cur);
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Set price for pack <yellow>" + targetId + "</yellow> to <gold>" + amount + " " + cur + "</gold>!</green>"));
                } else {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Type must be 'sticker' or 'pack'.</red>"));
                }
                return true;
            }

            case "economy": {
                if (plugin.getEconomyManager() != null) {
                    boolean next = !plugin.getEconomyManager().isEnabled();
                    plugin.getEconomyManager().setEnabled(next);
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gold>Sticker Economy is now: " + (next ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gold>"));
                }
                return true;
            }

            case "hologram":
            case "floating": {
                if (plugin.getFloatingStickerManager() != null) {
                    boolean next = !plugin.getFloatingStickerManager().isEnabled();
                    plugin.getFloatingStickerManager().setEnabled(next);
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gold>Floating Head Holograms are now: " + (next ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gold>"));
                }
                return true;
            }

            case "lang":
            case "language":
            case "dil": {
                if (args.length < 2 || "gui".equalsIgnoreCase(args[1]) || "menu".equalsIgnoreCase(args[1])) {
                    if (sender instanceof Player) {
                        new com.veba.sticker.gui.LanguageMenu(plugin, (Player) sender, true).open();
                        return true;
                    }
                    String cur = plugin.getLanguageManager().getServerLanguage().toUpperCase();
                    Set<String> avail = plugin.getLanguageManager().getAvailableLanguages();
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gold><b>Available Languages (16):</b></gold> <yellow>" + String.join(", ", avail).toUpperCase() + "</yellow>"));
                    sender.sendMessage(ColorUtil.parse("<gray>Active Server Language: <white>" + cur + " (" + com.veba.sticker.manager.LanguageManager.getDisplayName(cur) + ")</white>. Use <yellow>/" + label + " lang <code></yellow> to change.</gray>"));
                    return true;
                }

                if ("list".equalsIgnoreCase(args[1])) {
                    String cur = plugin.getLanguageManager().getServerLanguage().toUpperCase();
                    Set<String> avail = plugin.getLanguageManager().getAvailableLanguages();
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gold><b>Available Languages (16):</b></gold> <yellow>" + String.join(", ", avail).toUpperCase() + "</yellow>"));
                    sender.sendMessage(ColorUtil.parse("<gray>Active Server Language: <white>" + cur + " (" + com.veba.sticker.manager.LanguageManager.getDisplayName(cur) + ")</white>. Use <yellow>/" + label + " lang <code></yellow> to change.</gray>"));
                    return true;
                }

                String rawInput = args[1];
                String matchedLang = com.veba.sticker.manager.LanguageManager.matchLanguageCode(rawInput);
                if (!plugin.getLanguageManager().getAvailableLanguages().contains(matchedLang)) {
                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("lang", rawInput.toUpperCase());
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-lang-invalid", placeholders));
                    return true;
                }

                plugin.getLanguageManager().setServerLanguage(matchedLang);
                if (sender instanceof Player) {
                    plugin.getLanguageManager().setPlayerLanguage(((Player) sender).getUniqueId(), matchedLang);
                }
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("lang", com.veba.sticker.manager.LanguageManager.getFlag(matchedLang) + " " + com.veba.sticker.manager.LanguageManager.getDisplayName(matchedLang) + " [" + matchedLang.toUpperCase() + "]");
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-lang-set", placeholders));
                return true;
            }

            case "packperm":
            case "givepack":
            case "takepack": {
                boolean isGive = sub.contains("give");
                if (args.length < 3) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " " + sub + " <player> <category></red>"));
                    return true;
                }
                Player packTarget = Bukkit.getPlayer(args[1]);
                if (packTarget == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                    return true;
                }
                String packCat = args[2].toLowerCase();
                String packNode = "vebastickers.pack." + packCat;
                Map<String, String> packPh = new HashMap<>();
                packPh.put("pack", packCat);
                packPh.put("player", packTarget.getName());
                if (isGive) {
                    plugin.getPermissionManager().grantPermission(packTarget.getUniqueId(), packNode);
                    if (plugin.getPlayerDataManager() != null) {
                        plugin.getPlayerDataManager().addPurchasedPack(packTarget.getUniqueId(), packCat);
                    }
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-pack-granted", packPh));
                    packTarget.sendMessage(plugin.getLanguageManager().getMessage(packTarget, "admin-pack-unlocked-notify", packPh));
                } else {
                    plugin.getPermissionManager().revokePermission(packTarget.getUniqueId(), packNode);
                    if (plugin.getPlayerDataManager() != null) {
                        plugin.getPlayerDataManager().removePurchasedPack(packTarget.getUniqueId(), packCat);
                    }
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-pack-revoked", packPh));
                }
                if (plugin.getStickerManager() != null) {
                    plugin.getStickerManager().updatePlayerChatCompletions(packTarget);
                }
                return true;
            }
            case "update": {
                if (args.length >= 2 && "download".equalsIgnoreCase(args[1])) {
                    plugin.getUpdateChecker().downloadAndApplyUpdateAsync(sender);
                } else {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Checking GitHub for updates...</yellow>"));
                    plugin.getUpdateChecker().checkAsync().thenAccept(available -> {
                        com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                            if (available) {
                                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>New update found: <gold>v" + plugin.getUpdateChecker().getLatestVersion() + "</gold></green>"));
                                sender.sendMessage(ColorUtil.parse(" <click:run_command:'/" + label + " update download'><hover:show_text:'<green>Download & install now</green>'><gold><b>[⚡ Click to 1-Click Update]</b></gold></hover></click>"));
                                if (plugin.getUpdateChecker().getReleasePageUrl() != null) {
                                    sender.sendMessage(ColorUtil.parse(" <click:open_url:'" + plugin.getUpdateChecker().getReleasePageUrl() + "'><hover:show_text:'<aqua>View Release Notes</aqua>'><gray><u>[🔗 View Changelog on GitHub]</u></gray></hover></click>"));
                                }
                            } else {
                                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>VebaStickers is up to date (v" + plugin.getDescription().getVersion() + ").</green>"));
                            }
                        });
                    });
                }
                return true;
            }

            case "reload":
            case "rl":
                plugin.reloadAll();
                plugin.getCooldownManager().clearAll();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    plugin.getResourcePackManager().sendPack(p, true);
                }
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-reload-success"));
                return true;

            case "list":
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-list-header", Collections.singletonMap("count", String.valueOf(plugin.getStickerManager().getAllStickers().size()))));
                for (Sticker sticker : plugin.getStickerManager().getAllStickers()) {
                    String uCode = !sticker.getUnicode().isEmpty() ? sticker.getUnicode() : "[None]";
                    int usage = plugin.getPlayerDataManager().getUsageCount(sticker.getId());
                    sender.sendMessage(ColorUtil.parse(" <gray>•</gray> " + sticker.getName() + " <dark_gray>|</dark_gray> <white>" + sticker.getCode() + "</white> <dark_gray>|</dark_gray> <yellow>" + uCode + "</yellow> <dark_gray>|</dark_gray> <aqua>Usage: " + usage + "</aqua>"));
                }
                return true;

            case "info":
            case "inspect":
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " info <sticker_id></red>"));
                    return true;
                }
                String inspectId = args[1].toLowerCase();
                Sticker infoSticker = plugin.getStickerManager().getStickerById(inspectId);
                if (infoSticker == null) {
                    infoSticker = plugin.getStickerManager().getStickerByCode(inspectId);
                }
                if (infoSticker == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "sticker-not-found", Collections.singletonMap("name", inspectId)));
                    return true;
                }
                sender.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(sender, "admin-info-header"));
                sender.sendMessage(ColorUtil.parse(" <gold>Identifier (ID):</gold> <white>" + infoSticker.getId() + "</white>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Display Name:</gold> " + infoSticker.getName()));
                sender.sendMessage(ColorUtil.parse(" <gold>Chat Code:</gold> <yellow>" + infoSticker.getCode() + "</yellow>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Category:</gold> <aqua>" + infoSticker.getCategory() + "</aqua>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Permission:</gold> <green>" + (infoSticker.getPermission() != null ? infoSticker.getPermission() : "None (Public)") + "</green>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Base CMD:</gold> <yellow>" + infoSticker.getCustomModelData() + "</yellow> (9 Parts: " + (infoSticker.getCustomModelData() * 10) + "-" + (infoSticker.getCustomModelData() * 10 + 8) + ")"));
                sender.sendMessage(ColorUtil.parse(" <gold>Inline Unicode:</gold> <yellow>" + infoSticker.getUnicode() + "</yellow>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Large Unicode:</gold> <yellow>" + infoSticker.getLargeUnicode() + "</yellow>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Total Usage:</gold> <light_purple>" + plugin.getPlayerDataManager().getUsageCount(infoSticker.getId()) + " times</light_purple>"));
                sender.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(sender, "admin-info-footer"));
                return true;

            case "test":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-only-players-command"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " test <sticker_id></red>"));
                    return true;
                }
                Player testPlayer = (Player) sender;
                String testId = args[1].toLowerCase();
                Sticker testSticker = plugin.getStickerManager().getStickerById(testId);
                if (testSticker == null) {
                    testSticker = plugin.getStickerManager().getStickerByCode(testId);
                }
                if (testSticker == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "sticker-not-found", Collections.singletonMap("name", testId)));
                    return true;
                }
                testPlayer.sendMessage(plugin.getLanguageManager().getMessage(testPlayer, "admin-test-preview", Collections.singletonMap("name", testSticker.getName())));
                testPlayer.chat(testSticker.getCode());

                // Give item preview in hand if space
                ItemStack previewItem = new ItemStack(Material.PAPER);
                ItemMeta meta = previewItem.getItemMeta();
                if (meta != null) {
                    meta.setCustomModelData(testSticker.getCustomModelData());
                    meta.displayName(ColorUtil.parse(testSticker.getName()));
                    previewItem.setItemMeta(meta);
                }
                testPlayer.getInventory().addItem(previewItem);
                testPlayer.sendMessage(plugin.getLanguageManager().getMessage(testPlayer, "admin-test-item-added"));
                return true;

            case "stats":
            case "top":
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-stats-header"));
                List<Map.Entry<String, Integer>> top = plugin.getPlayerDataManager().getTopStickers(10);
                if (top.isEmpty()) {
                    sender.sendMessage(plugin.getLanguageManager().getMessageWithoutPrefix(sender, "admin-stats-empty"));
                } else {
                    int rank = 1;
                    for (Map.Entry<String, Integer> entry : top) {
                        Sticker s = plugin.getStickerManager().getStickerById(entry.getKey());
                        String name = s != null ? s.getName() : entry.getKey();
                        sender.sendMessage(ColorUtil.parse(" <gold>#" + rank + "</gold> " + name + " <dark_gray>»</dark_gray> <yellow>" + entry.getValue() + " times</yellow>"));
                        rank++;
                    }
                }
                return true;

            case "add":
                // /stickeradmin add <id> <url/file> <code> <category> [permission] [size: compact/medium/large/jumbo]
                if (args.length < 5) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " add <id> <url_or_file> <code> <category> [permission] [size: compact/medium/large/jumbo]</red>"));
                    return true;
                }

                String id = args[1].toLowerCase();
                String source = args[2];
                String code = args[3];
                String category = args[4].toLowerCase();
                String permission = args.length >= 6 && !args[5].equalsIgnoreCase("none") ? args[5] : ("sticker.use." + id);
                
                String sizeArg = args.length >= 7 ? args[6] : "compact";
                StickerSizeProfile profile = StickerSizeProfile.fromString(sizeArg);

                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-add-processing", Collections.singletonMap("res", String.valueOf(profile.getTextureResolution()))));

                plugin.getDynamicPackManager().addNewStickerAsync(
                        id, source, code, category, "<yellow>" + id + "</yellow>", permission, profile
                ).thenAccept(newSticker -> {
                    Map<String, String> addPh = new HashMap<>();
                    addPh.put("id", id);
                    addPh.put("profile", profile.name());
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-add-success", addPh));
                }).exceptionally(ex -> {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>An error occurred: " + ex.getMessage() + "</red>"));
                    return null;
                });
                return true;

            case "remove":
            case "delete":
            case "sil":
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " remove <sticker_id></red>"));
                    return true;
                }
                String removeId = args[1].toLowerCase();
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-remove-processing", Collections.singletonMap("id", removeId)));
                plugin.getDynamicPackManager().removeStickerAsync(removeId).thenAccept(success -> {
                    if (success) {
                        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-remove-success", Collections.singletonMap("id", removeId)));
                    } else {
                        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-remove-failed"));
                    }
                });
                return true;

            case "pack":
                if (args.length == 1 && sender instanceof Player) {
                    new com.veba.sticker.gui.SetupWizardMenu(plugin, (Player) sender).open();
                    return true;
                }
            case "resendpack":
            case "sendpack": {
                if (args.length >= 2 && !"all".equalsIgnoreCase(args[1])) {
                    Player sendTarget = Bukkit.getPlayer(args[1]);
                    if (sendTarget == null) {
                        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                        return true;
                    }
                    if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(sendTarget)) {
                        plugin.getGeyserHook().openBedrockPackPrompt(sendTarget);
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Opened Bedrock pack prompt for <yellow>" + sendTarget.getName() + "</yellow>.</green>"));
                        return true;
                    }
                    plugin.getResourcePackManager().sendPack(sendTarget, true);
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-sendpack-target", Collections.singletonMap("player", sendTarget.getName())));
                } else {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        if (plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(online)) {
                            plugin.getGeyserHook().openBedrockPackPrompt(online);
                        } else {
                            plugin.getResourcePackManager().sendPack(online, true);
                        }
                    }
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-sendpack-all", Collections.singletonMap("count", String.valueOf(Bukkit.getOnlinePlayers().size()))));
                }
                return true;
            }

            case "remove-cache":
            case "removecache":
            case "clearcache":
            case "clear-cache":
            case "purge-cache":
            case "purgecache": {
                if (args.length >= 2) {
                    if ("all".equalsIgnoreCase(args[1])) {
                        plugin.getResourcePackManager().purgeCacheAndPrompt(sender, null, true);
                    } else {
                        Player target = Bukkit.getPlayer(args[1]);
                        if (target != null) {
                            plugin.getResourcePackManager().purgeCacheAndPrompt(sender, target, false);
                        } else {
                            org.bukkit.OfflinePlayer off = Bukkit.getOfflinePlayer(args[1]);
                            if (off != null && (off.hasPlayedBefore() || off.getName() != null)) {
                                plugin.getPlayerDataManager().resetPackPrompt(off.getUniqueId());
                                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>" + (off.getName() != null ? off.getName() : args[1]) + "</b>'s preferences were reset. Setup menu will open when they join.</green>"));
                            } else {
                                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                            }
                        }
                    }
                } else if (sender instanceof Player) {
                    plugin.getResourcePackManager().purgeCacheAndPrompt(sender, (Player) sender, false);
                } else {
                    plugin.getResourcePackManager().purgeCacheAndPrompt(sender, null, true);
                }
                return true;
            }

            case "ban":
                // /stickeradmin ban <player> <minutes> [reason]
                if (args.length < 3) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " ban <player> <minutes (0=permanent)> [reason]</red>"));
                    return true;
                }

                Player banTarget = Bukkit.getPlayer(args[1]);
                if (banTarget == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                    return true;
                }

                long minutes;
                try {
                    minutes = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Invalid duration!</red>"));
                    return true;
                }

                String reason = args.length >= 4 ? String.join(" ", Arrays.copyOfRange(args, 3, args.length)) : "Inappropriate sticker usage";
                plugin.getPlayerDataManager().banPlayer(banTarget.getUniqueId(), minutes, reason);

                Map<String, String> banParams = new HashMap<>();
                banParams.put("player", banTarget.getName());
                banParams.put("duration", String.valueOf(minutes));
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-ban-success", banParams));

                String banTimeStr = minutes > 0 ? (minutes + " minutes") : "Permanent";
                Map<String, String> banNotify = new HashMap<>();
                banNotify.put("reason", reason);
                banNotify.put("time", banTimeStr);
                banTarget.sendMessage(plugin.getLanguageManager().getMessage(banTarget, "banned-message", banNotify));
                return true;

            case "unban":
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " unban <player></red>"));
                    return true;
                }

                Player unbanTarget = Bukkit.getPlayer(args[1]);
                if (unbanTarget == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                    return true;
                }

                plugin.getPlayerDataManager().unbanPlayer(unbanTarget.getUniqueId());
                Map<String, String> unbanParams = Collections.singletonMap("player", unbanTarget.getName());
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-unban-success", unbanParams));
                unbanTarget.sendMessage(plugin.getLanguageManager().getMessage(unbanTarget, "admin-unban-success", unbanParams));
                return true;

            case "give": {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " give <player> <sticker_id></red>"));
                    return true;
                }

                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                    return true;
                }

                String stickerId = args[2].toLowerCase();
                Sticker targetSticker = plugin.getStickerManager().getStickerById(stickerId);
                if (targetSticker == null) {
                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("name", stickerId);
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "sticker-not-found", placeholders));
                    return true;
                }

                String sId = targetSticker.getId().toLowerCase();
                String perm = targetSticker.getPermission();
                if (perm != null && !perm.isEmpty()) {
                    plugin.getPermissionManager().grantPermission(target.getUniqueId(), perm);
                }
                plugin.getPermissionManager().grantPermission(target.getUniqueId(), "sticker.use." + sId);
                plugin.getPermissionManager().grantPermission(target.getUniqueId(), "vebastickers.sticker." + sId);

                if (plugin.getPlayerDataManager() != null) {
                    plugin.getPlayerDataManager().addPurchasedSticker(target.getUniqueId(), sId);
                }
                if (plugin.getStickerManager() != null) {
                    plugin.getStickerManager().updatePlayerChatCompletions(target);
                }

                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("player", target.getName());
                placeholders.put("sticker", targetSticker.getId());
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-give-success", placeholders));
                return true;
            }

            case "take":
            case "revoke": {
                if (args.length < 3) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " take <player> <sticker_id></red>"));
                    return true;
                }

                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "player-not-found"));
                    return true;
                }

                String stickerId = args[2].toLowerCase();
                Sticker targetSticker = plugin.getStickerManager().getStickerById(stickerId);
                if (targetSticker == null) {
                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("name", stickerId);
                    sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "sticker-not-found", placeholders));
                    return true;
                }

                String sId = targetSticker.getId().toLowerCase();
                String perm = targetSticker.getPermission();
                if (perm != null && !perm.isEmpty()) {
                    plugin.getPermissionManager().revokePermission(target.getUniqueId(), perm);
                }
                plugin.getPermissionManager().revokePermission(target.getUniqueId(), "sticker.use." + sId);
                plugin.getPermissionManager().revokePermission(target.getUniqueId(), "vebastickers.sticker." + sId);

                if (plugin.getPlayerDataManager() != null) {
                    plugin.getPlayerDataManager().removePurchasedSticker(target.getUniqueId(), sId);
                }
                if (plugin.getStickerManager() != null) {
                    plugin.getStickerManager().updatePlayerChatCompletions(target);
                }

                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("player", target.getName());
                placeholders.put("sticker", targetSticker.getId());
                sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-take-success", placeholders));
                return true;
            }

            case "exportbedrock":
            case "bedrock":
                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Compiling Bedrock (.mcpack) resource pack...</yellow>"));
                plugin.getBedrockPackManager().exportBedrockPackAsync().thenAccept(file -> {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>Success!</b> Bedrock pack created: <white>" + file.getName() + "</white></green>"));
                    if (plugin.getGeyserHook().isGeyserAvailable()) {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<aqua>✓ Pack automatically copied to Geyser-Spigot/packs folder!</aqua>"));
                    } else {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gray>Tip: Place this .mcpack file into Geyser's /packs folder to distribute to Bedrock players automatically.</gray>"));
                    }
                }).exceptionally(ex -> {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Error creating Bedrock pack: " + ex.getMessage() + "</red>"));
                    return null;
                });
                return true;

            case "status":
            case "packstatus": {
                sender.sendMessage(ColorUtil.parse("<gradient:#FF8C00:#FFD700><b>═════════ VEBASTICKERS SYSTEM STATUS ═════════</b></gradient>"));
                String serverVer = ServerVersion.getFullVersion();
                String tier = ServerVersion.getTier().name();
                boolean isPaperEngine = plugin.getChatListener() != null;
                boolean isTextDisplaySupported = ServerVersion.supportsTextDisplay();
                boolean hexSupported = ServerVersion.supportsHexColors();
                boolean cmdSupported = ServerVersion.supportsCustomModelData();

                sender.sendMessage(ColorUtil.parse(" <gold>Server Version:</gold> <white>" + serverVer + "</white> <gray>(Tier: " + tier + ")</gray>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Active Chat Engine:</gold> " + (isPaperEngine ? "<green>Paper AsyncChatEvent (High Perf)</green>" : "<yellow>Spigot AsyncPlayerChatEvent (Legacy Safe)</yellow>")));
                sender.sendMessage(ColorUtil.parse(" <gold>Color Pipeline:</gold> " + (hexSupported ? "<green>Modern RGB Hex Colors</green>" : "<yellow>16-Color Downsampled (Legacy Safe)</yellow>")));
                sender.sendMessage(ColorUtil.parse(" <gold>Model Pipeline:</gold> " + (cmdSupported ? "<green>CustomModelData (1.14+)</green>" : "<yellow>OptiFine CIT Fallback (1.12-1.13)</yellow>")));
                sender.sendMessage(ColorUtil.parse(" <gold>3D Hologram Displays:</gold> " + (isTextDisplaySupported ? "<green>✔ Supported (TextDisplay API)</green>" : "<gray>Safe ArmorStand Fallback</gray>")));

                com.veba.sticker.pack.PackHttpServer httpSrv = plugin.getResourcePackManager().getHttpServer();
                boolean httpUp = httpSrv != null && httpSrv.isRunning();
                int httpPort = httpSrv != null ? httpSrv.getPort() : plugin.getConfigManager().getHttpServerPort();
                String hostIp = plugin.getResourcePackManager().getServerHostIp();
                sender.sendMessage(ColorUtil.parse(" <gold>HTTP Server:</gold> " + (httpUp ? "<green>✔ ACTIVE</green> <gray>(" + hostIp + ":" + httpPort + "/pack.zip)</gray>" : "<red>✖ DISABLED</red>")));
                sender.sendMessage(ColorUtil.parse(" <gold>Total Downloads:</gold> <aqua>" + (httpSrv != null ? httpSrv.getTotalDownloads() : 0) + " requests</aqua>"));

                File zipFile = plugin.getResourcePackManager().getPackZipFile();
                if (zipFile != null && zipFile.exists()) {
                    double mb = zipFile.length() / (1024.0 * 1024.0);
                    sender.sendMessage(ColorUtil.parse(" <gold>Resource Pack (.zip):</gold> <green>✔ AVAILABLE</green> <gray>(" + String.format(Locale.US, "%.2f", mb) + " MB)</gray>"));
                } else {
                    sender.sendMessage(ColorUtil.parse(" <gold>Resource Pack (.zip):</gold> <red>✖ NOT FOUND</red>"));
                }

                String sha1 = plugin.getResourcePackManager().getCachedSha1();
                sender.sendMessage(ColorUtil.parse(" <gold>Active SHA-1 Hash:</gold> <yellow>" + (sha1.isEmpty() ? "Unknown" : sha1) + "</yellow>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Registered Stickers:</gold> <white>" + plugin.getStickerManager().getAllStickers().size() + " total (" + plugin.getStickerManager().getCategories().size() + " categories)</white>"));

                // Player pack statuses
                int loaded = plugin.getResourcePackManager().getLoadedCount();
                int totalOnline = Bukkit.getOnlinePlayers().size();
                sender.sendMessage(ColorUtil.parse(" <gold>Pack Loading Rate:</gold> <green>" + loaded + "/" + totalOnline + " Players</green>"));

                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    boolean isBedrock = plugin.getGeyserHook() != null && plugin.getGeyserHook().isBedrockPlayer(onlinePlayer);
                    com.veba.sticker.manager.ResourcePackManager.PackStatus st = plugin.getResourcePackManager().getStatus(onlinePlayer.getUniqueId());
                    String type = isBedrock ? "<light_purple>[Bedrock/Geyser]</light_purple>" : "<aqua>[Java]</aqua>";
                    sender.sendMessage(ColorUtil.parse("   <gray>•</gray> " + onlinePlayer.getName() + " " + type + " <dark_gray>»</dark_gray> " + st.getDisplay()));
                }

                sender.sendMessage(ColorUtil.parse("<gradient:#FF8C00:#FFD700><b>══════════════════════════════════════════════</b></gradient>"));
                return true;
            }

            case "verify":
            case "check":
                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Checking sticker and resource pack integrity...</yellow>"));
                com.veba.sticker.manager.DynamicPackManager.IntegrityReport report = plugin.getDynamicPackManager().verifyIntegrity();

                sender.sendMessage(ColorUtil.parse("<gradient:#4300FF:#9900EF><b>═════════ VERIFICATION & HEALTH REPORT ═════════</b></gradient>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Total Stickers:</gold> <white>" + report.totalStickers + "</white>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Valid HD Textures:</gold> <green>" + report.validTextures + "/" + report.totalStickers + "</green>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Valid 3x3 Tile Sets:</gold> <green>" + report.validTiles + "/" + report.totalStickers + "</green>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Valid Model Definitions:</gold> <green>" + report.validModels + "/" + report.totalStickers + "</green>"));
                sender.sendMessage(ColorUtil.parse(" <gold>Resource Pack (.zip):</gold> " + (report.zipExists ? "<green>✔ PRESENT (" + (report.zipSizeBytes / (1024 * 1024)) + " MB)</green>" : "<red>✖ MISSING</red>")));
                sender.sendMessage(ColorUtil.parse(" <gold>Internal Web Delivery:</gold> " + (report.httpRunning ? "<green>✔ RUNNING (Port: " + report.httpPort + ")</green>" : "<red>✖ NO CONNECTION</red>")));

                if (report.issues.isEmpty()) {
                    sender.sendMessage(ColorUtil.parse(" <green><b>✔ PERFECT!</b> All stickers, models, fonts, and the HTTP server are 100% healthy.</green>"));
                } else {
                    sender.sendMessage(ColorUtil.parse(" <red><b>⚠ Detected Issues (" + report.issues.size() + "):</b></red>"));
                    for (int i = 0; i < Math.min(5, report.issues.size()); i++) {
                        sender.sendMessage(ColorUtil.parse("   <red>• " + report.issues.get(i) + "</red>"));
                    }
                    if (report.issues.size() > 5) {
                        sender.sendMessage(ColorUtil.parse("   <gray>...and " + (report.issues.size() - 5) + " other issues.</gray>"));
                    }
                }
                sender.sendMessage(ColorUtil.parse("<gradient:#4300FF:#9900EF><b>══════════════════════════════════════════════</b></gradient>"));
                return true;

            case "sync":
            case "scan":
                File serverRoot = plugin.getDataFolder() != null && plugin.getDataFolder().getParentFile() != null
                        ? plugin.getDataFolder().getParentFile().getParentFile() : null;
                File stickerlarDir = serverRoot != null ? new File(serverRoot, "Stickerlar") : null;
                if (stickerlarDir == null || !stickerlarDir.exists()) {
                    stickerlarDir = new File(plugin.getDataFolder(), "stickers_import");
                    stickerlarDir.mkdirs();
                }

                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Scanning directory <b>" + stickerlarDir.getName() + "</b> and synchronizing stickers...</yellow>"));
                plugin.getDynamicPackManager().scanAndSyncStickersDirectoryAsync(stickerlarDir).thenAccept(count -> {
                    com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>Synchronization Complete!</b> Processed <white>" + count + "</white> images, generated models/tiles, and compiled ZIP!</green>"));
                    });
                }).exceptionally(ex -> {
                    com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Synchronization error: " + ex.getMessage() + "</red>"));
                    });
                    return null;
                });
                return true;

            case "category":
            case "cat": {
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " category <create|delete|list></red>"));
                    return true;
                }
                String catSub = args[1].toLowerCase();
                switch (catSub) {
                    case "create": {
                        // /vsa category create <id> <name> <icon> [permission] [description]
                        if (args.length < 5) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " category create <id> <displayName> <iconMaterial> [permission] [description]</red>"));
                            return true;
                        }
                        String catId = args[2].toLowerCase();
                        String dispName = args[3];
                        String iconMat = args[4].toUpperCase();
                        Material mat = Material.matchMaterial(iconMat);
                        if (mat == null) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Invalid icon material: " + iconMat + "</red>"));
                            return true;
                        }
                        String perm = args.length >= 6 && !args[5].equalsIgnoreCase("none") ? args[5] : null;
                        String desc = args.length >= 7 ? String.join(" ", Arrays.copyOfRange(args, 6, args.length)) : null;

                        boolean ok = plugin.getDynamicPackManager().createOrUpdateCategory(catId, dispName, iconMat, perm, desc);
                        if (ok) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Category <yellow>" + catId + "</yellow> created/updated successfully!</green>"));
                        } else {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Failed to create/update category " + catId + ".</red>"));
                        }
                        return true;
                    }
                    case "delete": {
                        // /vsa category delete <id> [fallbackCategory]
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " category delete <id> [fallbackCategory]</red>"));
                            return true;
                        }
                        String catId = args[2].toLowerCase();
                        if ("default".equalsIgnoreCase(catId)) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>The default category cannot be deleted!</red>"));
                            return true;
                        }
                        String fallback = args.length >= 4 ? args[3].toLowerCase() : "default";
                        boolean ok = plugin.getDynamicPackManager().deleteCategory(catId, fallback);
                        if (ok) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Category <yellow>" + catId + "</yellow> deleted and items moved to <aqua>" + fallback + "</aqua>!</green>"));
                        } else {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Failed to delete category " + catId + ".</red>"));
                        }
                        return true;
                    }
                    case "list": {
                        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═════════ CATEGORY LIST ═════════</b></gradient>"));
                        for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getCategories()) {
                            int count = plugin.getStickerManager().getStickersByCategory(c.getId()).size();
                            String type = c.getType().name();
                            sender.sendMessage(ColorUtil.parse(" <gold>• " + c.getId() + "</gold> <gray>(" + type + ", " + count + " items)</gray> <dark_gray>»</dark_gray> " + c.getName()));
                        }
                        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═════════════════════════════════</b></gradient>"));
                        return true;
                    }
                    default:
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " category <create|delete|list></red>"));
                        return true;
                }
            }

            case "sticker": {
                if (args.length < 2) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " sticker <move|delete|info></red>"));
                    return true;
                }
                String stSub = args[1].toLowerCase();
                switch (stSub) {
                    case "move": {
                        // /vsa sticker move <id> <category>
                        if (args.length < 4) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " sticker move <sticker_id> <target_category></red>"));
                            return true;
                        }
                        String sId = args[2].toLowerCase();
                        String targetCat = args[3].toLowerCase();
                        Sticker s = plugin.getStickerManager().getStickerById(sId);
                        if (s == null) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Sticker or emoji '" + sId + "' not found!</red>"));
                            return true;
                        }
                        if (plugin.getStickerManager().getCategory(targetCat) == null) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Target category '" + targetCat + "' does not exist!</red>"));
                            return true;
                        }
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Moving item <white>" + sId + "</white> to category <gold>" + targetCat + "</gold>...</yellow>"));
                        plugin.getDynamicPackManager().moveStickerCategoryAsync(sId, targetCat).thenAccept(ok -> {
                            com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                                if (ok) {
                                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Successfully moved <white>" + sId + "</white> to <gold>" + targetCat + "</gold>!</green>"));
                                } else {
                                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Failed to move item " + sId + ".</red>"));
                                }
                            });
                        });
                        return true;
                    }
                    case "delete":
                    case "remove": {
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " sticker delete <sticker_id></red>"));
                            return true;
                        }
                        String sId = args[2].toLowerCase();
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Deleting item <white>" + sId + "</white>...</yellow>"));
                        plugin.getDynamicPackManager().removeStickerAsync(sId).thenAccept(ok -> {
                            com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                                if (ok) {
                                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Successfully deleted item <white>" + sId + "</white>!</green>"));
                                } else {
                                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Failed to delete item " + sId + " (not found or error).</red>"));
                                }
                            });
                        });
                        return true;
                    }
                    case "info": {
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " sticker info <sticker_id></red>"));
                            return true;
                        }
                        String sId = args[2].toLowerCase();
                        Sticker s = plugin.getStickerManager().getStickerById(sId);
                        if (s == null) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Item '" + sId + "' not found!</red>"));
                            return true;
                        }
                        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═════════ ITEM INFO: " + s.getId() + " ═════════</b></gradient>"));
                        sender.sendMessage(ColorUtil.parse(" <gold>Name:</gold> " + s.getName()));
                        sender.sendMessage(ColorUtil.parse(" <gold>Code:</gold> <aqua>" + s.getCode() + "</aqua>"));
                        sender.sendMessage(ColorUtil.parse(" <gold>Type:</gold> <white>" + s.getType().name() + "</white>"));
                        sender.sendMessage(ColorUtil.parse(" <gold>Category:</gold> <yellow>" + s.getCategory() + "</yellow>"));
                        sender.sendMessage(ColorUtil.parse(" <gold>Permission:</gold> <gray>" + (s.getPermission() != null ? s.getPermission() : "Public") + "</gray>"));
                        sender.sendMessage(ColorUtil.parse(" <gold>Unicode:</gold> <white>" + (s.getUnicode().isEmpty() ? "None" : s.getUnicode()) + "</white>"));
                        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═════════════════════════════════</b></gradient>"));
                        return true;
                    }
                    default:
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " sticker <move|delete|info></red>"));
                        return true;
                }
            }

            case "testwebhook": {
                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Testing Discord Webhook connection...</yellow>"));
                if (plugin.getDiscordWebhookManager() == null) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Discord Webhook manager is not initialized.</red>"));
                    return true;
                }
                plugin.getDiscordWebhookManager().testWebhook(sender).thenAccept(res -> {
                    com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + res));
                    });
                });
                return true;
            }

            case "discord":
            case "webhook": {
                if (args.length == 1) {
                    if (sender instanceof Player) {
                        new com.veba.sticker.gui.DiscordSettingsMenu(plugin, (Player) sender, true).open();
                    } else {
                        sendDiscordStatus(sender);
                    }
                    return true;
                }

                String action = args[1].toLowerCase();
                com.veba.sticker.discord.DiscordWebhookManager mgr = plugin.getDiscordWebhookManager();
                if (mgr == null) {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Discord Webhook manager is not initialized.</red>"));
                    return true;
                }

                switch (action) {
                    case "gui":
                    case "menu":
                    case "panel":
                        if (sender instanceof Player) {
                            new com.veba.sticker.gui.DiscordSettingsMenu(plugin, (Player) sender, true).open();
                        } else {
                            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-only-players-gui"));
                        }
                        return true;

                    case "status":
                    case "info":
                        sendDiscordStatus(sender);
                        return true;

                    case "test":
                    case "ping":
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Testing Discord Webhook connection...</yellow>"));
                        mgr.testWebhook(sender).thenAccept(res -> {
                            com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                                sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + res));
                            });
                        });
                        return true;

                    case "toggle":
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " discord toggle <master|chat|stickers|emojis|join|quit|death|advancement|lifecycle|mentions|embeds|links|prefix|timestamp></red>"));
                            return true;
                        }
                        String targetFeature = args[2].toLowerCase();
                        try {
                            boolean newState = mgr.toggleFeature(targetFeature);
                            String statusStr = newState ? "<green>ENABLED</green>" : "<red>DISABLED</red>";
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Discord feature <yellow>" + targetFeature + "</yellow> is now " + statusStr + "!</green>"));
                        } catch (IllegalArgumentException e) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Unknown feature: " + targetFeature + ". Available: master, chat, stickers, emojis, join, quit, death, advancement, lifecycle, mentions, embeds, links, prefix, timestamp</red>"));
                        }
                        return true;

                    case "seturl":
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " discord seturl <webhook_url></red>"));
                            return true;
                        }
                        String newUrl = args[2].trim();
                        mgr.setWebhookUrl(newUrl);
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Primary Discord Webhook URL updated successfully!</green>"));
                        return true;

                    case "seteventsurl":
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " discord seteventsurl <webhook_url></red>"));
                            return true;
                        }
                        String newEventsUrl = args[2].trim();
                        mgr.setEventsWebhookUrl(newEventsUrl);
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Discord Events Webhook URL updated successfully!</green>"));
                        return true;

                    case "mode":
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " discord mode <ALL_CHAT|STICKERS_AND_EMOJIS|STICKERS_ONLY></red>"));
                            return true;
                        }
                        String newMode = args[2].toUpperCase();
                        if (!Arrays.asList("ALL_CHAT", "STICKERS_AND_EMOJIS", "STICKERS_ONLY").contains(newMode)) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Invalid mode. Choose: ALL_CHAT, STICKERS_AND_EMOJIS, STICKERS_ONLY</red>"));
                            return true;
                        }
                        mgr.setMode(newMode);
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Discord forwarding mode set to: <yellow>" + newMode + "</yellow></green>"));
                        return true;

                    case "avatar":
                        if (args.length < 3) {
                            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Usage: /" + label + " discord avatar <MC_HEADS|CRAVATAR|MINOTAR|VISAGE></red>"));
                            return true;
                        }
                        String newAvatar = args[2].toUpperCase();
                        mgr.setAvatarProvider(newAvatar);
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Avatar provider set to: <yellow>" + newAvatar + "</yellow></green>"));
                        return true;

                    default:
                        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Unknown discord action. Usage: /" + label + " discord [status|toggle|seturl|seteventsurl|mode|avatar|test]</red>"));
                        return true;
                }
            }

            default:
                sendHelp(sender, label);
                return true;
        }
    }

    private void sendDiscordStatus(CommandSender sender) {
        com.veba.sticker.discord.DiscordWebhookManager mgr = plugin.getDiscordWebhookManager();
        if (mgr == null) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Discord Webhook manager is not initialized.</red>"));
            return;
        }

        sender.sendMessage(ColorUtil.parse("<gradient:#5865F2:#57F287><b>═════════ DISCORD WEBHOOK STATUS ═════════</b></gradient>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Master Status: " + (mgr.isMasterEnabled() ? "<green>ENABLED</green>" : "<red>DISABLED</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Primary URL: " + (mgr.getWebhookUrl().isEmpty() ? "<red>Not configured</red>" : "<green>Configured</green>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Events URL: " + (mgr.getEventsWebhookUrl().isEmpty() ? "<gray>None (Uses Primary URL)</gray>" : "<green>Dedicated Channel</green>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Mode: <yellow>" + mgr.getMode() + "</yellow></gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Avatar Provider: <aqua>" + mgr.getAvatarProvider() + "</aqua></gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Chat Mirroring: " + (mgr.isChatEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Sticker HD Embeds: " + (mgr.isStickersEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Emoji Conversion: " + (mgr.isEmojisEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Join Notifications: " + (mgr.isJoinEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Quit Notifications: " + (mgr.isQuitEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Death Notifications: " + (mgr.isDeathEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Advancements: " + (mgr.isAdvancementEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Server Lifecycle: " + (mgr.isLifecycleEnabled() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Mention Spam Filter: " + (mgr.isChatFilterMentions() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Web Link Filter: " + (mgr.isChatFilterWebLinks() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Rank/Prefix in Name: " + (mgr.isChatIncludePrefix() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Embed Timestamps: " + (mgr.isEmbedIncludeTimestamp() ? "<green>ON</green>" : "<red>OFF</red>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse(" <gray>• Events Style: " + (mgr.isJoinUseEmbed() ? "<gold>Discord Embeds</gold>" : "<white>Plain Text</white>") + "</gray>"));
        sender.sendMessage(ColorUtil.parse("<gradient:#5865F2:#57F287><b>═══════════════════════════════════════════</b></gradient>"));
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-help-header"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " gui</yellow> <gray>- Open the 54-slot visual Admin Control Dashboard.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " discord [gui|status|toggle|seturl|test]</yellow> <gray>- Full Discord Webhook manager suite.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " import <itemsadder|oraxen|nexo|auto|url|zip> [cat] [--as auto|emoji|sticker] [--dry-run] [--overwrite]</yellow> <gray>- Comprehensive Pack & Migration Importer.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " import detect | backups | rollback [id]</yellow> <gray>- Auto-detect plugins & rollback imports.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " lang <code|list></yellow> <gray>- Manage/change default server language.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " givepack <player> <cat></yellow> <gray>- Grant sticker pack permission to a player.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " takepack <player> <cat></yellow> <gray>- Revoke sticker pack permission from a player.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " status</yellow> <gray>- View HTTP server, SHA-1, and pack distribution status.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " verify</yellow> <gray>- Verify textures, models, and pack health.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " sync</yellow> <gray>- Scan directory and recompile dynamic resource packs.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " add <id> <url> <code> <cat> [perm] [size]</yellow> <gray>- Add a live sticker and recompile ZIP.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " remove <id></yellow> <gray>- Delete sticker, remove models, and update pack.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " info <id></yellow> <gray>- Show technical and usage details for a sticker.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " test <id></yellow> <gray>- Test sticker in chat and preview model.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " sendpack [player]</yellow> <gray>- Send resource pack download prompt to player.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " stats</yellow> <gray>- View top most popular stickers and server analytics.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " update [download]</yellow> <gray>- Check GitHub for new releases or 1-click update.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " reload</yellow> <gray>- Reload configurations, stickers, and languages.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " exportbedrock</yellow> <gray>- Compile and export Bedrock/Geyser .mcpack.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " list</yellow> <gray>- List all registered stickers.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " give <player> <id></yellow> <gray>- Grant sticker permission to player.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " take <player> <id></yellow> <gray>- Revoke sticker permission from player.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " ban <player> <minutes> [reason]</yellow> <gray>- Restrict player from using stickers.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " unban <player></yellow> <gray>- Unban player and restore sticker privileges.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " testwebhook</yellow> <gray>- Test Discord Webhook integration and latency.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " welcome</yellow> <gray>- Open the interactive Welcome & Setup Book.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " setup</yellow> <gray>- Open the 1-click Quick Setup Wizard GUI.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " purge defaults</yellow> <gray>- 1-click wipe default sample stickers & emojis.</gray>"));
        sender.sendMessage(ColorUtil.parse("<yellow>/" + label + " restore defaults</yellow> <gray>- Restore default sample stickers & emojis.</gray>"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("sticker.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            List<String> sub = Arrays.asList("discord", "webhook", "welcome", "setup", "purge", "restore", "gui", "remove-cache", "pack", "update", "import", "importemojis", "lang", "givepack", "takepack", "status", "verify", "sync", "add", "remove", "delete", "info", "test", "sendpack", "ban", "unban", "stats", "reload", "list", "give", "take", "revoke", "exportbedrock", "testwebhook", "complete", "category", "cat", "sticker");
            List<String> result = new ArrayList<>();
            for (String s : sub) {
                if (s.startsWith(args[0].toLowerCase())) {
                    result.add(s);
                }
            }
            return result;
        }

        if (args.length == 2 && ("discord".equalsIgnoreCase(args[0]) || "webhook".equalsIgnoreCase(args[0]))) {
            List<String> sub = Arrays.asList("gui", "status", "toggle", "seturl", "seteventsurl", "mode", "avatar", "test");
            List<String> result = new ArrayList<>();
            for (String s : sub) {
                if (s.startsWith(args[1].toLowerCase())) {
                    result.add(s);
                }
            }
            return result;
        }

        if (args.length == 3 && ("discord".equalsIgnoreCase(args[0]) || "webhook".equalsIgnoreCase(args[0])) && "toggle".equalsIgnoreCase(args[1])) {
            List<String> sub = Arrays.asList("master", "chat", "stickers", "emojis", "join", "quit", "death", "advancement", "lifecycle", "mentions", "embeds", "links", "prefix", "timestamp");
            List<String> result = new ArrayList<>();
            for (String s : sub) {
                if (s.startsWith(args[2].toLowerCase())) {
                    result.add(s);
                }
            }
            return result;
        }

        if (args.length == 3 && ("discord".equalsIgnoreCase(args[0]) || "webhook".equalsIgnoreCase(args[0])) && "mode".equalsIgnoreCase(args[1])) {
            return Arrays.asList("ALL_CHAT", "STICKERS_AND_EMOJIS", "STICKERS_ONLY");
        }

        if (args.length == 3 && ("discord".equalsIgnoreCase(args[0]) || "webhook".equalsIgnoreCase(args[0])) && "avatar".equalsIgnoreCase(args[1])) {
            return Arrays.asList("MC_HEADS", "CRAVATAR", "MINOTAR", "VISAGE");
        }

        if (args.length >= 2 && ("import".equalsIgnoreCase(args[0]) || "downloadpack".equalsIgnoreCase(args[0]))) {
            return completeImportArgs(args);
        }

        if (args.length == 2 && ("purge".equalsIgnoreCase(args[0]) || "restore".equalsIgnoreCase(args[0]))) {
            return Collections.singletonList("defaults");
        }

        if (args.length == 2 && "update".equalsIgnoreCase(args[0])) {
            return Arrays.asList("check", "download");
        }

        if (args.length == 2 && ("lang".equalsIgnoreCase(args[0]) || "language".equalsIgnoreCase(args[0]) || "dil".equalsIgnoreCase(args[0]))) {
            List<String> result = new ArrayList<>(plugin.getLanguageManager().getAvailableLanguages());
            result.add("gui");
            result.add("list");
            return result;
        }

        if (args.length == 2 && ("give".equalsIgnoreCase(args[0]) || "take".equalsIgnoreCase(args[0]) || "revoke".equalsIgnoreCase(args[0]) || "ban".equalsIgnoreCase(args[0]) || "unban".equalsIgnoreCase(args[0]) || "sendpack".equalsIgnoreCase(args[0]) || "givepack".equalsIgnoreCase(args[0]) || "takepack".equalsIgnoreCase(args[0]))) {
            List<String> players = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    players.add(p.getName());
                }
            }
            return players;
        }

        if (args.length == 2 && ("remove-cache".equalsIgnoreCase(args[0]) || "removecache".equalsIgnoreCase(args[0]) || "clearcache".equalsIgnoreCase(args[0]) || "clear-cache".equalsIgnoreCase(args[0]))) {
            List<String> options = new ArrayList<>();
            if ("all".startsWith(args[1].toLowerCase())) {
                options.add("all");
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    options.add(p.getName());
                }
            }
            return options;
        }

        if (args.length == 3 && ("givepack".equalsIgnoreCase(args[0]) || "takepack".equalsIgnoreCase(args[0]))) {
            List<String> cats = new ArrayList<>();
            for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getCategories()) {
                cats.add(c.getId());
            }
            return cats;
        }

        if (args.length == 2 && ("remove".equalsIgnoreCase(args[0]) || "delete".equalsIgnoreCase(args[0]) || "info".equalsIgnoreCase(args[0]) || "test".equalsIgnoreCase(args[0]))) {
            List<String> stickers = new ArrayList<>();
            for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                if (s.getId().startsWith(args[1].toLowerCase())) {
                    stickers.add(s.getId());
                }
            }
            return stickers;
        }

        if (args.length == 3 && ("give".equalsIgnoreCase(args[0]) || "take".equalsIgnoreCase(args[0]) || "revoke".equalsIgnoreCase(args[0]))) {
            List<String> stickers = new ArrayList<>();
            for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                if (s.getId().startsWith(args[2].toLowerCase())) {
                    stickers.add(s.getId());
                }
            }
            return stickers;
        }

        if (args.length == 5 && "add".equalsIgnoreCase(args[0])) {
            List<String> cats = new ArrayList<>();
            for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getCategories()) {
                cats.add(c.getId());
            }
            return cats;
        }

        if (args.length == 7 && "add".equalsIgnoreCase(args[0])) {
            return Arrays.asList("compact", "medium", "large", "jumbo");
        }

        if (args.length == 2 && ("category".equalsIgnoreCase(args[0]) || "cat".equalsIgnoreCase(args[0]))) {
            List<String> options = Arrays.asList("create", "delete", "list");
            List<String> result = new ArrayList<>();
            for (String opt : options) {
                if (opt.startsWith(args[1].toLowerCase())) result.add(opt);
            }
            return result;
        }

        if (args.length == 3 && ("category".equalsIgnoreCase(args[0]) || "cat".equalsIgnoreCase(args[0])) && "delete".equalsIgnoreCase(args[1])) {
            List<String> cats = new ArrayList<>();
            for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getCategories()) {
                if (c.getId().startsWith(args[2].toLowerCase())) {
                    cats.add(c.getId());
                }
            }
            return cats;
        }

        if (args.length == 5 && ("category".equalsIgnoreCase(args[0]) || "cat".equalsIgnoreCase(args[0])) && "create".equalsIgnoreCase(args[1])) {
            return Arrays.asList("BOOK", "EMERALD", "DIAMOND", "GOLD_INGOT", "NETHER_STAR", "PLAYER_HEAD", "PAINTING");
        }

        if (args.length == 2 && "sticker".equalsIgnoreCase(args[0])) {
            List<String> options = Arrays.asList("move", "delete", "info");
            List<String> result = new ArrayList<>();
            for (String opt : options) {
                if (opt.startsWith(args[1].toLowerCase())) result.add(opt);
            }
            return result;
        }

        if (args.length == 3 && "sticker".equalsIgnoreCase(args[0])) {
            List<String> items = new ArrayList<>();
            for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                if (s.getId().startsWith(args[2].toLowerCase())) {
                    items.add(s.getId());
                }
            }
            return items;
        }

        if (args.length == 4 && "sticker".equalsIgnoreCase(args[0]) && "move".equalsIgnoreCase(args[1])) {
            String targetItem = args[2].toLowerCase();
            Sticker s = plugin.getStickerManager().getStickerById(targetItem);
            List<String> cats = new ArrayList<>();
            Collection<com.veba.sticker.model.StickerCategory> catList = (s != null && s.isEmoji())
                    ? plugin.getStickerManager().getEmojiCategories()
                    : plugin.getStickerManager().getStickerCategories();
            for (com.veba.sticker.model.StickerCategory c : catList) {
                if (c.getId().startsWith(args[3].toLowerCase())) {
                    cats.add(c.getId());
                }
            }
            return cats;
        }

        return Collections.emptyList();
    }

    // =========================================================================
    // COMPREHENSIVE IMPORT & MIGRATION COMMAND HANDLERS
    // =========================================================================

    private void handleImportCommand(CommandSender sender, String label, String[] args) {
        if (args.length < 2) {
            sendImportUsage(sender, label);
            return;
        }

        String arg1 = args[1].toLowerCase(Locale.ROOT);
        if ("help".equals(arg1)) {
            sendImportUsage(sender, label);
            return;
        }
        if ("detect".equals(arg1) || "scan".equals(arg1)) {
            sendDetectedSources(sender, label);
            return;
        }
        if ("backups".equals(arg1) || "history".equals(arg1)) {
            sendImportBackups(sender, label);
            return;
        }
        if ("rollback".equals(arg1) || "undo".equals(arg1)) {
            String targetBackup = args.length >= 3 ? args[2] : "latest";
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-rollback-started",
                    Collections.singletonMap("backup", targetBackup)));
            plugin.getPackImportManager().rollbackImportAsync(targetBackup).thenAccept(res -> {
                com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> {
                    if (res.success) {
                        Map<String, String> ph = new HashMap<>();
                        ph.put("backup", res.backupId != null ? res.backupId : targetBackup);
                        ph.put("time", String.valueOf(res.elapsedTimeMs));
                        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-rollback-success", ph));
                    } else {
                        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-rollback-failed",
                                Collections.singletonMap("error", res.errorMessage != null ? res.errorMessage : "Unknown error")));
                    }
                });
            });
            return;
        }

        com.veba.sticker.manager.PackImportManager.ImportOptions opts = parseImportArgs(args, plugin.getDataFolder());
        sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-started",
                Collections.singletonMap("source", opts.rawSource)));

        plugin.getPackImportManager().importAdvancedAsync(opts).thenAccept(res -> {
            com.veba.sticker.util.SchedulerUtil.runSender(plugin, sender, () -> sendImportSummary(sender, label, res));
        });
    }

    public static com.veba.sticker.manager.PackImportManager.ImportOptions parseImportArgs(String[] args) {
        return parseImportArgs(args, null);
    }

    public static com.veba.sticker.manager.PackImportManager.ImportOptions parseImportArgs(String[] args, @Nullable File dataFolder) {
        com.veba.sticker.manager.PackImportManager.ImportOptions opts = new com.veba.sticker.manager.PackImportManager.ImportOptions();
        List<String> positional = new ArrayList<>();
        StringBuilder nameFlagBuilder = null;

        for (int i = 1; i < args.length; i++) {
            String tok = args[i];
            if (tok.startsWith("--")) {
                nameFlagBuilder = null;
                String flag = tok.toLowerCase(Locale.ROOT);
                switch (flag) {
                    case "--dry-run":
                    case "--dryrun":
                    case "--preview":
                        opts.dryRun = true;
                        break;
                    case "--overwrite":
                    case "--force":
                        opts.overwrite = true;
                        break;
                    case "--as":
                    case "--type":
                        if (i + 1 < args.length) {
                            opts.targetMode = com.veba.sticker.manager.PackImportManager.ImportTargetMode.fromString(args[++i]);
                        }
                        break;
                    case "--source":
                    case "--from":
                        if (i + 1 < args.length) {
                            opts.sourceType = com.veba.sticker.manager.PackImportManager.ImportSourceType.fromString(args[++i]);
                        }
                        break;
                    case "--category":
                    case "--cat":
                        if (i + 1 < args.length) {
                            opts.categoryId = args[++i].toLowerCase(Locale.ROOT);
                        }
                        break;
                    case "--perm":
                    case "--permission":
                        if (i + 1 < args.length) {
                            opts.permission = args[++i];
                        }
                        break;
                    case "--name":
                        nameFlagBuilder = new StringBuilder();
                        break;
                    default:
                        if (flag.startsWith("--as=")) {
                            opts.targetMode = com.veba.sticker.manager.PackImportManager.ImportTargetMode.fromString(tok.substring(5));
                        } else if (flag.startsWith("--source=")) {
                            opts.sourceType = com.veba.sticker.manager.PackImportManager.ImportSourceType.fromString(tok.substring(9));
                        } else if (flag.startsWith("--category=")) {
                            opts.categoryId = tok.substring(11).toLowerCase(Locale.ROOT);
                        } else if (flag.startsWith("--perm=")) {
                            opts.permission = tok.substring(7);
                        }
                        break;
                }
            } else if (nameFlagBuilder != null) {
                if (nameFlagBuilder.length() > 0) nameFlagBuilder.append(" ");
                nameFlagBuilder.append(tok);
                opts.categoryDisplayName = nameFlagBuilder.toString();
            } else {
                positional.add(tok);
            }
        }

        int sourceIndex = 0;
        if (positional.size() >= 2
                && isSourceTypeKeyword(positional.get(0))
                && isExplicitImportSourceTarget(positional.get(1), dataFolder)) {
            if (opts.sourceType == com.veba.sticker.manager.PackImportManager.ImportSourceType.AUTO) {
                opts.sourceType = com.veba.sticker.manager.PackImportManager.ImportSourceType.fromString(positional.get(0));
            }
            sourceIndex = 1;
        }

        if (positional.size() > sourceIndex) {
            opts.rawSource = positional.get(sourceIndex);
        } else {
            opts.rawSource = "auto";
        }
        int categoryIndex = sourceIndex + 1;
        int permIndex = sourceIndex + 2;
        int nameIndex = sourceIndex + 3;

        if (opts.categoryId == null && positional.size() > categoryIndex) {
            opts.categoryId = positional.get(categoryIndex).toLowerCase(Locale.ROOT);
        }
        if (opts.permission == null && positional.size() > permIndex) {
            opts.permission = positional.get(permIndex);
        }
        if (opts.categoryDisplayName == null && positional.size() > nameIndex) {
            opts.categoryDisplayName = String.join(" ", positional.subList(nameIndex, positional.size()));
        }
        return opts;
    }

    private static boolean isSourceTypeKeyword(@Nullable String token) {
        if (token == null) return false;
        switch (token.trim().toLowerCase(Locale.ROOT)) {
            case "itemsadder":
            case "ia":
            case "items_adder":
            case "oraxen":
            case "orx":
            case "nexo":
            case "nx":
            case "resourcepack":
            case "rp":
            case "resource_pack":
            case "vanilla":
                return true;
            default:
                return false;
        }
    }

    private static boolean isExplicitImportSourceTarget(@Nullable String token, @Nullable File dataFolder) {
        if (token == null || token.trim().isEmpty()) return false;
        String trimmed = token.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return true;
        }
        if (lower.endsWith(".zip") || lower.endsWith(".mcpack") || lower.endsWith(".jar")) {
            return true;
        }
        if (trimmed.contains("/") || trimmed.contains("\\")) {
            return true;
        }
        if (new File(trimmed).exists()) {
            return true;
        }
        if (dataFolder != null) {
            if (new File(new File(dataFolder, "imports"), trimmed).exists()) {
                return true;
            }
            File pluginsDir = dataFolder.getParentFile();
            if (pluginsDir != null && pluginsDir.getParentFile() != null) {
                if (new File(pluginsDir.getParentFile(), trimmed).exists()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void sendImportSummary(CommandSender sender, String label, com.veba.sticker.manager.PackImportManager.ImportResult res) {
        if (!res.success) {
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-failed",
                    Collections.singletonMap("error", res.errorMessage != null ? res.errorMessage : "Unknown error")));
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
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-dryrun-success", ph));
        } else {
            Map<String, String> ph = new HashMap<>();
            ph.put("count", String.valueOf(res.importedCount));
            ph.put("stickers", String.valueOf(res.stickerCount));
            ph.put("emojis", String.valueOf(res.emojiCount));
            ph.put("source", res.detectedSourceType.getDisplayName());
            ph.put("category", res.emojiCategory != null && !res.emojiCategory.equals(res.category)
                    ? (res.category + " / " + res.emojiCategory)
                    : res.category);
            ph.put("time", String.valueOf(res.elapsedTimeMs));
            ph.put("backup", res.backupId != null ? res.backupId : "none");
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-migration-success", ph));
        }

        if (res.animatedMcmetaCount > 0) {
            sender.sendMessage(ColorUtil.parse(" <gray>• Animated (.mcmeta) primary frames extracted:</gray> <aqua>" + res.animatedMcmetaCount + "</aqua>"));
        }
        if (res.skippedCount > 0 && !res.dryRun) {
            sender.sendMessage(ColorUtil.parse(" <gray>• Skipped existing duplicates:</gray> <yellow>" + res.skippedCount + "</yellow> <gray>(use --overwrite to replace)</gray>"));
        }
        if (res.missingTextureCount > 0) {
            sender.sendMessage(ColorUtil.parse(" <gray>• Missing textures:</gray> <red>" + res.missingTextureCount + "</red>"));
        }
        if (res.dryRun && !res.previews.isEmpty()) {
            int maxShow = Math.min(8, res.previews.size());
            for (int i = 0; i < maxShow; i++) {
                com.veba.sticker.manager.PackImportManager.ImportedItemPreview p = res.previews.get(i);
                sender.sendMessage(ColorUtil.parse("   <gray>•</gray> <white>" + p.id + "</white> <dark_gray>(" + p.code + ")</dark_gray> <aqua>[" + p.targetType + "]</aqua> <yellow>" + p.status + "</yellow> <gray>from " + p.sourceFormat + (p.animatedMcmeta ? " .mcmeta" : "") + "</gray>"));
            }
            if (res.previews.size() > maxShow) {
                sender.sendMessage(ColorUtil.parse("   <gray>...and " + (res.previews.size() - maxShow) + " more items.</gray>"));
            }
        }
        if (!res.dryRun && res.backupId != null) {
            sender.sendMessage(ColorUtil.parse(" <click:run_command:'/" + label + " import rollback " + res.backupId + "'><hover:show_text:'<red>Click to undo this import</red>'><gold><b>[↺ Undo / Rollback (" + res.backupId + ")]</b></gold></hover></click>"));
        }
    }

    private void sendImportUsage(CommandSender sender, String label) {
        sender.sendMessage(ColorUtil.parse("<gradient:#00D2FF:#3A7BD5><b>═════════ PACK & MIGRATION IMPORTER [BETA] ═════════</b></gradient>"));
        sender.sendMessage(ColorUtil.parse(" <gold>⚠ BETA Notice:</gold> <gray>Back up <white>plugins/VebaStickers/</white> & test with <aqua>--dry-run</aqua> first.</gray>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import detect</yellow> <gray>- Auto-detect ItemsAdder, Oraxen, Nexo & local ZIPs</gray>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import itemsadder [zip|url|cat] [--as auto|emoji|sticker] [--dry-run]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import oraxen [zip|url|cat] [--as auto|emoji|sticker] [--dry-run]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import nexo [zip|url|cat] [--as auto|emoji|sticker] [--dry-run]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import resourcepack <zip|url|folder> [cat] [--as auto|emoji|sticker]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import auto [--dry-run] [--overwrite]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import <url|gdrive|zip|folder> [cat] [--as auto|emoji|sticker] [--dry-run]</yellow>"));
        sender.sendMessage(ColorUtil.parse(" <yellow>/" + label + " import backups</yellow> <gray>| </gray><yellow>/" + label + " import rollback [id]</yellow>"));
        sender.sendMessage(ColorUtil.parse("<gradient:#00D2FF:#3A7BD5><b>═════════════════════════════════════════════</b></gradient>"));
    }

    private void sendDetectedSources(CommandSender sender, String label) {
        List<com.veba.sticker.manager.PackImportManager.DetectedPluginSource> sources = plugin.getPackImportManager().detectAvailableSources();
        List<File> archives = plugin.getPackImportManager().detectLocalImportArchives();
        if (sources.isEmpty() && archives.isEmpty()) {
            sender.sendMessage(plugin.getLanguageManager().getMessage(sender, "admin-import-no-sources"));
            return;
        }
        sender.sendMessage(ColorUtil.parse("<gradient:#00D2FF:#3A7BD5><b>═════════ DETECTED MIGRATION SOURCES [BETA] ═════════</b></gradient>"));
        sender.sendMessage(ColorUtil.parse(" <gold>⚠ BETA Notice:</gold> <gray>Back up configs before importing; try <aqua>Dry-Run</aqua> first.</gray>"));
        for (com.veba.sticker.manager.PackImportManager.DetectedPluginSource src : sources) {
            String key = src.type.name().toLowerCase(Locale.ROOT);
            sender.sendMessage(ColorUtil.parse(" <gold>• " + src.label + "</gold> <gray>(" + src.yamlFilesCount + " YAMLs, ~" + src.estimatedEntriesCount + " glyphs, " + src.textureFilesCount + " PNGs)</gray>"));
            sender.sendMessage(ColorUtil.parse("   <click:run_command:'/" + label + " import " + key + " --dry-run'><hover:show_text:'<aqua>Preview migration safely</aqua>'><aqua>[🔍 Dry-Run Preview]</aqua></hover></click> "
                    + "<click:run_command:'/" + label + " import " + key + "'><hover:show_text:'<green>Import now with backup</green>'><green>[⚡ Import Auto]</green></hover></click> "
                    + "<click:run_command:'/" + label + " import " + key + " --as emoji'><hover:show_text:'<yellow>Import all as Emojis</yellow>'><yellow>[😀 As Emojis]</yellow></hover></click>"));
        }
        for (File f : archives) {
            sender.sendMessage(ColorUtil.parse(" <aqua>• Local Archive:</aqua> <white>" + f.getName() + "</white> "
                    + "<click:run_command:'/" + label + " import " + f.getName() + " --dry-run'><aqua>[Dry-Run]</aqua></click> "
                    + "<click:run_command:'/" + label + " import " + f.getName() + "'><green>[Import]</green></click>"));
        }
        sender.sendMessage(ColorUtil.parse("<gradient:#00D2FF:#3A7BD5><b>══════════════════════════════════════════════</b></gradient>"));
    }

    private void sendImportBackups(CommandSender sender, String label) {
        List<com.veba.sticker.manager.PackImportManager.ImportBackupInfo> backups = plugin.getPackImportManager().listImportBackups();
        if (backups.isEmpty()) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gray>No import backups recorded yet.</gray>"));
            return;
        }
        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═════════ IMPORT BACKUP SNAPSHOTS ═════════</b></gradient>"));
        int max = Math.min(10, backups.size());
        for (int i = 0; i < max; i++) {
            com.veba.sticker.manager.PackImportManager.ImportBackupInfo b = backups.get(i);
            sender.sendMessage(ColorUtil.parse(" <gold>• " + b.backupId + "</gold> <gray>(" + b.sourceType + ", " + b.importedCount + " items from " + b.source + ")</gray> "
                    + "<click:run_command:'/" + label + " import rollback " + b.backupId + "'><hover:show_text:'<red>Restore this snapshot</red>'><red>[↺ Rollback]</red></hover></click>"));
        }
        sender.sendMessage(ColorUtil.parse("<gradient:#FFAA00:#FF5555><b>═══════════════════════════════════════════</b></gradient>"));
    }

    private List<String> completeImportArgs(String[] args) {
        List<String> localArchives = new ArrayList<>();
        for (File f : plugin.getPackImportManager().detectLocalImportArchives()) {
            localArchives.add(f.getName());
        }
        List<String> categoryIds = new ArrayList<>();
        for (com.veba.sticker.model.StickerCategory c : plugin.getStickerManager().getCategories()) {
            categoryIds.add(c.getId());
        }
        List<String> backupIds = new ArrayList<>();
        for (com.veba.sticker.manager.PackImportManager.ImportBackupInfo b : plugin.getPackImportManager().listImportBackups()) {
            backupIds.add(b.backupId);
        }
        return completeImportArgs(args, plugin.getDataFolder(), localArchives, categoryIds, backupIds);
    }

    public static List<String> completeImportArgs(String[] args,
                                                  @Nullable File dataFolder,
                                                  Collection<String> localArchives,
                                                  Collection<String> categoryIds,
                                                  Collection<String> backupIds) {
        if (args.length < 2) {
            return Collections.emptyList();
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> allFlags = Arrays.asList("--as", "--dry-run", "--overwrite", "--category", "--perm", "--source", "--name");

        if (args.length >= 3) {
            String prev = args[args.length - 2].toLowerCase(Locale.ROOT);
            if ("--as".equals(prev) || "--type".equals(prev)) {
                return filterPrefix(Arrays.asList("auto", "emoji", "sticker"), last);
            }
            if ("--source".equals(prev) || "--from".equals(prev)) {
                return filterPrefix(Arrays.asList("auto", "itemsadder", "oraxen", "nexo", "resourcepack", "zip", "folder"), last);
            }
            if ("--category".equals(prev) || "--cat".equals(prev)) {
                List<String> cats = new ArrayList<>();
                cats.add("auto");
                cats.addAll(categoryIds);
                return filterPrefix(cats, last);
            }
            if ("--perm".equals(prev) || "--permission".equals(prev)) {
                return filterPrefix(Arrays.asList("none", "vebastickers.use", "sticker.use", "vebastickers.pack."), last);
            }
            if ("--name".equals(prev)) {
                return Collections.emptyList();
            }
        }

        // Collect completed positional arguments prior to args[args.length - 1]
        List<String> posBefore = new ArrayList<>();
        boolean inNameFlag = false;
        boolean hasFlagsBefore = false;
        for (int i = 1; i < args.length - 1; i++) {
            String tok = args[i];
            if (tok.startsWith("--")) {
                hasFlagsBefore = true;
                inNameFlag = false;
                String flag = tok.toLowerCase(Locale.ROOT);
                switch (flag) {
                    case "--as":
                    case "--type":
                    case "--source":
                    case "--from":
                    case "--category":
                    case "--cat":
                    case "--perm":
                    case "--permission":
                        i++; // skip value token
                        break;
                    case "--name":
                        inNameFlag = true;
                        break;
                    default:
                        break;
                }
            } else if (!inNameFlag) {
                posBefore.add(tok);
            }
        }

        if (inNameFlag && !last.startsWith("-")) {
            return Collections.emptyList();
        }

        if (posBefore.isEmpty()) {
            if (last.startsWith("-")) {
                return filterPrefix(allFlags, last);
            }
            List<String> opts = new ArrayList<>();
            if (!hasFlagsBefore) {
                opts.addAll(Arrays.asList("detect", "auto", "itemsadder", "oraxen", "nexo", "resourcepack", "rollback", "backups"));
            } else {
                opts.addAll(Arrays.asList("auto", "itemsadder", "oraxen", "nexo", "resourcepack"));
            }
            opts.addAll(localArchives);
            if (hasFlagsBefore) {
                opts.addAll(allFlags);
            }
            return filterPrefix(opts, last);
        }

        String firstPos = posBefore.get(0).toLowerCase(Locale.ROOT);
        if ("detect".equals(firstPos) || "scan".equals(firstPos) || "backups".equals(firstPos)
                || "history".equals(firstPos) || "help".equals(firstPos)) {
            return Collections.emptyList();
        }
        if ("rollback".equals(firstPos) || "undo".equals(firstPos)) {
            if (posBefore.size() == 1) {
                List<String> out = new ArrayList<>();
                out.add("latest");
                out.addAll(backupIds);
                return filterPrefix(out, last);
            }
            return Collections.emptyList();
        }

        List<String> candidates = new ArrayList<>(allFlags);
        if (posBefore.size() == 1 && !last.startsWith("--")) {
            if (isSourceTypeKeyword(firstPos)) {
                candidates.addAll(localArchives);
            }
            candidates.add("auto");
            candidates.addAll(categoryIds);
        } else if (posBefore.size() == 2 && !last.startsWith("--")
                && isSourceTypeKeyword(firstPos)
                && isExplicitImportSourceTarget(posBefore.get(1), dataFolder)) {
            candidates.add("auto");
            candidates.addAll(categoryIds);
        }
        return filterPrefix(candidates, last);
    }

    private static List<String> filterPrefix(List<String> candidates, String prefix) {
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(c);
        }
        return out;
    }
}
