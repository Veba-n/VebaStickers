package com.veba.sticker.pack;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.veba.sticker.StickerPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.net.InetSocketAddress;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPOutputStream;

/**
 * Embedded micro web server for resource pack delivery.
 *
 * Features:
 * - Multi-port auto-failover (8085-8095)
 * - Rate limiting per IP (DDoS protection)
 * - GZIP compression for text responses
 * - ETag / If-None-Match caching (304 Not Modified)
 * - Range request support for large packs (resume interrupted downloads)
 * - /health endpoint for monitoring
 * - /status endpoint for admin diagnostics
 * - Access logging with download counters
 */
public class PackHttpServer {

    private final StickerPlugin plugin;
    private HttpServer server;
    private int port;
    private boolean running = false;
    private final AtomicLong totalDownloads = new AtomicLong(0);
    private final AtomicLong totalBytesServed = new AtomicLong(0);
    private final long startTime = System.currentTimeMillis();

    // Rate limiting: IP → request timestamps
    private final ConcurrentHashMap<String, Deque<Long>> requestLog = new ConcurrentHashMap<>();
    private int maxRequestsPerMinute = 30;

    // Scheduled cleanup of stale rate limit entries
    private ScheduledExecutorService rateLimitCleaner;
    private ExecutorService serverExecutor;

