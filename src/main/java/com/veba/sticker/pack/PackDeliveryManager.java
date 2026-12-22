package com.veba.sticker.pack;

import com.veba.sticker.StickerPlugin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Central Pack Delivery orchestrator with 3-layer fallback chain.
 *
 * Delivery Priority:
 *   1. Internal HTTP Server (port 8085-8095)
 *   2. server.properties native resource-pack mechanism
 *   3. External URL from config (CDN, GitHub, etc.)
 *
 * If the internal HTTP server cannot bind any port (e.g. shared hosting),
 * the manager automatically falls back to writing the pack URL into
 * server.properties so Minecraft's native mechanism handles delivery.
 */
public class PackDeliveryManager {

    private final StickerPlugin plugin;
    private final PackHttpServer httpServer;
    private final ServerPropertiesPackProvider serverPropsProvider;

    private DeliveryMethod activeMethod = DeliveryMethod.NONE;
    private boolean initialized = false;

    public enum DeliveryMethod {
        INTERNAL_HTTP("Internal HTTP Server"),
        SERVER_PROPERTIES("server.properties Native"),
        EXTERNAL_URL("External URL"),
        NONE("Not Configured");

        private final String displayName;

        DeliveryMethod(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public PackDeliveryManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        this.httpServer = new PackHttpServer(plugin);
        this.serverPropsProvider = new ServerPropertiesPackProvider(plugin);
    }

    /**
     * Initialize pack delivery by detecting the best available method.
     * Called once during plugin startup.
     */
    public void initialize() {
        if (initialized) {
            shutdown();
        }

        String strategy = plugin.getConfig().getString("pack-delivery.strategy", "AUTO").toUpperCase();

        switch (strategy) {
            case "HTTP":
                tryHttpServer();
                break;
            case "SERVER_PROPERTIES":
                tryServerProperties();
                break;
            case "EXTERNAL":
                tryExternalUrl();
                break;
            case "AUTO":
            default:
                autoDetect();
                break;
        }

        initialized = true;
        plugin.getLogger().info("[PackDelivery] Active delivery method: " + activeMethod.getDisplayName());
    }

    /**
     * AUTO detection — tries methods in priority order.
     */
    private void autoDetect() {
        if (plugin.getConfigManager().isHttpServerEnabled()) {
            if (tryHttpServer()) return;
        }

        // HTTP failed — try server.properties fallback
        boolean fallbackEnabled = plugin.getConfig().getBoolean("pack-delivery.fallback-to-server-properties", true);
        if (fallbackEnabled) {
            if (tryServerProperties()) return;
        }

        // Try external URL from config
        if (tryExternalUrl()) return;

        // Nothing worked
        activeMethod = DeliveryMethod.NONE;
        plugin.getLogger().warning("[PackDelivery] No pack delivery method available! " +
                "Players will not receive the resource pack automatically. " +
                "Configure http-server.port, pack-delivery.fallback-url, or resource-pack.url in config.yml.");
    }

    /**
     * Attempt to start the internal HTTP server.
     */
    private boolean tryHttpServer() {
        int port = plugin.getConfigManager().getHttpServerPort();
        httpServer.start(port);

        if (httpServer.isRunning()) {
            activeMethod = DeliveryMethod.INTERNAL_HTTP;
            return true;
        }

        plugin.getLogger().warning("[PackDelivery] Internal HTTP server failed on ports " +
                port + "-" + (port + 10) + ". Trying fallback methods...");
        return false;
    }

    /**
     * Attempt to configure server.properties for native pack delivery.
     */
    private boolean tryServerProperties() {
        try {
            String packUrl = resolvePackUrlForServerProperties();
            if (packUrl == null || packUrl.isEmpty()) {
                plugin.getLogger().warning("[PackDelivery] Cannot use server.properties fallback: " +
                        "no external URL configured. Set 'pack-delivery.fallback-url' in config.yml.");
                return false;
            }

            String sha1 = plugin.getResourcePackManager().getCachedSha1();
            boolean written = serverPropsProvider.writePackUrl(packUrl, sha1);

            if (written) {
                activeMethod = DeliveryMethod.SERVER_PROPERTIES;
                plugin.getLogger().info("[PackDelivery] server.properties updated with resource-pack URL. " +
                        "Pack will be delivered via Minecraft's native mechanism on next player join. " +
                        "NOTE: A server restart may be required for this to take effect.");
                return true;
            }
        } catch (Exception e) {
            plugin.getLogger().warning("[PackDelivery] server.properties fallback failed: " + e.getMessage());
        }
        return false;
    }

