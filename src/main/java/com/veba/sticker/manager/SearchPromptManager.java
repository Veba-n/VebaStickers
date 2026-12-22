package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.gui.StickerMenu;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ColorUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SearchPromptManager {

    private final StickerPlugin plugin;
    private final Map<UUID, Long> activeSearches = new ConcurrentHashMap<>();
    private static final long SEARCH_TIMEOUT_MS = 60_000L; // 60 seconds

    public SearchPromptManager(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    public void startSearch(@NotNull Player player) {
        activeSearches.put(player.getUniqueId(), System.currentTimeMillis());
        player.closeInventory();
        com.veba.sticker.util.SoundUtil.playSpyglassOrSearch(player);

        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-header"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-title"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-header"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-prompt"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-examples"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-cancel-button"));
        ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessageWithoutPrefix(player, "search-header"));
    }

    public boolean isSearching(@NotNull UUID uuid) {
        Long start = activeSearches.get(uuid);
        if (start == null) return false;

        if (System.currentTimeMillis() - start > SEARCH_TIMEOUT_MS) {
            activeSearches.remove(uuid);
            return false;
        }
        return true;
    }

    public void cancelSearch(@NotNull Player player) {
        if (activeSearches.remove(player.getUniqueId()) != null) {
            com.veba.sticker.util.SoundUtil.playButtonClick(player);
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "search-canceled"));
            new StickerMenu(plugin, player, null, 0).open();
        }
    }

    public void handleSearchInput(@NotNull Player player, @NotNull String rawQuery) {
        activeSearches.remove(player.getUniqueId());

        String query = rawQuery.trim();
        if ("iptal".equalsIgnoreCase(query) || "cancel".equalsIgnoreCase(query) || "exit".equalsIgnoreCase(query) || "quit".equalsIgnoreCase(query)) {
            com.veba.sticker.util.SoundUtil.playButtonClick(player);
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "search-canceled"));
            new StickerMenu(plugin, player, null, 0).open();
            return;
        }

        List<Sticker> results = plugin.getStickerManager().searchStickers(query);
        com.veba.sticker.util.SoundUtil.playExpPickup(player, 1.4f);

        if (results.isEmpty()) {
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "search-no-results", Collections.singletonMap("query", query)));
        } else {
            Map<String, String> ph = new HashMap<>();
            ph.put("query", query);
            ph.put("count", String.valueOf(results.size()));
            ColorUtil.sendMessage(player, plugin.getLanguageManager().getMessage(player, "search-results-found", ph));
        }

        new StickerMenu(plugin, player, "search:" + query, 0).open();
    }

    public void cleanup() {
        activeSearches.clear();
    }
}
