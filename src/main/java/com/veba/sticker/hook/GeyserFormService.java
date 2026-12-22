package com.veba.sticker.hook;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.util.FormImage;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;

import java.util.*;

/**
 * High-performance Bedrock & Mobile Touch UI with 0ms Instant Local Texture Loading,
 * thread-safe Bukkit execution (no async chat kicks), and 100% full i18n dynamic localization.
 */
public class GeyserFormService {

    private final StickerPlugin plugin;

    public GeyserFormService(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    private String txt(Player player, String path, String def) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getBedrockText(player, path, def);
        }
        return def;
    }

    private String txt(Player player, String path, String def, Map<String, String> placeholders) {
        if (plugin.getLanguageManager() != null) {
            return plugin.getLanguageManager().getBedrockText(player, path, def, placeholders);
        }
        String res = def;
        if (placeholders != null) {
            for (Map.Entry<String, String> e : placeholders.entrySet()) {
                res = res.replace("{" + e.getKey() + "}", e.getValue());
            }
        }
        return res;
    }

    public boolean openPackPromptForm(Player player) {
        try {
            UUID uuid = player.getUniqueId();
            boolean remember = plugin.getPlayerDataManager().isPackPromptRemembered(uuid);
            String statusRemember = remember
                    ? txt(player, "bedrock.pack-prompt.status-remembered", "§a✔ Preference: Remembered (won't ask again)")
                    : txt(player, "bedrock.pack-prompt.status-ask-everytime", "§e⚠ Preference: Ask on each login");

            Map<String, String> placeholders = Collections.singletonMap("status", statusRemember);
            String content = txt(player, "bedrock.pack-prompt.content",
                    "§7Mobile & Bedrock Edition detected!\n\n" +
                    "§fWould you like to enable the custom HD Sticker & Emoji resource pack for crystal-clear chat stickers?\n\n" +
                    "{status}", placeholders);

            SimpleForm.Builder form = SimpleForm.builder()
                    .title(txt(player, "bedrock.pack-prompt.title", "§6✦ Veba Stickers - Pack ✦"))
                    .content(content);

            // 1. Download / Enable Pack
            form.button(txt(player, "bedrock.pack-prompt.btn-download", "§a✦ Download / Enable Pack (Recommended)\n§8Activate HD chat stickers & emojis"),
                    FormImage.Type.PATH, "textures/items/emerald");

            // 2. Skip / Text Mode
            form.button(txt(player, "bedrock.pack-prompt.btn-skip", "§c✖ Skip Pack (Text Mode)\n§8Keep text mode :code:, save bandwidth"),
                    FormImage.Type.PATH, "textures/items/redstone");

            // 3. Toggle Remember Choice
            String remBtn = remember
                    ? txt(player, "bedrock.pack-prompt.btn-remember-active", "§e⚙ Remember: [ACTIVE]\n§8Tap to ask on each join")
                    : txt(player, "bedrock.pack-prompt.btn-remember-inactive", "§7⚙ Remember: [INACTIVE]\n§8Tap to save choice permanently");
            form.button(remBtn, FormImage.Type.PATH, "textures/items/repeater");

            // 4. Close
            form.button(txt(player, "bedrock.pack-prompt.btn-close", "§8✖ Close / Later"),
                    FormImage.Type.PATH, "textures/ui/cancel");

            form.validResultHandler(response -> {
                int clickedIndex = response.clickedButtonId();
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (clickedIndex == 0) {
                        plugin.getPlayerDataManager().setPackDecision(uuid, "FULL_GUI");
                        plugin.getPlayerDataManager().setHasPromptedPack(uuid, true);
                        plugin.getResourcePackManager().markLoaded(uuid);
                        player.sendMessage(plugin.getLanguageManager() != null
                                ? plugin.getLanguageManager().getMessage(player, "pack-bedrock-synced")
                                : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Bedrock sticker pack enabled!</green>"));
                        openWelcomePrompt(player);
                    } else if (clickedIndex == 1) {
                        plugin.getPlayerDataManager().setPackDecision(uuid, "DECLINED");
                        plugin.getPlayerDataManager().setHasPromptedPack(uuid, true);
                        player.sendMessage(plugin.getLanguageManager() != null
                                ? plugin.getLanguageManager().getMessage(player, "pack-bedrock-declined")
                                : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Texture pack skipped. Stickers will display as :code: text. Use <gold>/sticker pack</gold> anytime to enable.</yellow>"));
                    } else if (clickedIndex == 2) {
                        boolean current = plugin.getPlayerDataManager().isPackPromptRemembered(uuid);
                        plugin.getPlayerDataManager().setPackPromptRemembered(uuid, !current);
                        openPackPromptForm(player);
                    }
                });
            });

            sendForm(player, form.build());
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Error opening pack prompt form: " + t.getMessage());
            return false;
        }
    }

    public boolean openWelcomePrompt(Player player) {
        try {
            SimpleForm.Builder form = SimpleForm.builder()
                    .title(txt(player, "bedrock.welcome.title", "§6✦ Veba Stickers ✦"))
                    .content(txt(player, "bedrock.welcome.content",
                            "§7Mobile & Bedrock sticker pack loaded successfully!\n\n" +
                            "§7You can view HD stickers, emojis, and animations in chat.\n" +
                            "§eWould you like to open the sticker collection now?"));

            // 1. Open Menu
            form.button(txt(player, "bedrock.welcome.open", "§a✦ Open Sticker Menu\n§8Explore stickers now"),
                    FormImage.Type.PATH, "textures/items/book_writable");

            // 2. Close / Continue
            form.button(txt(player, "bedrock.welcome.close", "§c✖ Close / Continue Playing\n§8Type /sticker anytime"),
                    FormImage.Type.PATH, "textures/ui/cancel");

            form.validResultHandler(response -> {
                int clickedIndex = response.clickedButtonId();
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (clickedIndex == 0) {
                        openMainMenu(player);
                    } else {
                        Map<String, String> p = Collections.singletonMap("label", "sticker");
                        player.sendMessage(plugin.getLanguageManager() != null
                                ? plugin.getLanguageManager().getMessage(player, "help-cmd-main", p)
                                : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<gray>You can open the sticker menu anytime with <yellow>/sticker</yellow>.</gray>"));
                    }
                });
            });

            sendForm(player, form.build());
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Error opening welcome form: " + t.getMessage());
            return false;
        }
    }

    public boolean openMainMenu(Player player) {
        try {
            SimpleForm.Builder form = SimpleForm.builder()
                    .title(txt(player, "bedrock.main.title", "§6✦ Veba Stickers ✦"))
                    .content(txt(player, "bedrock.main.content", "§7Mobile touch sticker menu.\n§ePlease select an action:"));

            // 1. All Stickers
            form.button(txt(player, "bedrock.main.all-stickers", "§6✦ All Stickers\n§8Complete collection"),
                    FormImage.Type.PATH, "textures/items/book_writable");

            // 2. Favorites
            Set<String> favs = plugin.getPlayerDataManager().getFavorites(player.getUniqueId());
            Map<String, String> favPlaceholders = Collections.singletonMap("count", String.valueOf(favs.size()));
            form.button(txt(player, "bedrock.main.favorites", "§e★ Favorites\n§8[" + favs.size() + " Stickers]", favPlaceholders),
                    FormImage.Type.PATH, "textures/items/nether_star");

            // 3. Recents
            form.button(txt(player, "bedrock.main.recents", "§b⏱ Recently Used\n§8Quick access"),
                    FormImage.Type.PATH, "textures/items/clock_item");

            // 4. Search
            form.button(txt(player, "bedrock.main.search", "§d🔍 Search Stickers\n§8By name or code"),
                    FormImage.Type.PATH, "textures/ui/magnifyingGlass");

            // 5. Sound toggle
            boolean soundOn = plugin.isSoundEnabled(player.getUniqueId());
            form.button(soundOn
                    ? txt(player, "bedrock.main.sound-on", "§a[ON] Sticker Sounds\n§8Tap to mute")
                    : txt(player, "bedrock.main.sound-off", "§c[OFF] Sticker Sounds\n§8Tap to enable"),
                    FormImage.Type.PATH, "textures/ui/sound_glyph_color_2x");

            // 6. Dynamic Categories with dedicated theme colors
            List<StickerCategory> categories = new ArrayList<>(plugin.getStickerManager().getCategories());
            for (StickerCategory category : categories) {
                int unlocked = 0;
                List<Sticker> stickers = plugin.getStickerManager().getStickersByCategory(category.getId());
                for (Sticker s : stickers) {
                    if (plugin.getPermissionManager().canUseSticker(player, s)) {
                        unlocked++;
                    }
                }
                String catColor = getCategoryBedrockColor(category.getId());
                String plainCatName = ColorUtil.toPlainText(ColorUtil.parse(category.getName())).trim();
                Map<String, String> catP = new HashMap<>();
                catP.put("unlocked", String.valueOf(unlocked));
                catP.put("total", String.valueOf(stickers.size()));
                String badge = txt(player, "bedrock.main.unlocked-format", "[" + unlocked + "/" + stickers.size() + " Unlocked]", catP);
                String buttonText = catColor + plainCatName + "\n§8" + badge;

                String catIconPath = getCategoryIconPath(category);
                form.button(buttonText, FormImage.Type.PATH, catIconPath);
            }

            form.validResultHandler(response -> {
                int clickedIndex = response.clickedButtonId();
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (clickedIndex == 0) {
                        String allTitle = txt(player, "gui.tab-all", "All Stickers");
                        openStickersList(player, ColorUtil.cleanBedrockText(allTitle), new ArrayList<>(plugin.getStickerManager().getAllStickers()));
                    } else if (clickedIndex == 1) {
                        openFavorites(player);
                    } else if (clickedIndex == 2) {
                        openRecents(player);
                    } else if (clickedIndex == 3) {
                        openSearchPrompt(player);
                    } else if (clickedIndex == 4) {
                        plugin.toggleSound(player.getUniqueId());
                        openMainMenu(player); // Refresh
                    } else {
                        int catIndex = clickedIndex - 5;
                        if (catIndex >= 0 && catIndex < categories.size()) {
                            StickerCategory selectedCat = categories.get(catIndex);
                            List<Sticker> catStickers = plugin.getStickerManager().getStickersByCategory(selectedCat.getId());
                            openStickersList(player, selectedCat.getName(), catStickers);
                        }
                    }
                });
            });

            sendForm(player, form.build());
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Error opening main form: " + t.getMessage());
            return false;
        }
    }

    public boolean openStickersList(Player player, String title, List<Sticker> stickers) {
        try {
            SimpleForm.Builder form = SimpleForm.builder()
                    .title("§6" + ColorUtil.cleanBedrockText(title))
                    .content(txt(player, "bedrock.list.content", "§7Tap any sticker to view details or send to chat:"));

            if (stickers.isEmpty()) {
                form.content(txt(player, "bedrock.list.empty", "§cNo stickers found in this section."));
            }

            Set<String> favs = plugin.getPlayerDataManager().getFavorites(player.getUniqueId());

            for (Sticker sticker : stickers) {
                boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
                boolean isFav = favs.contains(sticker.getId());
                String favBadge = isFav ? " §e★" : "";

                String status = hasPerm ? "§a" + sticker.getCode() + favBadge : "§c" + sticker.getCode() + " (Locked)";
                String buttonText = "§f" + ColorUtil.cleanBedrockText(sticker.getName()) + "\n" + status;

                String localPath = "textures/items/" + sticker.getId();
                form.button(buttonText, FormImage.Type.PATH, localPath);
            }

            // Back button
            form.button(txt(player, "bedrock.list.back", "§c<< Back to Main Menu\n§8Return"),
                    FormImage.Type.PATH, "textures/ui/arrow_left");

            form.validResultHandler(response -> {
                int clickedIndex = response.clickedButtonId();
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (clickedIndex < stickers.size()) {
                        Sticker selected = stickers.get(clickedIndex);
                        openStickerDetailModal(player, selected, title, stickers);
                    } else {
                        openMainMenu(player);
                    }
                });
            });

            sendForm(player, form.build());
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Error opening list form: " + t.getMessage());
            return false;
        }
    }

    public boolean openStickerDetailModal(Player player, Sticker sticker, String returnTitle, List<Sticker> returnList) {
        try {
            boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
            boolean isFav = plugin.getPlayerDataManager().isFavorite(player.getUniqueId(), sticker.getId());
            String cleanName = ColorUtil.cleanBedrockText(sticker.getName());

            Map<String, String> p = new HashMap<>();
            p.put("name", cleanName);
            p.put("code", sticker.getCode());
            p.put("category", sticker.getCategory());
            p.put("status", hasPerm ? txt(player, "bedrock.detail.unlocked", "§aUnlocked") : txt(player, "bedrock.detail.locked", "§cLocked (Requires VIP)"));
            p.put("fav", isFav ? txt(player, "bedrock.detail.in-fav", "§e★ In Favorites") : txt(player, "bedrock.detail.not-fav", "§7Not Favorited"));

            StringBuilder content = new StringBuilder();
            content.append(txt(player, "bedrock.detail.header", "§8---------------------------------")).append("\n");
            content.append(txt(player, "bedrock.detail.sticker", "  §7Sticker: §f{name}", p)).append("\n");
            content.append(txt(player, "bedrock.detail.code", "  §7Chat Code: §e{code}", p)).append("\n");
            content.append(txt(player, "bedrock.detail.pack", "  §7Pack: §f{category}", p)).append("\n");
            content.append(txt(player, "bedrock.detail.status", "  §7Status: {status}", p)).append("\n");
            content.append(txt(player, "bedrock.detail.favorite", "  §7Favorite: {fav}", p)).append("\n");
            content.append(txt(player, "bedrock.detail.header", "§8---------------------------------")).append("\n");

            List<String> hoverLines = plugin.getLanguageManager() != null ?
                    plugin.getLanguageManager().getLocalizedHoverText(player, sticker) : sticker.getHoverText();
            if (hoverLines != null && !hoverLines.isEmpty()) {
                content.append("\n§7Info:\n");
                for (String line : hoverLines) {
                    content.append("  §8• §7").append(ColorUtil.toBedrockLegacy(line)).append("\n");
                }
            }

            content.append("\n").append(txt(player, "bedrock.detail.prompt", "§ePlease select an action:"));

            SimpleForm.Builder form = SimpleForm.builder()
                    .title("§6" + cleanName)
                    .content(content.toString());

            String localPath = "textures/items/" + sticker.getId();

            // 1. Send to Chat
            form.button(txt(player, "bedrock.detail.send", "§a▶ Send to Chat\n§8{code}", p),
                    FormImage.Type.PATH, localPath);

            // 2. Toggle Favorite
            form.button(isFav
                    ? txt(player, "bedrock.detail.fav-remove", "§c✖ Remove Favorite\n§8Remove from list")
                    : txt(player, "bedrock.detail.fav-add", "§e★ Add to Favorites\n§8Save for quick access"),
                    FormImage.Type.PATH, "textures/items/nether_star");

            // 3. Back
            form.button(txt(player, "bedrock.detail.back", "§c<< Back to List\n§8Return"),
                    FormImage.Type.PATH, "textures/ui/arrow_left");

            form.validResultHandler(response -> {
                int btn = response.clickedButtonId();
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (btn == 0) { // Send to Chat
                        if (plugin.getPermissionManager().canUseSticker(player, sticker)) {
                            player.chat(sticker.getCode());
                        } else {
                            player.sendMessage(plugin.getConfigManager().getMessage(player, "no-permission"));
                        }
                    } else if (btn == 1) { // Toggle Favorite
                        boolean added = plugin.getPlayerDataManager().toggleFavorite(player.getUniqueId(), sticker.getId());
                        Map<String, String> favMsgP = Collections.singletonMap("name", sticker.getName());
                        if (added) {
                            player.sendMessage(plugin.getLanguageManager() != null
                                    ? plugin.getLanguageManager().getMessage(player, "fav-added", favMsgP)
                                    : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Added to favorites: " + sticker.getName() + "</green>"));
                        } else {
                            player.sendMessage(plugin.getLanguageManager() != null
                                    ? plugin.getLanguageManager().getMessage(player, "fav-removed", favMsgP)
                                    : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Removed from favorites: " + sticker.getName() + "</yellow>"));
                        }
                        openStickerDetailModal(player, sticker, returnTitle, returnList);
                    } else { // Return to list
                        openStickersList(player, returnTitle, returnList);
                    }
                });
            });

            sendForm(player, form.build());
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Sticker detail modal error: " + t.getMessage());
            return false;
        }
    }

    public void openFavorites(Player player) {
        Set<String> favIds = plugin.getPlayerDataManager().getFavorites(player.getUniqueId());
        List<Sticker> favStickers = new ArrayList<>();
        for (String id : favIds) {
            Sticker s = plugin.getStickerManager().getStickerById(id);
            if (s != null) favStickers.add(s);
        }
        String favTitle = txt(player, "gui.tab-favorites", "Favorites");
        openStickersList(player, ColorUtil.cleanBedrockText(favTitle), favStickers);
    }

    public void openRecents(Player player) {
        List<String> recIds = plugin.getPlayerDataManager().getRecents(player.getUniqueId());
        List<Sticker> recStickers = new ArrayList<>();
        for (String id : recIds) {
            Sticker s = plugin.getStickerManager().getStickerById(id);
            if (s != null) recStickers.add(s);
        }
        String recTitle = txt(player, "gui.tab-recents", "Recently Used");
        openStickersList(player, ColorUtil.cleanBedrockText(recTitle), recStickers);
    }

    public void openSearchPrompt(Player player) {
        try {
            CustomForm.Builder form = CustomForm.builder()
                    .title(txt(player, "bedrock.search.title", "§6✦ Sticker Search ✦"))
                    .input(txt(player, "bedrock.search.label", "§7Enter sticker name or code to search:"),
                            txt(player, "bedrock.search.placeholder", "e.g. pepe, cat, dog"));

            form.validResultHandler(response -> {
                String query = response.asInput(0);
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                    if (!player.isOnline()) return;

                    if (query == null || query.trim().isEmpty()) {
                        openMainMenu(player);
                        return;
                    }
                    List<Sticker> results = plugin.getStickerManager().searchStickers(query.trim());
                    openStickersList(player, "Search: " + query + " (" + results.size() + ")", results);
                });
            });

            sendForm(player, form.build());
        } catch (Throwable t) {
            plugin.getLogger().warning("[Bedrock] Search modal error: " + t.getMessage());
        }
    }

    private String getCategoryBedrockColor(String catId) {
        String id = catId.toLowerCase();
        if (id.contains("enik")) return "§d"; // Pink
        if (id.contains("kedi")) return "§6"; // Gold
        if (id.contains("kopek") || id.contains("köpek")) return "§b"; // Aqua
        if (id.contains("ozel") || id.contains("özel") || id.contains("vip")) return "§e"; // Yellow
        return "§f";
    }

    private String getCategoryIconPath(StickerCategory category) {
        String id = category.getId().toLowerCase();
        if (id.contains("enik")) return "textures/items/apple_golden";
        if (id.contains("kedi")) return "textures/items/fish_raw";
        if (id.contains("kopek") || id.contains("köpek")) return "textures/items/bone";
        if (id.contains("ozel") || id.contains("vip")) return "textures/items/nether_star";
        if (id.contains("meme")) return "textures/items/paper";
        if (id.contains("server") || id.contains("sunucu")) return "textures/items/emerald";
        return "textures/items/book_normal";
    }

    public boolean openStickerDetails(Player player, Sticker sticker) {
        if (player == null || sticker == null || !player.isOnline()) return false;

        boolean hasPerm = plugin.getPermissionManager().canUseSticker(player, sticker);
        boolean isFav = plugin.getPlayerDataManager().isFavorite(player.getUniqueId(), sticker.getId());
        int usage = plugin.getPlayerDataManager().getUsageCount(sticker.getId());
        String cleanName = ColorUtil.cleanBedrockText(sticker.getName());

        Map<String, String> p = new HashMap<>();
        p.put("name", cleanName);
        p.put("code", sticker.getCode());
        p.put("category", sticker.getCategory());
        p.put("usages", String.valueOf(usage));
        p.put("status", hasPerm ? txt(player, "bedrock.detail.unlocked", "§aUnlocked") : txt(player, "bedrock.detail.locked", "§cLocked (Requires VIP)"));
        p.put("fav", isFav ? txt(player, "bedrock.detail.in-fav", "§e★ In Favorites") : txt(player, "bedrock.detail.not-fav", "§7Not Favorited"));

        StringBuilder info = new StringBuilder();
        info.append(txt(player, "bedrock.detail.code", "§eCode: §b{code}", p)).append("\n");
        info.append(txt(player, "bedrock.detail.pack", "§7Pack: §f{category}", p)).append("\n");
        info.append(txt(player, "bedrock.detail.usages", "§7Usages: §a{usages}", p)).append("\n");
        info.append(txt(player, "bedrock.detail.status", "§7Status: {status}", p)).append("\n");

        if (isFav) {
            info.append(txt(player, "bedrock.detail.in-fav", "§6⭐ Saved in Favorites")).append("\n");
        }

        SimpleForm.Builder form = SimpleForm.builder()
                .title(txt(player, "bedrock.detail.modal-title", "§6✦ {name} ✦", p))
                .content(info.toString());

        // Button 0: Send (if perm) or locked notice
        if (hasPerm) {
            form.button(txt(player, "bedrock.detail.send-touch", "§a✦ Send to Chat\n§8Tap to quickly send"),
                    FormImage.Type.PATH, "textures/items/" + sticker.getId());
        } else {
            form.button(txt(player, "bedrock.detail.locked-touch", "§c🔒 Locked (Permission Required)\n§8You cannot use this sticker"),
                    FormImage.Type.PATH, "textures/ui/lock_gold");
        }

        // Button 1: Toggle favorite
        if (isFav) {
            form.button(txt(player, "bedrock.detail.fav-remove", "§c✖ Remove Favorite\n§8Remove from list"),
                    FormImage.Type.PATH, "textures/ui/cancel");
        } else {
            form.button(txt(player, "bedrock.detail.fav-add", "§e★ Add to Favorites\n§8Save for quick access"),
                    FormImage.Type.PATH, "textures/items/gold_ingot");
        }

        // Button 2: Close
        form.button(txt(player, "bedrock.detail.close", "§7◀ Back / Close\n§8Close menu"),
                FormImage.Type.PATH, "textures/ui/cancel");

        form.validResultHandler(response -> {
            int clicked = response.clickedButtonId();
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, player, () -> {
                if (!player.isOnline()) return;
                if (clicked == 0 && hasPerm) {
                    player.chat(sticker.getCode());
                } else if (clicked == 1) {
                    boolean added = plugin.getPlayerDataManager().toggleFavorite(player.getUniqueId(), sticker.getId());
                    Map<String, String> favP = Collections.singletonMap("name", sticker.getName());
                    if (added) {
                        player.sendMessage(plugin.getLanguageManager() != null
                                ? plugin.getLanguageManager().getMessage(player, "fav-added", favP)
                                : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green>Added to favorites: " + sticker.getName() + "</green>"));
                    } else {
                        player.sendMessage(plugin.getLanguageManager() != null
                                ? plugin.getLanguageManager().getMessage(player, "fav-removed", favP)
                                : ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<yellow>Removed from favorites: " + sticker.getName() + "</yellow>"));
                    }
                }
            });
        });

        sendForm(player, form.build());
        return true;
    }

    private void sendForm(Player player, Form form) {
        UUID uuid = player.getUniqueId();
        try {
            if (plugin.getGeyserHook().isFloodgateAvailable()) {
                FloodgatePlayer fPlayer = FloodgateApi.getInstance().getPlayer(uuid);
                if (fPlayer != null) {
                    fPlayer.sendForm(form);
                    return;
                }
                FloodgateApi.getInstance().sendForm(uuid, form);
                return;
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[Floodgate] Form send error: " + t.getMessage());
        }

        try {
            if (plugin.getGeyserHook().isGeyserAvailable()) {
                GeyserConnection conn = GeyserApi.api().connectionByUuid(uuid);
                if (conn != null) {
                    conn.sendForm(form);
                    return;
                }
                GeyserApi.api().sendForm(uuid, form);
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[Geyser] Form send error: " + t.getMessage());
        }
    }
}
