package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.pack.PackDeliveryManager;
import com.veba.sticker.pack.PackHttpServer;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.util.*;

public class ResourcePackManager {

    private final StickerPlugin plugin;
    private PackDeliveryManager deliveryManager;
    private final Set<UUID> loadedPlayers = new HashSet<>();
    private String cachedSha1 = "";

    public ResourcePackManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Initialize the delivery manager and start pack serving.
     * Called after all managers are constructed in StickerPlugin.onEnable().
     */
    public void initDelivery() {
        this.deliveryManager = new PackDeliveryManager(plugin);
        this.deliveryManager.initialize();
        updateCachedSha1();
    }

    /**
     * Legacy init (kept for backward compatibility, delegates to initDelivery).
     */
    public void initServer() {
        initDelivery();
    }

    public synchronized void updateCachedSha1() {
        File zipFile = getPackZipFile();
        if (zipFile != null && zipFile.exists()) {
            try {
                this.cachedSha1 = calculateSha1(zipFile);
                plugin.getLogger().info("Resource Pack SHA-1: " + cachedSha1);
            } catch (Exception e) {
                plugin.getLogger().warning("SHA-1 calculation failed: " + e.getMessage());
            }
        }
    }

    @Nullable
    public File getPackZipFile() {
        File f1 = new File(plugin.getDataFolder(), "VebaStickers_ResourcePack.zip");
        if (f1.exists()) return f1;
        File f2 = new File(plugin.getDataFolder().getParentFile().getParentFile(), "VebaStickers_ResourcePack.zip");
        if (f2.exists()) return f2;
        return f1;
    }

