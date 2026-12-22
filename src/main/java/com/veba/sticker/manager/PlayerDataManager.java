package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataManager {

    private final StickerPlugin plugin;
    private final File userDir;
    private final File statsFile;
    private FileConfiguration statsConfig;

    // Cache
    private final Map<UUID, Set<String>> favoritesCache = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> recentsCache = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> purchasedStickersCache = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> purchasedPacksCache = new ConcurrentHashMap<>();
    private final Map<UUID, BanInfo> bansCache = new ConcurrentHashMap<>();
    private final Map<UUID, String> menuPreferenceCache = new ConcurrentHashMap<>();
    private final Map<UUID, String> languagePreferenceCache = new ConcurrentHashMap<>();
    private final Map<UUID, String> packDecisionCache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> packPromptRememberCache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> hasPromptedPackCache = new ConcurrentHashMap<>();
    private final Map<String, Integer> usageStats = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> playerUsageCount = new ConcurrentHashMap<>();
    private final Map<UUID, Double> balanceCache = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> pointsCache = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> grantedPermissionsCache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> soundPreferenceCache = new ConcurrentHashMap<>();
    private final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> savingPlayers = ConcurrentHashMap.newKeySet();

    private static final BanInfo NO_BAN = new BanInfo(-999L, "");

    public void markDirty(@NotNull UUID uuid) {
        dirtyPlayers.add(uuid);
    }

    public boolean isDirty(@NotNull UUID uuid) {
        return dirtyPlayers.contains(uuid);
    }

    public void clearDirty(@NotNull UUID uuid) {
        dirtyPlayers.remove(uuid);
    }

    public boolean isSaving(@NotNull UUID uuid) {
        return savingPlayers.contains(uuid);
    }

    public PlayerDataManager(@NotNull StickerPlugin plugin) {
        this(plugin, plugin.getDataFolder());
    }

    public PlayerDataManager(@NotNull File dataFolder) {
        this(null, dataFolder);
    }

    private PlayerDataManager(@Nullable StickerPlugin plugin, @NotNull File dataFolder) {
        this.plugin = plugin;
        this.userDir = new File(dataFolder, "userdata");
        this.statsFile = new File(dataFolder, "stats.yml");

        if (!userDir.exists()) {
            userDir.mkdirs();
        }

        loadGlobalStats();
    }

    private void loadGlobalStats() {
        if (!statsFile.exists()) {
            try {
                statsFile.createNewFile();
            } catch (IOException ignored) {}
        }
        statsConfig = YamlConfiguration.loadConfiguration(statsFile);
        for (String key : statsConfig.getKeys(false)) {
            usageStats.put(key.toLowerCase(), statsConfig.getInt(key, 0));
        }
    }

    public void saveGlobalStats() {
        if (statsConfig == null) return;
        for (Map.Entry<String, Integer> entry : usageStats.entrySet()) {
            statsConfig.set(entry.getKey(), entry.getValue());
        }
        try {
            statsConfig.save(statsFile);
        } catch (IOException e) {
            if (plugin != null) plugin.getLogger().warning("Could not save statistics: " + e.getMessage());
        }
    }

    // --- FAVORITES ---
    @NotNull
    public Set<String> getFavorites(@NotNull UUID uuid) {
        return favoritesCache.computeIfAbsent(uuid, this::loadUserFavorites);
    }

    public boolean isFavorite(@NotNull UUID uuid, @NotNull String stickerId) {
        return getFavorites(uuid).contains(stickerId.toLowerCase());
    }

    public boolean toggleFavorite(@NotNull UUID uuid, @NotNull String stickerId) {
        Set<String> favs = getFavorites(uuid);
        String id = stickerId.toLowerCase();
        boolean added;
        if (favs.contains(id)) {
            favs.remove(id);
            added = false;
        } else {
            favs.add(id);
            added = true;
        }
        markDirty(uuid);
        saveUserData(uuid);
        return added;
    }

    // --- RECENTS ---
    @NotNull
    public List<String> getRecents(@NotNull UUID uuid) {
        return recentsCache.computeIfAbsent(uuid, this::loadUserRecents);
    }

    public void addRecent(@NotNull UUID uuid, @NotNull String stickerId) {
        List<String> list = getRecents(uuid);
        String id = stickerId.toLowerCase();
        if (!list.isEmpty() && list.get(0).equals(id)) {
            // Already top of recents, zero redundant mutations and disk I/O
            return;
        }
        list.remove(id);
        list.add(0, id);
        if (list.size() > 9) {
            list.remove(list.size() - 1);
        }
        markDirty(uuid);
        saveUserData(uuid);
    }

    // --- MENU PREFERENCE (CHEST / BOOK / AUTO) ---
    @NotNull
    public String getMenuPreference(@NotNull UUID uuid) {
        return menuPreferenceCache.computeIfAbsent(uuid, this::loadUserMenuPref);
    }

    public void setMenuPreference(@NotNull UUID uuid, @NotNull String mode) {
        String upper = mode.toUpperCase();
        if (upper.equals(menuPreferenceCache.get(uuid))) {
            return;
        }
        menuPreferenceCache.put(uuid, upper);
        markDirty(uuid);
        saveUserData(uuid);
    }

    // --- LANGUAGE PREFERENCE ---
    @Nullable
    public String getLanguagePreference(@NotNull UUID uuid) {
        return languagePreferenceCache.computeIfAbsent(uuid, this::loadUserLanguage);
    }

    public void setLanguagePreference(@NotNull UUID uuid, @NotNull String langCode) {
        String lower = langCode.toLowerCase();
        if (lower.equals(languagePreferenceCache.get(uuid))) {
            return;
        }
        languagePreferenceCache.put(uuid, lower);
        markDirty(uuid);
        saveUserData(uuid);
    }

    // --- RESOURCE PACK & MODERN GUI DECISION ---
    @Nullable
    public String getPackDecision(@NotNull UUID uuid) {
        String val = packDecisionCache.computeIfAbsent(uuid, this::loadUserPackDecision);
        return (val == null || val.isEmpty() || "NONE".equalsIgnoreCase(val)) ? null : val;
    }

    public void setPackDecision(@NotNull UUID uuid, @Nullable String decision) {
        String target = (decision == null || decision.isEmpty()) ? "NONE" : decision.toUpperCase();
        if (target.equals(packDecisionCache.get(uuid))) {
            return;
        }
        packDecisionCache.put(uuid, target);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public void resetPackPrompt(@NotNull UUID uuid) {
        packDecisionCache.put(uuid, "NONE");
        hasPromptedPackCache.put(uuid, false);
        packPromptRememberCache.put(uuid, true);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public boolean isPackPromptRemembered(@NotNull UUID uuid) {
        return packPromptRememberCache.computeIfAbsent(uuid, this::loadUserPackPromptRemember);
    }

    public void setPackPromptRemembered(@NotNull UUID uuid, boolean remember) {
        Boolean prev = packPromptRememberCache.get(uuid);
        if (prev != null && prev == remember) {
            return;
        }
        packPromptRememberCache.put(uuid, remember);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public boolean hasPromptedPack(@NotNull UUID uuid) {
        return hasPromptedPackCache.computeIfAbsent(uuid, this::loadUserHasPromptedPack);
    }

    public void setHasPromptedPack(@NotNull UUID uuid, boolean prompted) {
        Boolean prev = hasPromptedPackCache.get(uuid);
        if (prev != null && prev == prompted) {
            return;
        }
        hasPromptedPackCache.put(uuid, prompted);
        markDirty(uuid);
        saveUserData(uuid);
    }

    // --- BAN / MODERATION ---
    public boolean isBanned(@NotNull UUID uuid) {
        BanInfo info = bansCache.computeIfAbsent(uuid, this::loadUserBanSafe);
        if (info == NO_BAN) return false;

        if (info.isExpired()) {
            unbanPlayer(uuid);
            return false;
        }
        return true;
    }

    @Nullable
    public BanInfo getBanInfo(@NotNull UUID uuid) {
        BanInfo info = bansCache.computeIfAbsent(uuid, this::loadUserBanSafe);
        return info == NO_BAN ? null : info;
    }

    private BanInfo loadUserBanSafe(UUID uuid) {
        BanInfo b = loadUserBan(uuid);
        return b != null ? b : NO_BAN;
    }

    public void banPlayer(@NotNull UUID uuid, long durationMinutes, @NotNull String reason) {
        long expireTime = durationMinutes <= 0 ? -1 : System.currentTimeMillis() + (durationMinutes * 60 * 1000L);
        BanInfo info = new BanInfo(expireTime, reason);
        bansCache.put(uuid, info);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public void unbanPlayer(@NotNull UUID uuid) {
        bansCache.put(uuid, NO_BAN);
        markDirty(uuid);
        saveUserData(uuid);
    }

    // --- PURCHASES (SHOP) ---
    @NotNull
    public Set<String> getPurchasedStickers(@NotNull UUID uuid) {
        return purchasedStickersCache.computeIfAbsent(uuid, this::loadUserPurchasedStickers);
    }

    public boolean hasPurchasedSticker(@NotNull UUID uuid, @NotNull String stickerId) {
        return getPurchasedStickers(uuid).contains(stickerId.toLowerCase());
    }

    public void addPurchasedSticker(@NotNull UUID uuid, @NotNull String stickerId) {
        if (getPurchasedStickers(uuid).add(stickerId.toLowerCase())) {
            markDirty(uuid);
            saveUserData(uuid);
        }
    }

    public boolean removePurchasedSticker(@NotNull UUID uuid, @NotNull String stickerId) {
        boolean removed = getPurchasedStickers(uuid).remove(stickerId.toLowerCase());
        if (removed) {
            markDirty(uuid);
            saveUserData(uuid);
        }
        return removed;
    }

    @NotNull
    public Set<String> getPurchasedPacks(@NotNull UUID uuid) {
        return purchasedPacksCache.computeIfAbsent(uuid, this::loadUserPurchasedPacks);
    }

    public boolean hasPurchasedPack(@NotNull UUID uuid, @NotNull String packId) {
        return getPurchasedPacks(uuid).contains(packId.toLowerCase());
    }

    public void addPurchasedPack(@NotNull UUID uuid, @NotNull String packId) {
        if (getPurchasedPacks(uuid).add(packId.toLowerCase())) {
            markDirty(uuid);
            saveUserData(uuid);
        }
    }

    public boolean removePurchasedPack(@NotNull UUID uuid, @NotNull String packId) {
        boolean removed = getPurchasedPacks(uuid).remove(packId.toLowerCase());
        if (removed) {
            markDirty(uuid);
            saveUserData(uuid);
        }
        return removed;
    }

    // --- STANDALONE ECONOMY FALLBACK (BALANCE & POINTS) ---
    public double getBalance(@NotNull UUID uuid) {
        return balanceCache.computeIfAbsent(uuid, this::loadUserBalance);
    }

    public void setBalance(@NotNull UUID uuid, double amount) {
        double newAmt = Math.max(0.0, amount);
        Double prev = balanceCache.get(uuid);
        if (prev != null && Math.abs(prev - newAmt) < 0.0001) {
            return;
        }
        balanceCache.put(uuid, newAmt);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public boolean depositBalance(@NotNull UUID uuid, double amount) {
        if (amount <= 0) return false;
        setBalance(uuid, getBalance(uuid) + amount);
        return true;
    }

    public boolean withdrawBalance(@NotNull UUID uuid, double amount) {
        if (amount <= 0 || getBalance(uuid) < amount) return false;
        setBalance(uuid, getBalance(uuid) - amount);
        return true;
    }

    public int getPlayerPoints(@NotNull UUID uuid) {
        return pointsCache.computeIfAbsent(uuid, this::loadUserPoints);
    }

    public void setPlayerPoints(@NotNull UUID uuid, int points) {
        int newPts = Math.max(0, points);
        Integer prev = pointsCache.get(uuid);
        if (prev != null && prev == newPts) {
            return;
        }
        pointsCache.put(uuid, newPts);
        markDirty(uuid);
        saveUserData(uuid);
    }

    public boolean depositPlayerPoints(@NotNull UUID uuid, int points) {
        if (points <= 0) return false;
        setPlayerPoints(uuid, getPlayerPoints(uuid) + points);
        return true;
    }

    public boolean withdrawPlayerPoints(@NotNull UUID uuid, int points) {
        if (points <= 0 || getPlayerPoints(uuid) < points) return false;
        setPlayerPoints(uuid, getPlayerPoints(uuid) - points);
        return true;
    }

    // --- STANDALONE PERMISSIONS FALLBACK ---
    @NotNull
    public Set<String> getGrantedPermissions(@NotNull UUID uuid) {
        return grantedPermissionsCache.computeIfAbsent(uuid, this::loadUserGrantedPermissions);
    }

    public void addGrantedPermission(@NotNull UUID uuid, @NotNull String permission) {
        if (getGrantedPermissions(uuid).add(permission.toLowerCase())) {
            markDirty(uuid);
            saveUserData(uuid);
        }
    }

    public void removeGrantedPermission(@NotNull UUID uuid, @NotNull String permission) {
        if (getGrantedPermissions(uuid).remove(permission.toLowerCase())) {
            markDirty(uuid);
            saveUserData(uuid);
        }
    }

    public boolean hasGrantedPermission(@NotNull UUID uuid, @NotNull String permission) {
        return getGrantedPermissions(uuid).contains(permission.toLowerCase());
    }

    // --- SOUND PREFERENCES ---
    public boolean isSoundEnabled(@NotNull UUID uuid) {
        return soundPreferenceCache.computeIfAbsent(uuid, this::loadUserSoundPreference);
    }

    public boolean toggleSound(@NotNull UUID uuid) {
        boolean newState = !isSoundEnabled(uuid);
        soundPreferenceCache.put(uuid, newState);
        markDirty(uuid);
        saveUserData(uuid);
        return newState;
    }

    // --- USAGE STATS ---
    public void recordUsage(@NotNull String stickerId) {
        usageStats.merge(stickerId.toLowerCase(), 1, Integer::sum);
    }

    public void recordPlayerUsage(@NotNull UUID uuid, @NotNull String stickerId) {
        recordUsage(stickerId);
        playerUsageCount.merge(uuid, 1, Integer::sum);
    }

    public int getUsageCount(@NotNull String stickerId) {
        return usageStats.getOrDefault(stickerId.toLowerCase(), 0);
    }

    public int getPlayerUsageCount(@NotNull UUID uuid) {
        return playerUsageCount.getOrDefault(uuid, 0);
    }

    @NotNull
    public List<Map.Entry<String, Integer>> getTopStickers(int limit) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(usageStats.entrySet());
        list.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        if (list.size() > limit) {
            return list.subList(0, limit);
        }
        return list;
    }

    @NotNull
    public List<Map.Entry<UUID, Integer>> getTopSenders(int limit) {
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>(playerUsageCount.entrySet());
        list.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        if (list.size() > limit) {
            return list.subList(0, limit);
        }
        return list;
    }

    // --- FILE I/O ---
    private Set<String> loadUserFavorites(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return ConcurrentHashMap.newKeySet();
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        Set<String> set = ConcurrentHashMap.newKeySet();
        set.addAll(cfg.getStringList("favorites"));
        return set;
    }

    private Set<String> loadUserPurchasedStickers(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return ConcurrentHashMap.newKeySet();
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        Set<String> set = ConcurrentHashMap.newKeySet();
        set.addAll(cfg.getStringList("purchased_stickers"));
        return set;
    }

    private Set<String> loadUserPurchasedPacks(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return ConcurrentHashMap.newKeySet();
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        Set<String> set = ConcurrentHashMap.newKeySet();
        set.addAll(cfg.getStringList("purchased_packs"));
        return set;
    }

    private List<String> loadUserRecents(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return new java.util.concurrent.CopyOnWriteArrayList<>();
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return new java.util.concurrent.CopyOnWriteArrayList<>(cfg.getStringList("recents"));
    }

    private String loadUserMenuPref(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return "CHEST";
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getString("menu_preference", "CHEST");
    }

    private String loadUserLanguage(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return null;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getString("language", null);
    }

    private String loadUserPackDecision(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return "NONE";
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        String val = cfg.getString("pack_decision", null);
        return (val != null && !val.isEmpty()) ? val : "NONE";
    }

    private boolean loadUserPackPromptRemember(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return true;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getBoolean("pack_prompt_remember", true);
    }

    private boolean loadUserHasPromptedPack(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return false;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getBoolean("has_prompted_pack", false);
    }

    private double loadUserBalance(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        double def = (plugin != null && plugin.getConfig() != null) ? plugin.getConfig().getDouble("economy.starting-balance", 0.0) : 0.0;
        if (!file.exists()) return def;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getDouble("balance", def);
    }

    private int loadUserPoints(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        int def = (plugin != null && plugin.getConfig() != null) ? plugin.getConfig().getInt("economy.starting-points", 0) : 0;
        if (!file.exists()) return def;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getInt("points", def);
    }

    private Set<String> loadUserGrantedPermissions(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return ConcurrentHashMap.newKeySet();
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        Set<String> set = ConcurrentHashMap.newKeySet();
        set.addAll(cfg.getStringList("granted_permissions"));
        return set;
    }

    private boolean loadUserSoundPreference(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return true;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.getBoolean("sound_enabled", true);
    }

    private BanInfo loadUserBan(UUID uuid) {
        File file = new File(userDir, uuid.toString() + ".yml");
        if (!file.exists()) return null;

        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        if (!cfg.getBoolean("ban.active", false)) return null;

        long until = cfg.getLong("ban.until", -1);
        String reason = cfg.getString("ban.reason", "Inappropriate sticker usage");
        return new BanInfo(until, reason);
    }

    private void saveUserData(UUID uuid) {
        if (!isDirty(uuid)) {
            return;
        }

        if (!savingPlayers.add(uuid)) {
            // A save task is already scheduled or in-flight for this player.
            // Since this player is flagged dirty, the running task will trigger another save
            // when it completes to flush the freshest state.
            return;
        }

        Runnable saveAction = () -> {
            try {
                clearDirty(uuid);

                File file = new File(userDir, uuid.toString() + ".yml");
                FileConfiguration cfg = new YamlConfiguration();

                cfg.set("favorites", new ArrayList<>(getFavorites(uuid)));
                cfg.set("recents", new ArrayList<>(getRecents(uuid)));
                cfg.set("purchased_stickers", new ArrayList<>(getPurchasedStickers(uuid)));
                cfg.set("purchased_packs", new ArrayList<>(getPurchasedPacks(uuid)));
                cfg.set("balance", getBalance(uuid));
                cfg.set("points", getPlayerPoints(uuid));
                cfg.set("granted_permissions", new ArrayList<>(getGrantedPermissions(uuid)));
                cfg.set("sound_enabled", isSoundEnabled(uuid));
                cfg.set("menu_preference", getMenuPreference(uuid));
                cfg.set("language", getLanguagePreference(uuid));
                String dec = getPackDecision(uuid);
                cfg.set("pack_decision", (dec == null || dec.isEmpty() || "NONE".equalsIgnoreCase(dec)) ? null : dec);
                cfg.set("pack_prompt_remember", isPackPromptRemembered(uuid));
                cfg.set("has_prompted_pack", hasPromptedPack(uuid));

                BanInfo ban = getBanInfo(uuid);
                if (ban != null && !ban.isExpired()) {
                    cfg.set("ban.active", true);
                    cfg.set("ban.until", ban.expireTime);
                    cfg.set("ban.reason", ban.reason);
                } else {
                    cfg.set("ban.active", false);
                    cfg.set("ban.until", null);
                    cfg.set("ban.reason", null);
                }

                try {
                    cfg.save(file);
                } catch (IOException e) {
                    markDirty(uuid);
                    if (plugin != null) plugin.getLogger().warning("Could not save player data: " + uuid);
                }
            } finally {
                savingPlayers.remove(uuid);
                if (isDirty(uuid)) {
                    saveUserData(uuid);
                }
            }
        };

        if (plugin != null && plugin.getServer() != null && plugin.isEnabled()) {
            com.veba.sticker.util.SchedulerUtil.runAsync(plugin, saveAction);
        } else {
            saveAction.run();
        }
    }

    public void flushAllDirtySync() {
        for (UUID uuid : new ArrayList<>(dirtyPlayers)) {
            saveUserDataSync(uuid);
        }
    }

    public void saveUserDataSync(UUID uuid) {
        clearDirty(uuid);
        File file = new File(userDir, uuid.toString() + ".yml");
        FileConfiguration cfg = new YamlConfiguration();

        cfg.set("favorites", new ArrayList<>(getFavorites(uuid)));
        cfg.set("recents", new ArrayList<>(getRecents(uuid)));
        cfg.set("purchased_stickers", new ArrayList<>(getPurchasedStickers(uuid)));
        cfg.set("purchased_packs", new ArrayList<>(getPurchasedPacks(uuid)));
        cfg.set("balance", getBalance(uuid));
        cfg.set("points", getPlayerPoints(uuid));
        cfg.set("granted_permissions", new ArrayList<>(getGrantedPermissions(uuid)));
        cfg.set("sound_enabled", isSoundEnabled(uuid));
        cfg.set("menu_preference", getMenuPreference(uuid));
        cfg.set("language", getLanguagePreference(uuid));
        String dec = getPackDecision(uuid);
        cfg.set("pack_decision", (dec == null || dec.isEmpty() || "NONE".equalsIgnoreCase(dec)) ? null : dec);
        cfg.set("pack_prompt_remember", isPackPromptRemembered(uuid));
        cfg.set("has_prompted_pack", hasPromptedPack(uuid));

        BanInfo ban = getBanInfo(uuid);
        if (ban != null && !ban.isExpired()) {
            cfg.set("ban.active", true);
            cfg.set("ban.until", ban.expireTime);
            cfg.set("ban.reason", ban.reason);
        } else {
            cfg.set("ban.active", false);
            cfg.set("ban.until", null);
            cfg.set("ban.reason", null);
        }

        try {
            cfg.save(file);
        } catch (IOException e) {
            markDirty(uuid);
            if (plugin != null) plugin.getLogger().warning("Could not sync save player data: " + uuid);
        }
    }

    public static class BanInfo {
        public final long expireTime;
        public final String reason;

        public BanInfo(long expireTime, String reason) {
            this.expireTime = expireTime;
            this.reason = reason;
        }

        public boolean isExpired() {
            if (expireTime <= 0) return false; // Permanent
            return System.currentTimeMillis() >= expireTime;
        }

        public long getRemainingMinutes() {
            if (expireTime <= 0) return -1;
            long rem = expireTime - System.currentTimeMillis();
            return Math.max(0, rem / (60 * 1000L));
        }
    }
}