    /**
     * Use an external URL from config.
     */
    private boolean tryExternalUrl() {
        String fallbackUrl = plugin.getConfig().getString("pack-delivery.fallback-url", "");
        if (fallbackUrl != null && !fallbackUrl.trim().isEmpty()) {
            activeMethod = DeliveryMethod.EXTERNAL_URL;
            return true;
        }

        String configUrl = plugin.getConfigManager().getPackUrl();
        if (configUrl != null && !configUrl.trim().isEmpty()) {
            activeMethod = DeliveryMethod.EXTERNAL_URL;
            return true;
        }

        return false;
    }

    /**
     * Safely queries client protocol version from ViaVersion via reflection if available.
     * Returns -1 if ViaVersion is not installed or player is null.
     */
    public int getClientProtocolVersion(@Nullable Player player) {
        if (player == null) return -1;
        try {
            if (plugin.getServer().getPluginManager().isPluginEnabled("ViaVersion")) {
                Class<?> viaClass = Class.forName("com.viaversion.viaversion.api.Via");
                Object api = viaClass.getMethod("getAPI").invoke(null);
                if (api != null) {
                    Object version = api.getClass().getMethod("getPlayerVersion", java.util.UUID.class)
                            .invoke(api, player.getUniqueId());
                    if (version instanceof Number) {
                        return ((Number) version).intValue();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    @NotNull
    private String buildSmartQueryParams(@Nullable Player player) {
        if (player == null) return "";
        int proto = getClientProtocolVersion(player);
        if (proto > 0) {
            String target = proto <= 340 ? "legacy" : (proto < 764 ? "standard" : "modern");
            return "?proto=" + proto + "&target=" + target;
        }
        return "";
    }

    /**
     * Resolve the pack URL appropriate for the current delivery method.
     */
    @NotNull
    public String resolvePackUrl(@Nullable Player player) {
        String smartParams = buildSmartQueryParams(player);
        switch (activeMethod) {
            case INTERNAL_HTTP:
                String publicUrl = plugin.getConfig().getString("http-server.public-url", "").trim();
                if (!publicUrl.isEmpty()) {
                    if (!publicUrl.endsWith(".zip") && !publicUrl.endsWith("/pack.zip")) {
                        publicUrl = publicUrl.endsWith("/") ? publicUrl + "pack.zip" : publicUrl + "/pack.zip";
                    }
                    return publicUrl + smartParams;
                }
                if (httpServer.isRunning()) {
                    String host = plugin.getResourcePackManager().getServerHostIp(player);
                    return "http://" + host + ":" + httpServer.getPort() + "/pack.zip" + smartParams;
                }
                // HTTP server died — try to recover
                plugin.getLogger().warning("[PackDelivery] HTTP server is no longer running, attempting recovery...");
                if (tryHttpServer()) {
                    String host = plugin.getResourcePackManager().getServerHostIp(player);
                    return "http://" + host + ":" + httpServer.getPort() + "/pack.zip" + smartParams;
                }
                // Fall through to next method
                if (tryExternalUrl()) {
                    return resolveExternalUrl() + smartParams;
                }
                return "";

            case SERVER_PROPERTIES:
                // server.properties handles delivery natively — return URL for reference
                return resolvePackUrlForServerProperties();

            case EXTERNAL_URL:
                return resolveExternalUrl() + smartParams;

            default:
                return "";
        }
    }

    @NotNull
    private String resolveExternalUrl() {
        String fallbackUrl = plugin.getConfig().getString("pack-delivery.fallback-url", "");
        if (fallbackUrl != null && !fallbackUrl.trim().isEmpty()) {
            return fallbackUrl.trim();
        }
        String configUrl = plugin.getConfigManager().getPackUrl();
        if (configUrl != null && !configUrl.trim().isEmpty()) {
            return configUrl.trim();
        }
        return "";
    }

    @Nullable
    private String resolvePackUrlForServerProperties() {
        String fallbackUrl = plugin.getConfig().getString("pack-delivery.fallback-url", "");
        if (fallbackUrl != null && !fallbackUrl.trim().isEmpty()) {
            return fallbackUrl.trim();
        }
        String configUrl = plugin.getConfigManager().getPackUrl();
        if (configUrl != null && !configUrl.trim().isEmpty()) {
            return configUrl.trim();
        }
        return null;
    }

    /**
     * Reinitialize (called on /reload).
     */
    public void reinitialize() {
        shutdown();
        initialize();
    }

    /**
     * Clean shutdown.
     */
    public void shutdown() {
        httpServer.stop();
        initialized = false;
        activeMethod = DeliveryMethod.NONE;
    }

    // ── Getters ─────────────────────────────────────────────────────────────

    public DeliveryMethod getActiveMethod() {
        return activeMethod;
    }

    public PackHttpServer getHttpServer() {
        return httpServer;
    }

    public ServerPropertiesPackProvider getServerPropsProvider() {
        return serverPropsProvider;
    }

    public boolean isHttpRunning() {
        return httpServer.isRunning();
    }

    public int getHttpPort() {
        return httpServer.getPort();
    }
}
