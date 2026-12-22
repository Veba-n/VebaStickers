package com.veba.sticker.hook;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.types.PermissionNode;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public final class LuckPermsHook {

    private LuckPermsHook() {}

    public static boolean isAvailable() {
        try {
            return LuckPermsProvider.get() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // --- USER PERMISSIONS ---

    public static boolean givePermission(@NotNull Player player, @NotNull String permission) {
        return givePermission(player.getUniqueId(), permission);
    }

    public static boolean givePermission(@NotNull UUID uuid, @NotNull String permission) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(uuid);
            if (user != null) {
                user.data().add(Node.builder(permission).value(true).build());
                lp.getUserManager().saveUser(user);
                return true;
            } else {
                // Async load & save for offline players
                lp.getUserManager().loadUser(uuid).thenAcceptAsync(loadedUser -> {
                    if (loadedUser != null) {
                        loadedUser.data().add(Node.builder(permission).value(true).build());
                        lp.getUserManager().saveUser(loadedUser);
                    }
                });
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean takePermission(@NotNull Player player, @NotNull String permission) {
        return takePermission(player.getUniqueId(), permission);
    }

    public static boolean takePermission(@NotNull UUID uuid, @NotNull String permission) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(uuid);
            if (user != null) {
                user.data().remove(Node.builder(permission).build());
                lp.getUserManager().saveUser(user);
                return true;
            } else {
                lp.getUserManager().loadUser(uuid).thenAcceptAsync(loadedUser -> {
                    if (loadedUser != null) {
                        loadedUser.data().remove(Node.builder(permission).build());
                        lp.getUserManager().saveUser(loadedUser);
                    }
                });
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean hasUserPermission(@NotNull UUID uuid, @NotNull String permission) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(uuid);
            if (user != null) {
                return user.getCachedData().getPermissionData().checkPermission(permission).asBoolean();
            }
        } catch (Throwable ignored) {}
        return false;
    }

    @Nullable
    public static String getPrimaryGroup(@NotNull Player player) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                return user.getPrimaryGroup();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    @Nullable
    public static String getPlayerPrefix(@NotNull Player player) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                return user.getCachedData().getMetaData().getPrefix();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    @Nullable
    public static String getPlayerSuffix(@NotNull Player player) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                return user.getCachedData().getMetaData().getSuffix();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    // --- GROUP PERMISSIONS ---

    @NotNull
    public static List<String> getLoadedGroups() {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            Set<Group> groups = lp.getGroupManager().getLoadedGroups();
            List<String> list = groups.stream()
                    .map(Group::getName)
                    .sorted((a, b) -> {
                        // Place default first, then admin last or alphabetical
                        if ("default".equalsIgnoreCase(a)) return -1;
                        if ("default".equalsIgnoreCase(b)) return 1;
                        if ("admin".equalsIgnoreCase(a)) return 1;
                        if ("admin".equalsIgnoreCase(b)) return -1;
                        return a.compareToIgnoreCase(b);
                    })
                    .collect(Collectors.toList());
            return list;
        } catch (Throwable ignored) {
            return Arrays.asList("default", "vip", "mvp", "admin");
        }
    }

    public static boolean hasGroupPermission(@NotNull String groupName, @NotNull String permission) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            Group group = lp.getGroupManager().getGroup(groupName);
            if (group != null) {
                return group.getCachedData().getPermissionData().checkPermission(permission).asBoolean();
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean setGroupPermission(@NotNull String groupName, @NotNull String permission, boolean value) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            Group group = lp.getGroupManager().getGroup(groupName);
            if (group != null) {
                if (value) {
                    group.data().add(Node.builder(permission).value(true).build());
                } else {
                    group.data().remove(Node.builder(permission).build());
                }
                lp.getGroupManager().saveGroup(group);
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean toggleGroupPermission(@NotNull String groupName, @NotNull String permission) {
        boolean current = hasGroupPermission(groupName, permission);
        return setGroupPermission(groupName, permission, !current);
    }
}
