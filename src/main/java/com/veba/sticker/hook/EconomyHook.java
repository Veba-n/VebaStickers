package com.veba.sticker.hook;

import com.veba.sticker.StickerPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Enterprise multi-currency Economy Hook with Zero-Dependency safety.
 * Encapsulates Vault and PlayerPoints so that when external plugins are absent,
 * the JVM will never throw NoClassDefFoundError or ClassNotFoundException.
 */
public class EconomyHook {

    private final StickerPlugin plugin;
    private VaultProvider vaultProvider = null;
    private Object playerPointsAPI = null;
    private Method ppGetPointsMethod = null;
    private Method ppTakePointsMethod = null;
    private Method ppGivePointsMethod = null;

    public EconomyHook(StickerPlugin plugin) {
        this.plugin = plugin;
        setupVault();
        setupPlayerPoints();
    }

    private void setupVault() {
        try {
            if (Bukkit.getServer() == null || Bukkit.getPluginManager() == null || !Bukkit.getPluginManager().isPluginEnabled("Vault")) {
                return;
            }
            Class.forName("net.milkbowl.vault.economy.Economy");
            VaultProvider provider = new VaultProvider();
            if (provider.isValid()) {
                this.vaultProvider = provider;
                if (plugin != null) plugin.getLogger().info("[Hook] Vault Economy integrated: " + provider.getName());
            }
        } catch (Throwable t) {
            if (plugin != null) plugin.getLogger().warning("[Hook] Vault detected but failed to initialize provider: " + t.getMessage());
        }
    }

    private void setupPlayerPoints() {
        try {
            if (Bukkit.getServer() == null || Bukkit.getPluginManager() == null || !Bukkit.getPluginManager().isPluginEnabled("PlayerPoints")) {
                return;
            }
            org.bukkit.plugin.Plugin ppPlugin = Bukkit.getPluginManager().getPlugin("PlayerPoints");
            if (ppPlugin != null) {
                Method getApiMethod = ppPlugin.getClass().getMethod("getAPI");
                this.playerPointsAPI = getApiMethod.invoke(ppPlugin);
                if (playerPointsAPI != null) {
                    Class<?> apiClass = playerPointsAPI.getClass();
                    this.ppGetPointsMethod = apiClass.getMethod("look", UUID.class);
                    this.ppTakePointsMethod = apiClass.getMethod("take", UUID.class, int.class);
                    this.ppGivePointsMethod = apiClass.getMethod("give", UUID.class, int.class);
                    plugin.getLogger().info("[Hook] PlayerPoints integrated successfully!");
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[Hook] PlayerPoints detected but failed to hook API: " + t.getMessage());
        }
    }

    public boolean isVaultAvailable() {
        return vaultProvider != null && vaultProvider.isValid();
    }

    public boolean isPlayerPointsAvailable() {
        return playerPointsAPI != null && ppGetPointsMethod != null;
    }

    public double getVaultBalance(Player player) {
        if (!isVaultAvailable() || player == null) return 0.0;
        try {
            return vaultProvider.getBalance(player);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    public boolean withdrawVault(Player player, double amount) {
        if (!isVaultAvailable() || player == null || amount <= 0) return false;
        try {
            return vaultProvider.withdraw(player, amount);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean depositVault(Player player, double amount) {
        if (!isVaultAvailable() || player == null || amount <= 0) return false;
        try {
            return vaultProvider.deposit(player, amount);
        } catch (Throwable t) {
            return false;
        }
    }

    public int getPlayerPoints(Player player) {
        if (!isPlayerPointsAvailable() || player == null) return 0;
        try {
            Object res = ppGetPointsMethod.invoke(playerPointsAPI, player.getUniqueId());
            return res instanceof Integer ? (Integer) res : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    public boolean withdrawPlayerPoints(Player player, int points) {
        if (!isPlayerPointsAvailable() || player == null || points <= 0) return false;
        try {
            Object res = ppTakePointsMethod.invoke(playerPointsAPI, player.getUniqueId(), points);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean depositPlayerPoints(Player player, int points) {
        if (!isPlayerPointsAvailable() || player == null || points <= 0) return false;
        try {
            Object res = ppGivePointsMethod.invoke(playerPointsAPI, player.getUniqueId(), points);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Isolated provider for Vault Economy to eliminate classloading errors
     * when Vault is not installed on the server.
     */
    private static class VaultProvider {
        private final net.milkbowl.vault.economy.Economy economy;

        VaultProvider() {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            this.economy = (rsp != null) ? rsp.getProvider() : null;
        }

        boolean isValid() {
            return economy != null;
        }

        String getName() {
            return economy != null ? economy.getName() : "None";
        }

        double getBalance(Player player) {
            return (economy != null && player != null) ? economy.getBalance(player) : 0.0;
        }

        boolean withdraw(Player player, double amount) {
            if (economy == null || player == null || amount <= 0) return false;
            net.milkbowl.vault.economy.EconomyResponse response = economy.withdrawPlayer(player, amount);
            return response != null && response.transactionSuccess();
        }

        boolean deposit(Player player, double amount) {
            if (economy == null || player == null || amount <= 0) return false;
            net.milkbowl.vault.economy.EconomyResponse response = economy.depositPlayer(player, amount);
            return response != null && response.transactionSuccess();
        }
    }
}