    public static final UUID PACK_UUID = UUID.nameUUIDFromBytes("VebaStickers_Pack".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    // ── Host / URL Resolution (Domain & Nginx Aware) ────────────────────────

    /**
     * Resolves the server host for pack URLs.
     *
     * Priority:
     *   1. config "http-server.public-url" — full base URL (e.g. https://pack.myserver.com)
     *      Use this behind nginx/caddy reverse proxy with a custom domain.
     *   2. config "http-server.host" — IP or hostname (e.g. mc.myserver.com)
     *      Appended with port for direct HTTP access.
     *   3. "auto" — detect from network interfaces.
     */
    @NotNull
    public String getServerHostIp(@Nullable Player player) {
        // 1. Check for full public URL override (nginx/domain scenario)
        String publicUrl = plugin.getConfig().getString("http-server.public-url", "");
        if (publicUrl != null && !publicUrl.trim().isEmpty()) {
            // Return just the host part — the URL itself is handled in resolvePackUrl
            try {
                URI uri = URI.create(publicUrl.trim());
                return uri.getHost();
            } catch (Exception ignored) {}
        }

        // 2. Manual host override
        String host = plugin.getConfigManager().getHttpServerHost();
        if (host != null && !host.trim().isEmpty() && !host.equalsIgnoreCase("auto")) {
            return host.trim();
        }

        // 3. Auto-detect from player connection or network interfaces
        if (player != null && player.getAddress() != null) {
            java.net.InetAddress clientAddr = player.getAddress().getAddress();
            if (clientAddr != null && (clientAddr.isLoopbackAddress()
                    || clientAddr.getHostAddress().equals("127.0.0.1")
                    || clientAddr.getHostAddress().equals("0:0:0:0:0:0:0:1"))) {
                return "127.0.0.1";
            }
        }

        // 4. Scan physical network interfaces, ignoring docker/bridges/virtual
        try {
            Enumeration<java.net.NetworkInterface> interfaces = java.net.NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                java.net.NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp() || iface.isVirtual()) continue;

                String name = iface.getName().toLowerCase();
                if (name.startsWith("docker") || name.startsWith("br-") || name.startsWith("veth") ||
                    name.startsWith("virbr") || name.startsWith("tun") || name.startsWith("tap")) {
                    continue;
                }

                Enumeration<java.net.InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    java.net.InetAddress addr = addresses.nextElement();
                    if (addr instanceof java.net.Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    @NotNull
    public String getServerHostIp() {
        return getServerHostIp(null);
    }

    /**
     * Resolve the texture URL for a sticker image (used in Bedrock forms).
     */
    @Nullable
    public String resolveTextureUrl(@Nullable Player player, @NotNull Sticker sticker) {
        if (deliveryManager == null || !deliveryManager.isHttpRunning()) {
            return null;
        }
        String baseUrl = resolvePackBaseUrl(player);
        if (baseUrl.isEmpty()) return null;

        // Strip trailing /pack.zip or similar, replace with /textures/
        try {
            URI uri = URI.create(baseUrl);
            String base = uri.getScheme() + "://" + uri.getAuthority();
            return base + "/textures/" + sticker.getId() + ".png";
        } catch (Exception e) {
            String host = getServerHostIp(player);
            return "http://" + host + ":" + deliveryManager.getHttpPort() + "/textures/" + sticker.getId() + ".png";
        }
    }

    /**
     * Resolve the full pack download URL, respecting domain/nginx/public-url config.
     *
     * Configuration scenarios:
     *
     * 1. Direct HTTP (default):
     *    http-server.host: auto → http://1.2.3.4:8085/pack.zip
     *
     * 2. Custom domain (no reverse proxy):
     *    http-server.host: mc.myserver.com → http://mc.myserver.com:8085/pack.zip
     *
     * 3. Nginx reverse proxy:
     *    http-server.public-url: https://pack.myserver.com → https://pack.myserver.com/pack.zip
     *    (nginx config: proxy_pass http://localhost:8085;)
     *
     * 4. External CDN:
     *    pack-delivery.fallback-url: https://cdn.example.com/VebaStickers.zip
     */
    @NotNull
    public String resolvePackUrl(@Nullable Player player) {
        return resolvePackBaseUrl(player);
    }

    @NotNull
    private String resolvePackBaseUrl(@Nullable Player player) {
        // 1. Honor PackDeliveryManager strategy (AUTO / HTTP / EXTERNAL / SERVER_PROPERTIES) & smart params
        if (deliveryManager != null) {
            String resolved = deliveryManager.resolvePackUrl(player);
            if (!resolved.isEmpty()) {
                return resolved;
            }
        }

        // 2. Public URL override fallback when deliveryManager is uninitialized
        String publicUrl = plugin.getConfig().getString("http-server.public-url", "");
        if (publicUrl != null && !publicUrl.trim().isEmpty()) {
            String url = publicUrl.trim();
            if (!url.endsWith(".zip") && !url.endsWith("/pack.zip")) {
                url = url.endsWith("/") ? url + "pack.zip" : url + "/pack.zip";
            }
            return url;
        }

        // 3. Legacy config URL
        String configuredUrl = plugin.getConfigManager().getPackUrl();
        if (configuredUrl != null && !configuredUrl.trim().isEmpty()) {
            return configuredUrl.trim();
        }

        return "";
    }

    // ── Pack Sending ────────────────────────────────────────────────────────

    public void sendPack(@NotNull Player player, boolean force) {
        updateCachedSha1();
        String url = resolvePackUrl(player);

        if (url.isEmpty()) {
            plugin.getLogger().warning("[Pack] Cannot send pack to " + player.getName() +
                    ": no delivery method available. Configure http-server or pack-delivery in config.yml.");
            return;
        }

        String promptMsg = plugin.getConfigManager().getPackPrompt();
        Component prompt = ColorUtil.parse(promptMsg != null && !promptMsg.isEmpty() ? promptMsg :
                "<gradient:#FF8C00:#FFD700><b>✦ Veba Sticker Pack ✦</b></gradient><newline><gray>Please download the pack to see HD stickers and custom emojis in chat.</gray>");

        plugin.getLogger().info("[Pack] Sending resource pack to " + player.getName() + ": " + url + " (SHA-1: " + cachedSha1 + ")");

        try {
            byte[] hashBytes = (cachedSha1 != null && !cachedSha1.isEmpty()) ? hexStringToByteArray(cachedSha1) : null;
            
            // Modern Paper UUID overload
            player.setResourcePack(PACK_UUID, url, hashBytes, prompt, force);
        } catch (Throwable t1) {
            try {
                // Paper/Adventure legacy overload
                byte[] hashBytes = (cachedSha1 != null && !cachedSha1.isEmpty()) ? hexStringToByteArray(cachedSha1) : null;
                player.setResourcePack(url, hashBytes, prompt, force);
            } catch (Throwable t2) {
                try {
                    // Fallback Bukkit method
                    player.setResourcePack(url, cachedSha1, force, prompt);
                } catch (Throwable t3) {
                    player.setResourcePack(url);
                }
            }
        }
    }

    public void purgeCacheAndPrompt(@Nullable org.bukkit.command.CommandSender initiator, @Nullable Player target, boolean allPlayers) {
        plugin.getLogger().info("[Pack] Purging resource pack cache and resetting prompt choices...");

        // 1. Force dynamic pack manager to regenerate pack fresh
        if (plugin.getDynamicPackManager() != null) {
            plugin.getDynamicPackManager().generateAndSyncPack();
        }

        // 2. Clear loaded players
        loadedPlayers.clear();

        // 3. Recalculate SHA-1
        updateCachedSha1();

        // 4. Reset prompt choices and open setup menu (local dev PrismLauncher paths intentionally omitted)
        if (allPlayers) {
            for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                clearPack(p);
                plugin.getPlayerDataManager().resetPackPrompt(p.getUniqueId());
                com.veba.sticker.util.SchedulerUtil.runEntity(plugin, p, () -> {
                    new com.veba.sticker.gui.PackPromptMenu(plugin, p).open();
                });
            }
            if (initiator != null) {
                initiator.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Cache and preferences reset!</b> Setup menu opened for all players (<yellow>SHA-1: " + (cachedSha1.length() >= 8 ? cachedSha1.substring(0, 8) : cachedSha1) + "...</yellow>).</green>"));
            }
        } else if (target != null) {
            clearPack(target);
            plugin.getPlayerDataManager().resetPackPrompt(target.getUniqueId());
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, target, () -> {
                new com.veba.sticker.gui.PackPromptMenu(plugin, target).open();
            });
            if (initiator != null && !initiator.equals(target)) {
                initiator.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Reset cache and preferences for " + target.getName() + "</b>, setup menu opened.</green>"));
            }
            target.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Your pack cache and preferences have been reset!</b> Please choose your preference in the menu.</green>"));
        } else if (initiator instanceof Player) {
            Player p = (Player) initiator;
            clearPack(p);
            plugin.getPlayerDataManager().resetPackPrompt(p.getUniqueId());
            com.veba.sticker.util.SchedulerUtil.runEntity(plugin, p, () -> {
                new com.veba.sticker.gui.PackPromptMenu(plugin, p).open();
            });
            p.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Your pack cache and preferences have been reset!</b> Please choose your preference in the menu.</green>"));
        } else if (initiator != null) {
            initiator.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Cache cleared!</b> To reset preferences for all players and open menu: <yellow>/vsa remove-cache all</yellow></green>"));
        }
    }

    public void purgeCacheAndResend(@Nullable org.bukkit.command.CommandSender initiator, boolean allPlayers) {
        purgeCacheAndPrompt(initiator, initiator instanceof Player ? (Player) initiator : null, allPlayers);
    }

    public void clearPack(@NotNull Player player) {
        try {
            java.lang.reflect.Method m = player.getClass().getMethod("removeResourcePacks");
            m.invoke(player);
        } catch (Throwable ignored) {
            try {
                java.lang.reflect.Method m = player.getClass().getMethod("removeResourcePack", UUID.class);
                m.invoke(player, PACK_UUID);
            } catch (Throwable ignored2) {}
        }
    }

    public void clearAndSendPack(@NotNull Player player) {
        clearPack(player);
        sendPack(player, true);
    }

    // ── Pack Status Tracking ────────────────────────────────────────────────

    public enum PackStatus {
        NOT_SENT("<gray>Not Sent</gray>"),
        PROMPTED("<yellow>Prompted</yellow>"),
        ACCEPTED("<gold>Downloading</gold>"),
        LOADED("<green>Loaded</green>"),
        FAILED("<red>Failed</red>"),
        DECLINED("<dark_red>Declined</dark_red>");

        private final String display;

        PackStatus(String display) {
            this.display = display;
        }

        public String getDisplay() {
            return display;
        }
    }

    private final Map<UUID, PackStatus> playerStatuses = new java.util.concurrent.ConcurrentHashMap<>();

    public void markLoaded(@NotNull UUID uuid) {
        playerStatuses.put(uuid, PackStatus.LOADED);
        loadedPlayers.add(uuid);
    }

    public void markUnloaded(@NotNull UUID uuid) {
        playerStatuses.remove(uuid);
        loadedPlayers.remove(uuid);
    }

    public void setStatus(@NotNull UUID uuid, @NotNull PackStatus status) {
        playerStatuses.put(uuid, status);
        if (status == PackStatus.LOADED) {
            loadedPlayers.add(uuid);
        } else {
            loadedPlayers.remove(uuid);
        }
    }

    @NotNull
    public PackStatus getStatus(@NotNull UUID uuid) {
        return playerStatuses.getOrDefault(uuid, PackStatus.NOT_SENT);
    }

    public boolean isLoaded(@NotNull UUID uuid) {
        return playerStatuses.get(uuid) == PackStatus.LOADED || loadedPlayers.contains(uuid);
    }

    public int getLoadedCount() {
        return (int) playerStatuses.values().stream().filter(s -> s == PackStatus.LOADED).count();
    }

    public int getFailedCount() {
        return (int) playerStatuses.values().stream().filter(s -> s == PackStatus.FAILED).count();
    }

    public String getCachedSha1() {
        return cachedSha1 != null ? cachedSha1 : "";
    }

    // ── Delivery Info (for Admin Panel) ─────────────────────────────────────

    /**
     * Get current delivery method info for admin dashboard display.
     */
    @NotNull
    public String getDeliveryMethodDisplay() {
        if (deliveryManager == null) return "Not initialized";
        return deliveryManager.getActiveMethod().getDisplayName();
    }

    /**
     * Get the active delivery method enum.
     */
    @NotNull
    public PackDeliveryManager.DeliveryMethod getDeliveryMethod() {
        if (deliveryManager == null) return PackDeliveryManager.DeliveryMethod.NONE;
        return deliveryManager.getActiveMethod();
    }

    /**
     * Get pack delivery status summary for admin panel.
     */
    @NotNull
    public Map<String, String> getDeliveryStatusSummary() {
        Map<String, String> summary = new LinkedHashMap<>();
        summary.put("method", getDeliveryMethodDisplay());
        summary.put("url", resolvePackUrl(null));
        summary.put("sha1", getCachedSha1());

        File zip = getPackZipFile();
        summary.put("pack_size", (zip != null && zip.exists())
                ? String.format("%.2f MB", zip.length() / (1024.0 * 1024.0))
                : "Not generated");

        if (deliveryManager != null && deliveryManager.isHttpRunning()) {
            summary.put("http_port", String.valueOf(deliveryManager.getHttpPort()));
            summary.put("http_downloads", String.valueOf(deliveryManager.getHttpServer().getTotalDownloads()));
            summary.put("http_bytes_served", formatBytes(deliveryManager.getHttpServer().getTotalBytesServed()));
        }

        summary.put("players_loaded", String.valueOf(getLoadedCount()));
        summary.put("players_failed", String.valueOf(getFailedCount()));

        // Domain/nginx status
        String publicUrl = plugin.getConfig().getString("http-server.public-url", "");
        if (publicUrl != null && !publicUrl.trim().isEmpty()) {
            summary.put("public_url", publicUrl.trim());
            summary.put("reverse_proxy", "Configured (nginx/caddy)");
        }

        return summary;
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    // ── Shutdown ─────────────────────────────────────────────────────────────

    public void shutdown() {
        if (deliveryManager != null) {
            deliveryManager.shutdown();
        }
        loadedPlayers.clear();
        playerStatuses.clear();
    }

    // ── Utilities ────────────────────────────────────────────────────────────

    private static String calculateSha1(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream is = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = is.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static byte[] hexStringToByteArray(String s) {
        s = s.trim().toLowerCase();
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }

    public PackHttpServer getHttpServer() {
        if (deliveryManager != null) {
            return deliveryManager.getHttpServer();
        }
        return null;
    }

    public PackDeliveryManager getDeliveryManager() {
        return deliveryManager;
    }
}
