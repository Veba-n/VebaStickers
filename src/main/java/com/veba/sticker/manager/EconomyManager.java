package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.hook.EconomyHook;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;

public class EconomyManager {

    private final StickerPlugin plugin;
    private final EconomyHook economyHook;

    public EconomyManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        this.economyHook = new EconomyHook(plugin);
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("economy.enabled", true);
    }

    public void setEnabled(boolean enabled) {
        plugin.getConfig().set("economy.enabled", enabled);
        plugin.saveConfig();
    }

    @NotNull
    public EconomyHook getEconomyHook() {
        return economyHook;
    }

    public enum PurchaseStatus {
        SUCCESS,
        ALREADY_OWNED,
        NOT_ENOUGH_FUNDS,
        ECONOMY_DISABLED,
        NOT_FOR_SALE,
        ERROR
    }

    public static class PurchaseResult {
        public final PurchaseStatus status;
        public final String message;

        public PurchaseResult(PurchaseStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        public boolean isSuccess() {
            return status == PurchaseStatus.SUCCESS;
        }
    }

    public double getStickerPrice(@NotNull Sticker sticker) {
        if (sticker.getPrice() > 0) {
            return sticker.getPrice();
        }
        return plugin.getConfig().getDouble("economy.default-sticker-price", 0.0);
    }

    public double getPackPrice(@NotNull StickerCategory category) {
        if (category.getPrice() > 0) {
            return category.getPrice();
        }
        return plugin.getConfig().getDouble("economy.default-pack-price", 0.0);
    }

    public double getBalance(@NotNull Player player) {
        if (economyHook.isVaultAvailable()) {
            return economyHook.getVaultBalance(player);
        }
        if (plugin.getPlayerDataManager() != null) {
            return plugin.getPlayerDataManager().getBalance(player.getUniqueId());
        }
        return 0.0;
    }

    public int getPoints(@NotNull Player player) {
        if (economyHook.isPlayerPointsAvailable()) {
            return economyHook.getPlayerPoints(player);
        }
        if (plugin.getPlayerDataManager() != null) {
            return plugin.getPlayerDataManager().getPlayerPoints(player.getUniqueId());
        }
        return 0;
    }

    public boolean withdraw(@NotNull Player player, double amount, @NotNull String currency) {
        if (amount <= 0) return true;
        if ("PLAYER_POINTS".equalsIgnoreCase(currency)) {
            if (economyHook.isPlayerPointsAvailable()) {
                return economyHook.withdrawPlayerPoints(player, (int) amount);
            }
            if (plugin.getPlayerDataManager() != null) {
                return plugin.getPlayerDataManager().withdrawPlayerPoints(player.getUniqueId(), (int) amount);
            }
            return false;
        } else {
            if (economyHook.isVaultAvailable()) {
                return economyHook.withdrawVault(player, amount);
            }
            if (plugin.getPlayerDataManager() != null) {
                return plugin.getPlayerDataManager().withdrawBalance(player.getUniqueId(), amount);
            }
            return false;
        }
    }

    public boolean deposit(@NotNull Player player, double amount, @NotNull String currency) {
        if (amount <= 0) return true;
        if ("PLAYER_POINTS".equalsIgnoreCase(currency)) {
            if (economyHook.isPlayerPointsAvailable()) {
                return economyHook.depositPlayerPoints(player, (int) amount);
            }
            if (plugin.getPlayerDataManager() != null) {
                return plugin.getPlayerDataManager().depositPlayerPoints(player.getUniqueId(), (int) amount);
            }
            return false;
        } else {
            if (economyHook.isVaultAvailable()) {
                return economyHook.depositVault(player, amount);
            }
            if (plugin.getPlayerDataManager() != null) {
                return plugin.getPlayerDataManager().depositBalance(player.getUniqueId(), amount);
            }
            return false;
        }
    }

    public boolean canAfford(@NotNull Player player, double price, @NotNull String currency) {
        if (price <= 0) return true;
        if ("PLAYER_POINTS".equalsIgnoreCase(currency)) {
            return getPoints(player) >= (int) price;
        } else {
            return getBalance(player) >= price;
        }
    }

    public String formatPrice(double price, @NotNull String currency) {
        if ("PLAYER_POINTS".equalsIgnoreCase(currency)) {
            return (int) price + " Points";
        }
        return "$" + String.format("%.2f", price);
    }

    public PurchaseResult purchaseSticker(@NotNull Player player, @NotNull Sticker sticker) {
        if (!isEnabled()) {
            return new PurchaseResult(PurchaseStatus.ECONOMY_DISABLED, "§cThe sticker shop is currently disabled!");
        }

        if (plugin.getPermissionManager().canUseSticker(player, sticker)) {
            return new PurchaseResult(PurchaseStatus.ALREADY_OWNED, "§eYou already have access to this sticker!");
        }

        double price = getStickerPrice(sticker);
        if (price <= 0) {
            return new PurchaseResult(PurchaseStatus.NOT_FOR_SALE, "§cThis sticker is not available for purchase!");
        }

        String currency = sticker.getCurrency();
        if (!canAfford(player, price, currency)) {
            return new PurchaseResult(PurchaseStatus.NOT_ENOUGH_FUNDS, "§cYou do not have enough funds! Price: " + formatPrice(price, currency));
        }

        boolean withdrawn = withdraw(player, price, currency);

        if (withdrawn) {
            plugin.getPlayerDataManager().addPurchasedSticker(player.getUniqueId(), sticker.getId());
            com.veba.sticker.util.SoundUtil.playLevelUp(player);
            return new PurchaseResult(PurchaseStatus.SUCCESS, "§aSuccessfully purchased sticker: " + sticker.getName() + " for " + formatPrice(price, currency) + "!");
        } else {
            return new PurchaseResult(PurchaseStatus.ERROR, "§cTransaction failed. Please try again later.");
        }
    }

    public PurchaseResult purchasePack(@NotNull Player player, @NotNull StickerCategory category) {
        if (!isEnabled()) {
            return new PurchaseResult(PurchaseStatus.ECONOMY_DISABLED, "§cThe sticker shop is currently disabled!");
        }

        if (plugin.getPermissionManager().canAccessCategory(player, category)) {
            return new PurchaseResult(PurchaseStatus.ALREADY_OWNED, "§eYou already have access to this pack!");
        }

        double price = getPackPrice(category);
        if (price <= 0) {
            return new PurchaseResult(PurchaseStatus.NOT_FOR_SALE, "§cThis pack is not available for purchase!");
        }

        String currency = category.getCurrency();
        if (!canAfford(player, price, currency)) {
            return new PurchaseResult(PurchaseStatus.NOT_ENOUGH_FUNDS, "§cYou do not have enough funds! Price: " + formatPrice(price, currency));
        }

        boolean withdrawn = withdraw(player, price, currency);

        if (withdrawn) {
            plugin.getPlayerDataManager().addPurchasedPack(player.getUniqueId(), category.getId());
            com.veba.sticker.util.SoundUtil.playSuccessChallenge(player);
            return new PurchaseResult(PurchaseStatus.SUCCESS, "§aSuccessfully purchased pack: " + category.getName() + " for " + formatPrice(price, currency) + "!");
        } else {
            return new PurchaseResult(PurchaseStatus.ERROR, "§cTransaction failed. Please try again later.");
        }
    }

    public void setStickerPrice(@NotNull String stickerId, double price, @NotNull String currency) {
        File file = new File(plugin.getDataFolder(), "stickers.yml");
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        String path = "stickers." + stickerId.toLowerCase();
        config.set(path + ".price", price);
        config.set(path + ".currency", currency.toUpperCase());
        try {
            config.save(file);
            plugin.getStickerManager().loadStickers();
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save sticker price: " + e.getMessage());
        }
    }

    public void setPackPrice(@NotNull String categoryId, double price, @NotNull String currency) {
        File file = new File(plugin.getDataFolder(), "stickers.yml");
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        String path = "categories." + categoryId.toLowerCase();
        config.set(path + ".price", price);
        config.set(path + ".currency", currency.toUpperCase());
        try {
            config.save(file);
            plugin.getStickerManager().loadStickers();
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save pack price: " + e.getMessage());
        }
    }
}
