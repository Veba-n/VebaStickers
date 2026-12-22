package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.hook.LuckPermsHook;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Enterprise permission manager for VebaStickers.
 * Integrates with LuckPerms for granular, category-based VIP permissions
 * and per-sticker access control.
 */
public class PermissionManager {

    private final StickerPlugin plugin;
    private boolean luckPermsHooked = false;

    public static final String ADMIN_PERMISSION = "sticker.admin";
    public static final String USE_ALL_PERMISSION = "sticker.use.*";
    public static final String COOLDOWN_BYPASS_PERMISSION = "sticker.bypass.cooldown";
    public static final String LIMIT_BYPASS_PERMISSION = "sticker.bypass.limit";

    public PermissionManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        setupLuckPerms();
    }

    private void setupLuckPerms() {
        try {
            if (plugin.getServer().getPluginManager().isPluginEnabled("LuckPerms")) {
                Class.forName("net.luckperms.api.LuckPermsProvider");
                if (LuckPermsHook.isAvailable()) {
                    this.luckPermsHooked = true;
                    plugin.getLogger().info("LuckPerms detected and integrated successfully!");
                }
            }
        } catch (Throwable ignored) {
            this.luckPermsHooked = false;
        }
    }

    /**
     * Checks if a player has permission to use a specific sticker.
     */
    public boolean canUseSticker(@NotNull Player player, @NotNull Sticker sticker) {
        if (player.isOp() || player.hasPermission(ADMIN_PERMISSION) || player.hasPermission(USE_ALL_PERMISSION)) {
            return true;
        }

        // Check if player has purchased this sticker or its pack or has granted permission
        if (plugin.getPlayerDataManager() != null) {
            UUID u = player.getUniqueId();
            if (plugin.getPlayerDataManager().hasPurchasedSticker(u, sticker.getId())) {
                return true;
            }
            if (plugin.getPlayerDataManager().hasPurchasedPack(u, sticker.getCategory())) {
                return true;
            }
            if (plugin.getPlayerDataManager().hasGrantedPermission(u, ADMIN_PERMISSION) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, USE_ALL_PERMISSION) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.use." + sticker.getId().toLowerCase()) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "vebastickers.sticker." + sticker.getId().toLowerCase()) ||
                (sticker.getPermission() != null && plugin.getPlayerDataManager().hasGrantedPermission(u, sticker.getPermission()))) {
                return true;
            }
        }

        // Check if player has category-level permission
        String cat = sticker.getCategory().toLowerCase();
        if (player.hasPermission("vebastickers.pack." + cat) ||
            player.hasPermission("sticker.category." + cat) ||
            player.hasPermission("sticker.pack." + cat) ||
            player.hasPermission("vebastickers.category." + cat)) {
            return true;
        }

        if (plugin.getPlayerDataManager() != null) {
            UUID u = player.getUniqueId();
            if (plugin.getPlayerDataManager().hasGrantedPermission(u, "vebastickers.pack." + cat) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.category." + cat) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.pack." + cat) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "vebastickers.category." + cat)) {
                return true;
            }
        }

        // Check sticker specific permission
        String perm = sticker.getPermission();
        if (perm != null && !perm.isEmpty()) {
            return player.hasPermission(perm);
        }

        // Default direct nodes: sticker.use.<id> or vebastickers.sticker.<id>
        return player.hasPermission("sticker.use." + sticker.getId().toLowerCase()) ||
               player.hasPermission("vebastickers.sticker." + sticker.getId().toLowerCase());
    }

    /**
     * Checks if a player has access to a specific category.
     */
    public boolean canAccessCategory(@NotNull Player player, @NotNull StickerCategory category) {
        if (player.isOp() || player.hasPermission(ADMIN_PERMISSION) || player.hasPermission(USE_ALL_PERMISSION) || player.hasPermission("sticker.category.*")) {
            return true;
        }

        String catId = category.getId().toLowerCase();
        if (plugin.getPlayerDataManager() != null) {
            UUID u = player.getUniqueId();
            if (plugin.getPlayerDataManager().hasPurchasedPack(u, category.getId()) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, ADMIN_PERMISSION) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, USE_ALL_PERMISSION) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.category.*") ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "vebastickers.pack." + catId) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.category." + catId) ||
                plugin.getPlayerDataManager().hasGrantedPermission(u, "sticker.pack." + catId)) {
                return true;
            }
        }

        String perm = category.getPermission();
        if (perm != null && !perm.isEmpty() && player.hasPermission(perm)) {
            return true;
        }

        return player.hasPermission("vebastickers.pack." + catId) ||
               player.hasPermission("sticker.category." + catId) ||
               player.hasPermission("sticker.pack." + catId);
    }

    /**
     * Checks if a player can bypass cooldowns.
     */
    public boolean hasCooldownBypass(@NotNull Player player) {
        return player.isOp() || player.hasPermission(COOLDOWN_BYPASS_PERMISSION) || player.hasPermission(ADMIN_PERMISSION);
    }

    /**
     * Checks if a player can bypass sticker count limit.
     */
    public boolean hasLimitBypass(@NotNull Player player) {
        return player.isOp() || player.hasPermission(LIMIT_BYPASS_PERMISSION) || player.hasPermission(ADMIN_PERMISSION);
    }

    /**
     * Grants permission node via LuckPerms or native Bukkit vault fallback.
     */
    private final java.util.Map<UUID, org.bukkit.permissions.PermissionAttachment> attachments = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Grants permission node via LuckPerms and internal standalone PlayerDataManager.
     */
    public boolean grantPermission(@NotNull UUID playerUuid, @NotNull String permission) {
        boolean ok = false;
        if (luckPermsHooked) {
            ok = LuckPermsHook.givePermission(playerUuid, permission);
        }
        if (plugin.getPlayerDataManager() != null) {
            plugin.getPlayerDataManager().addGrantedPermission(playerUuid, permission);
            ok = true;
        }
        Player p = plugin.getServer().getPlayer(playerUuid);
        if (p != null) {
            applyPermissions(p);
            if (plugin.getStickerManager() != null) {
                plugin.getStickerManager().updatePlayerChatCompletions(p);
            }
        }
        return ok;
    }

    /**
     * Revokes permission node via LuckPerms and internal standalone PlayerDataManager.
     */
    public boolean revokePermission(@NotNull UUID playerUuid, @NotNull String permission) {
        boolean ok = false;
        if (luckPermsHooked) {
            ok = LuckPermsHook.takePermission(playerUuid, permission);
        }
        if (plugin.getPlayerDataManager() != null) {
            plugin.getPlayerDataManager().removeGrantedPermission(playerUuid, permission);
            ok = true;
        }
        Player p = plugin.getServer().getPlayer(playerUuid);
        if (p != null) {
            org.bukkit.permissions.PermissionAttachment att = attachments.get(playerUuid);
            if (att != null) {
                att.unsetPermission(permission);
            }
            if (plugin.getStickerManager() != null) {
                plugin.getStickerManager().updatePlayerChatCompletions(p);
            }
        }
        return ok;
    }

    /**
     * Attaches standalone granted permissions to an online player.
     */
    public void applyPermissions(@NotNull Player player) {
        if (plugin.getPlayerDataManager() == null) return;
        Set<String> perms = plugin.getPlayerDataManager().getGrantedPermissions(player.getUniqueId());
        if (perms == null || perms.isEmpty()) return;
        org.bukkit.permissions.PermissionAttachment attachment = attachments.computeIfAbsent(player.getUniqueId(), u -> player.addAttachment(plugin));
        for (String p : perms) {
            attachment.setPermission(p, true);
        }
    }

    /**
     * Removes attachment upon player quit.
     */
    public void removeAttachment(@NotNull UUID uuid) {
        org.bukkit.permissions.PermissionAttachment att = attachments.remove(uuid);
        if (att != null) {
            try { att.remove(); } catch (Throwable ignored) {}
        }
    }

    /**
     * Cleans up all attachments upon plugin disable.
     */
    public void clearAllAttachments() {
        for (org.bukkit.permissions.PermissionAttachment att : attachments.values()) {
            try { att.remove(); } catch (Throwable ignored) {}
        }
        attachments.clear();
    }

    public boolean isLuckPermsHooked() {
        return luckPermsHooked;
    }

    @NotNull
    public java.util.List<String> getLuckPermsGroups() {
        if (!luckPermsHooked) {
            return java.util.Arrays.asList("default", "vip", "mvp", "admin");
        }
        try {
            return LuckPermsHook.getLoadedGroups();
        } catch (Throwable t) {
            return java.util.Arrays.asList("default", "vip", "mvp", "admin");
        }
    }

    public boolean hasGroupPermission(@NotNull String group, @NotNull String permission) {
        if (!luckPermsHooked) return false;
        try {
            return LuckPermsHook.hasGroupPermission(group, permission);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean toggleGroupPermission(@NotNull String group, @NotNull String permission) {
        if (!luckPermsHooked) return false;
        try {
            return LuckPermsHook.toggleGroupPermission(group, permission);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean setGroupPermission(@NotNull String group, @NotNull String permission, boolean value) {
        if (!luckPermsHooked) return false;
        try {
            return LuckPermsHook.setGroupPermission(group, permission, value);
        } catch (Throwable t) {
            return false;
        }
    }

    @NotNull
    public String getPrimaryGroup(@NotNull Player player) {
        if (player == null) return "default";
        if (luckPermsHooked) {
            try {
                String grp = LuckPermsHook.getPrimaryGroup(player);
                if (grp != null && !grp.isEmpty()) return grp;
            } catch (Throwable ignored) {}
        }
        // Vanilla Scoreboard Team name fallback
        try {
            org.bukkit.scoreboard.Scoreboard sb = player.getScoreboard();
            if (sb != null) {
                org.bukkit.scoreboard.Team team = sb.getEntryTeam(player.getName());
                if (team != null && team.getName() != null && !team.getName().isEmpty()) {
                    return team.getName();
                }
            }
        } catch (Throwable ignored) {}
        return player.isOp() ? "admin" : "default";
    }

    @NotNull
    public String getPlayerPrefix(@NotNull Player player) {
        if (player == null) return "";
        if (luckPermsHooked) {
            try {
                String p = LuckPermsHook.getPlayerPrefix(player);
                if (p != null && !p.isEmpty()) return p;
            } catch (Throwable ignored) {}
        }
        // Vanilla Scoreboard Team prefix fallback
        try {
            org.bukkit.scoreboard.Scoreboard sb = player.getScoreboard();
            if (sb != null) {
                org.bukkit.scoreboard.Team team = sb.getEntryTeam(player.getName());
                if (team != null && team.getPrefix() != null && !team.getPrefix().isEmpty()) {
                    return team.getPrefix();
                }
            }
            if (org.bukkit.Bukkit.getScoreboardManager() != null) {
                org.bukkit.scoreboard.Scoreboard mainSb = org.bukkit.Bukkit.getScoreboardManager().getMainScoreboard();
                if (mainSb != null) {
                    org.bukkit.scoreboard.Team team = mainSb.getEntryTeam(player.getName());
                    if (team != null && team.getPrefix() != null && !team.getPrefix().isEmpty()) {
                        return team.getPrefix();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    @NotNull
    public String getPlayerSuffix(@NotNull Player player) {
        if (player == null) return "";
        if (luckPermsHooked) {
            try {
                String s = LuckPermsHook.getPlayerSuffix(player);
                if (s != null && !s.isEmpty()) return s;
            } catch (Throwable ignored) {}
        }
        // Vanilla Scoreboard Team suffix fallback
        try {
            org.bukkit.scoreboard.Scoreboard sb = player.getScoreboard();
            if (sb != null) {
                org.bukkit.scoreboard.Team team = sb.getEntryTeam(player.getName());
                if (team != null && team.getSuffix() != null && !team.getSuffix().isEmpty()) {
                    return team.getSuffix();
                }
            }
            if (org.bukkit.Bukkit.getScoreboardManager() != null) {
                org.bukkit.scoreboard.Scoreboard mainSb = org.bukkit.Bukkit.getScoreboardManager().getMainScoreboard();
                if (mainSb != null) {
                    org.bukkit.scoreboard.Team team = mainSb.getEntryTeam(player.getName());
                    if (team != null && team.getSuffix() != null && !team.getSuffix().isEmpty()) {
                        return team.getSuffix();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public boolean grantPermission(@NotNull Player player, @NotNull String permission) {
        return grantPermission(player.getUniqueId(), permission);
    }

    public boolean revokePermission(@NotNull Player player, @NotNull String permission) {
        return revokePermission(player.getUniqueId(), permission);
    }

    @NotNull
    public String getPackPermissionNode(@NotNull String categoryId) {
        return "vebastickers.pack." + categoryId.toLowerCase();
    }
}