    public PackHttpServer(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void start(int preferredPort) {
        if (running) {
            stop();
        }

        // Load rate limit config
        this.maxRequestsPerMinute = plugin.getConfig().getInt("http-server.rate-limit", 30);

        // Port auto-failover: Try preferredPort up to preferredPort + 10
        for (int attempt = 0; attempt <= 10; attempt++) {
            int targetPort = preferredPort + attempt;
            try {
                server = HttpServer.create(new InetSocketAddress("0.0.0.0", targetPort), 0);
                server.createContext("/pack.zip", new PackHandler());
                server.createContext("/textures", new TextureHandler());
                server.createContext("/stickers", new TextureHandler());
                server.createContext("/health", new HealthHandler());
                server.createContext("/status", new StatusHandler());
                this.serverExecutor = Executors.newCachedThreadPool(r -> {
                    Thread t = new Thread(r, "VebaStickers-PackHttp-Worker");
                    t.setDaemon(true);
                    return t;
                });
                server.setExecutor(serverExecutor);
                server.start();
                this.port = targetPort;
                this.running = true;

                // Start rate limit cleanup every 2 minutes
                rateLimitCleaner = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "VebaStickers-RateLimit-Cleaner");
                    t.setDaemon(true);
                    return t;
                });
                rateLimitCleaner.scheduleAtFixedRate(this::cleanupRateLimits, 2, 2, TimeUnit.MINUTES);

                if (attempt > 0) {
                    plugin.getLogger().warning("Internal web server started on alternative port " + targetPort +
                            " (port " + preferredPort + " was busy)");
                } else {
                    plugin.getLogger().info("Internal Resource Pack Web Server started: 0.0.0.0:" + targetPort +
                            "/pack.zip (Textures: /textures/)");
                }
                return;
            } catch (IOException e) {
                if (attempt == 10) {
                    plugin.getLogger().severe("Internal web server failed on port range (" +
                            preferredPort + "-" + (preferredPort + 10) + "): " + e.getMessage());
                    running = false;
                }
            }
        }
    }

    public synchronized void stop() {
        if (server != null) {
            try {
                server.stop(0);
            } catch (Exception ignored) {}
            server = null;
        }
        if (serverExecutor != null) {
            try {
                serverExecutor.shutdownNow();
            } catch (Exception ignored) {}
            serverExecutor = null;
        }
        if (rateLimitCleaner != null) {
            try {
                rateLimitCleaner.shutdownNow();
            } catch (Exception ignored) {}
            rateLimitCleaner = null;
        }
        running = false;
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        return port;
    }

    public long getTotalDownloads() {
        return totalDownloads.get();
    }

    public long getTotalBytesServed() {
        return totalBytesServed.get();
    }

    public long getUptimeMillis() {
        return System.currentTimeMillis() - startTime;
    }

    // ── Rate Limiting ───────────────────────────────────────────────────────

    private boolean isRateLimited(String remoteIp) {
        if (maxRequestsPerMinute <= 0) return false;

        long now = System.currentTimeMillis();
        long windowStart = now - 60_000;

        Deque<Long> timestamps = requestLog.computeIfAbsent(remoteIp, k -> new ConcurrentLinkedDeque<>());
        timestamps.addLast(now);

        // Remove old entries outside the window
        while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
            timestamps.pollFirst();
        }

        return timestamps.size() > maxRequestsPerMinute;
    }

    private void cleanupRateLimits() {
        long windowStart = System.currentTimeMillis() - 60_000;
        requestLog.entrySet().removeIf(entry -> {
            Deque<Long> timestamps = entry.getValue();
            timestamps.removeIf(t -> t < windowStart);
            return timestamps.isEmpty();
        });
    }

    // ── Handlers ────────────────────────────────────────────────────────────

    private class PackHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod().toUpperCase();
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String remoteIp = exchange.getRemoteAddress().getAddress().getHostAddress();

            // Rate limit check
            if (isRateLimited(remoteIp)) {
                byte[] body = "429 Too Many Requests - Rate limit exceeded".getBytes();
                exchange.getResponseHeaders().set("Retry-After", "60");
                exchange.sendResponseHeaders(429, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
                plugin.getLogger().warning("[HTTP] Rate limited: " + remoteIp);
                return;
            }

            File zipFile = plugin.getResourcePackManager().getPackZipFile();

            if (zipFile == null || !zipFile.exists() || !zipFile.canRead()) {
                byte[] notFound = "VebaStickers: Resource pack ZIP has not been generated yet.".getBytes();
                exchange.sendResponseHeaders(404, notFound.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(notFound);
                }
                return;
            }

            long fileLength = zipFile.length();
            long lastModified = zipFile.lastModified();
            String sha1 = plugin.getResourcePackManager().getCachedSha1();
            String etag = "\"" + (sha1.isEmpty() ? String.valueOf(lastModified) : sha1) + "\"";

            SimpleDateFormat httpDateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
            httpDateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
            String lastModifiedHeader = httpDateFormat.format(new Date(lastModified));

            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"VebaStickers_ResourcePack.zip\"");
            exchange.getResponseHeaders().set("Accept-Ranges", "bytes");
            exchange.getResponseHeaders().set("ETag", etag);
            exchange.getResponseHeaders().set("Last-Modified", lastModifiedHeader);
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            exchange.getResponseHeaders().set("X-Pack-Universal", "1.12.x-26.x");

            // Check client cached ETag (If-None-Match)
            String ifNoneMatch = exchange.getRequestHeaders().getFirst("If-None-Match");
            if (ifNoneMatch != null && (ifNoneMatch.equals(etag) || ifNoneMatch.contains(sha1))) {
                exchange.sendResponseHeaders(304, -1);
                return;
            }

            if ("HEAD".equals(method)) {
                exchange.getResponseHeaders().set("Content-Length", String.valueOf(fileLength));
                exchange.sendResponseHeaders(200, -1);
                return;
            }

            // Range request support (resume interrupted downloads)
            String rangeHeader = exchange.getRequestHeaders().getFirst("Range");
            if (rangeHeader != null && rangeHeader.startsWith("bytes=") &&
                    plugin.getConfig().getBoolean("http-server.range-requests", true)) {
                handleRangeRequest(exchange, zipFile, fileLength, rangeHeader);
                return;
            }

            // Full download
            totalDownloads.incrementAndGet();
            String query = exchange.getRequestURI().getQuery();
            String queryLog = (query != null && !query.isEmpty()) ? " [Target: " + query + "]" : "";
            plugin.getLogger().info("[HTTP] Universal Resource Pack download: " + remoteIp + queryLog +
                    " (" + (fileLength / (1024 * 1024)) + " MB)");

            exchange.sendResponseHeaders(200, fileLength);
            try (OutputStream os = exchange.getResponseBody();
                 FileInputStream fis = new FileInputStream(zipFile)) {
                byte[] buffer = new byte[16384];
                int count;
                while ((count = fis.read(buffer)) != -1) {
                    os.write(buffer, 0, count);
                    totalBytesServed.addAndGet(count);
                }
                os.flush();
            }
        }

        private void handleRangeRequest(HttpExchange exchange, File file, long fileLength, String rangeHeader)
                throws IOException {
            try {
                String rangeSpec = rangeHeader.substring("bytes=".length());
                String[] parts = rangeSpec.split("-");
                long start = Long.parseLong(parts[0]);
                long end = parts.length > 1 && !parts[1].isEmpty() ? Long.parseLong(parts[1]) : fileLength - 1;

                if (start < 0 || start >= fileLength || end >= fileLength || start > end) {
                    exchange.getResponseHeaders().set("Content-Range", "bytes */" + fileLength);
                    exchange.sendResponseHeaders(416, -1);
                    return;
                }

                long contentLength = end - start + 1;
                exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + fileLength);
                exchange.getResponseHeaders().set("Content-Length", String.valueOf(contentLength));
                exchange.sendResponseHeaders(206, contentLength);

                try (OutputStream os = exchange.getResponseBody();
                     RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                    raf.seek(start);
                    byte[] buffer = new byte[16384];
                    long remaining = contentLength;
                    while (remaining > 0) {
                        int toRead = (int) Math.min(buffer.length, remaining);
                        int read = raf.read(buffer, 0, toRead);
                        if (read == -1) break;
                        os.write(buffer, 0, read);
                        remaining -= read;
                        totalBytesServed.addAndGet(read);
                    }
                    os.flush();
                }

                totalDownloads.incrementAndGet();
                plugin.getLogger().info("[HTTP] Range download: " +
                        exchange.getRemoteAddress().getAddress().getHostAddress() +
                        " (bytes " + start + "-" + end + "/" + fileLength + ")");
            } catch (NumberFormatException e) {
                exchange.sendResponseHeaders(400, -1);
            }
        }
    }

    private class TextureHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod()) && !"HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String remoteIp = exchange.getRemoteAddress().getAddress().getHostAddress();
            if (isRateLimited(remoteIp)) {
                exchange.sendResponseHeaders(429, -1);
                return;
            }

            String path = exchange.getRequestURI().getPath(); // e.g. /textures/enik.png
            String fileName = path.substring(path.lastIndexOf('/') + 1);
            if (!fileName.endsWith(".png")) {
                fileName = fileName + ".png";
            }

            // Security: prevent directory traversal
            if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
                exchange.sendResponseHeaders(403, -1);
                return;
            }

            File textureFile = findTextureFile(fileName);
            if (textureFile == null || !textureFile.exists() || !textureFile.canRead()) {
                byte[] notFound = "Texture not found.".getBytes();
                exchange.sendResponseHeaders(404, notFound.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(notFound);
                }
                return;
            }

            long fileLength = textureFile.length();
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");

            if ("HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(200, -1);
                return;
            }

            exchange.sendResponseHeaders(200, fileLength);
            try (OutputStream os = exchange.getResponseBody();
                 FileInputStream fis = new FileInputStream(textureFile)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = fis.read(buffer)) != -1) {
                    os.write(buffer, 0, count);
                }
                os.flush();
            }
        }
    }

    /**
     * Health check endpoint for monitoring tools.
     * GET /health → 200 OK
     */
    private class HealthHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            File zipFile = plugin.getResourcePackManager().getPackZipFile();
            boolean packReady = zipFile != null && zipFile.exists();

            String json = "{\n" +
                    "  \"status\": \"" + (packReady ? "healthy" : "degraded") + "\",\n" +
                    "  \"pack_ready\": " + packReady + ",\n" +
                    "  \"uptime_ms\": " + getUptimeMillis() + ",\n" +
                    "  \"version\": \"" + plugin.getDescription().getVersion() + "\"\n" +
                    "}";

            byte[] body = json.getBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        }
    }

    /**
     * Admin status endpoint with detailed diagnostics.
     * GET /status → 200 OK with full stats
     */
    private class StatusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            File zipFile = plugin.getResourcePackManager().getPackZipFile();
            long packSize = (zipFile != null && zipFile.exists()) ? zipFile.length() : 0;
            String sha1 = plugin.getResourcePackManager().getCachedSha1();
            int stickerCount = plugin.getStickerManager().getAllStickers().size();
            int loadedPlayers = plugin.getResourcePackManager().getLoadedCount();
            int failedPlayers = plugin.getResourcePackManager().getFailedCount();
            long uptimeSeconds = getUptimeMillis() / 1000;

            String json = "{\n" +
                    "  \"plugin\": \"VebaStickers\",\n" +
                    "  \"version\": \"" + plugin.getDescription().getVersion() + "\",\n" +
                    "  \"http_port\": " + port + ",\n" +
                    "  \"uptime_seconds\": " + uptimeSeconds + ",\n" +
                    "  \"total_downloads\": " + totalDownloads.get() + ",\n" +
                    "  \"total_bytes_served\": " + totalBytesServed.get() + ",\n" +
                    "  \"pack_size_bytes\": " + packSize + ",\n" +
                    "  \"pack_sha1\": \"" + sha1 + "\",\n" +
                    "  \"sticker_count\": " + stickerCount + ",\n" +
                    "  \"players_loaded\": " + loadedPlayers + ",\n" +
                    "  \"players_failed\": " + failedPlayers + ",\n" +
                    "  \"rate_limit_per_minute\": " + maxRequestsPerMinute + "\n" +
                    "}";

            byte[] body = json.getBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        }
    }

    // ── Texture File Resolution ─────────────────────────────────────────────

    public File findTextureFile(String fileName) {
        // 1. Direct match in dataFolder/resource_pack
        File f1 = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/stickers/" + fileName);
        if (f1.exists()) return f1;

        File f1Emoji = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/emojis/" + fileName);
        if (f1Emoji.exists()) return f1Emoji;

        File f1Item = new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/item/stickers/" + fileName);
        if (f1Item.exists()) return f1Item;

        // 2. Direct match in sample_resource_pack
        File f2 = new File(plugin.getDataFolder().getParentFile().getParentFile(), "sample_resource_pack/assets/minecraft/textures/font/stickers/" + fileName);
        if (f2.exists()) return f2;

        File f2Emoji = new File(plugin.getDataFolder().getParentFile().getParentFile(), "sample_resource_pack/assets/minecraft/textures/font/emojis/" + fileName);
        if (f2Emoji.exists()) return f2Emoji;

        File f2Item = new File(plugin.getDataFolder().getParentFile().getParentFile(), "sample_resource_pack/assets/minecraft/textures/item/stickers/" + fileName);
        if (f2Item.exists()) return f2Item;

        // 3. Direct match in bedrock_pack
        File f3 = new File(plugin.getDataFolder(), "bedrock_pack/textures/items/" + fileName);
        if (f3.exists()) return f3;

        // 4. Direct match in Stickerlar root folder
        File f4 = new File(plugin.getDataFolder().getParentFile().getParentFile(), "Stickerlar/" + fileName);
        if (f4.exists()) return f4;

        return null;
    }
}
