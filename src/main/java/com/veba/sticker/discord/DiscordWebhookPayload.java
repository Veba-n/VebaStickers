package com.veba.sticker.discord;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Model representing a Discord Webhook JSON payload with embeds and attachments.
 */
public class DiscordWebhookPayload {

    private String username;
    private String avatarUrl;
    private String content;
    private final List<Embed> embeds = new ArrayList<>();
    private File attachedFile;
    private String attachedFileName;

    private String targetUrl;

    public DiscordWebhookPayload() {}

    public DiscordWebhookPayload setTargetUrl(String targetUrl) {
        this.targetUrl = targetUrl;
        return this;
    }

    public String getTargetUrl() {
        return targetUrl;
    }

    public DiscordWebhookPayload setUsername(String username) {
        if (username != null && username.length() > 80) {
            this.username = username.substring(0, 77) + "...";
        } else {
            this.username = username;
        }
        return this;
    }

    public DiscordWebhookPayload setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
        return this;
    }

    public DiscordWebhookPayload setContent(String content) {
        if (content != null && content.length() > 2000) {
            this.content = content.substring(0, 1997) + "...";
        } else {
            this.content = content;
        }
        return this;
    }

    public DiscordWebhookPayload addEmbed(Embed embed) {
        this.embeds.add(embed);
        return this;
    }

    public DiscordWebhookPayload setFileAttachment(File file, String fileName) {
        this.attachedFile = file;
        this.attachedFileName = fileName;
        return this;
    }

    public String getUsername() {
        return username;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getContent() {
        return content;
    }

    public List<Embed> getEmbeds() {
        return embeds;
    }

    public File getAttachedFile() {
        return attachedFile;
    }

    public String getAttachedFileName() {
        return attachedFileName;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");

        boolean first = true;
        if (content != null && !content.isEmpty()) {
            sb.append("\"content\":\"").append(escapeJson(content)).append("\"");
            first = false;
        }

        if (username != null && !username.isEmpty()) {
            if (!first) sb.append(",");
            sb.append("\"username\":\"").append(escapeJson(username)).append("\"");
            first = false;
        }

        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            if (!first) sb.append(",");
            sb.append("\"avatar_url\":\"").append(escapeJson(avatarUrl)).append("\"");
            first = false;
        }

        if (!embeds.isEmpty()) {
            if (!first) sb.append(",");
            sb.append("\"embeds\":[");
            for (int i = 0; i < embeds.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(embeds.get(i).toJson());
            }
            sb.append("]");
            first = false;
        }

        // Anti-Exploit: Always suppress any Discord ping notifications at API level
        if (!first) sb.append(",");
        sb.append("\"allowed_mentions\":{\"parse\":[],\"users\":[],\"roles\":[]}");

        sb.append("}");
        return sb.toString();
    }

    public static String escapeJson(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < ' ') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    public static class Embed {
        private String title;
        private String description;
        private int color = 0xFFAA00; // Orange default
        private String imageUrl;
        private String thumbnailUrl;
        private String authorName;
        private String authorIconUrl;
        private String footerText;
        private String footerIconUrl;
        private String timestamp;

        public Embed setTitle(String title) {
            if (title != null && title.length() > 256) {
                this.title = title.substring(0, 253) + "...";
            } else {
                this.title = title;
            }
            return this;
        }

        public Embed setDescription(String description) {
            if (description != null && description.length() > 4096) {
                this.description = description.substring(0, 4093) + "...";
            } else {
                this.description = description;
            }
            return this;
        }

        public Embed setColor(int color) {
            this.color = color;
            return this;
        }

        public Embed setImageUrl(String imageUrl) {
            this.imageUrl = imageUrl;
            return this;
        }

        public Embed setThumbnail(String thumbnailUrl) {
            this.thumbnailUrl = thumbnailUrl;
            return this;
        }

        public Embed setAuthor(String name, String iconUrl) {
            if (name != null && name.length() > 256) {
                this.authorName = name.substring(0, 253) + "...";
            } else {
                this.authorName = name;
            }
            this.authorIconUrl = iconUrl;
            return this;
        }

        public Embed setFooter(String text) {
            return setFooter(text, null);
        }

        public Embed setFooter(String text, String iconUrl) {
            if (text != null && text.length() > 2048) {
                this.footerText = text.substring(0, 2045) + "...";
            } else {
                this.footerText = text;
            }
            this.footerIconUrl = iconUrl;
            return this;
        }

        public Embed setTimestamp(String isoTimestamp) {
            this.timestamp = isoTimestamp;
            return this;
        }

        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public int getColor() { return color; }
        public String getImageUrl() { return imageUrl; }
        public String getThumbnailUrl() { return thumbnailUrl; }
        public String getAuthorName() { return authorName; }
        public String getAuthorIconUrl() { return authorIconUrl; }
        public String getFooterText() { return footerText; }
        public String getFooterIconUrl() { return footerIconUrl; }
        public String getTimestamp() { return timestamp; }

        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            boolean first = true;

            if (title != null) {
                sb.append("\"title\":\"").append(escapeJson(title)).append("\"");
                first = false;
            }
            if (description != null) {
                if (!first) sb.append(",");
                sb.append("\"description\":\"").append(escapeJson(description)).append("\"");
                first = false;
            }
            if (!first) sb.append(",");
            sb.append("\"color\":").append(color);
            first = false;

            if (authorName != null) {
                sb.append(",\"author\":{\"name\":\"").append(escapeJson(authorName)).append("\"");
                if (authorIconUrl != null) {
                    sb.append(",\"icon_url\":\"").append(escapeJson(authorIconUrl)).append("\"");
                }
                sb.append("}");
            }

            if (thumbnailUrl != null) {
                sb.append(",\"thumbnail\":{\"url\":\"").append(escapeJson(thumbnailUrl)).append("\"}");
            }

            if (imageUrl != null) {
                sb.append(",\"image\":{\"url\":\"").append(escapeJson(imageUrl)).append("\"}");
            }

            if (footerText != null) {
                sb.append(",\"footer\":{\"text\":\"").append(escapeJson(footerText)).append("\"");
                if (footerIconUrl != null && !footerIconUrl.isEmpty()) {
                    sb.append(",\"icon_url\":\"").append(escapeJson(footerIconUrl)).append("\"");
                }
                sb.append("}");
            }

            if (timestamp != null && !timestamp.isEmpty()) {
                sb.append(",\"timestamp\":\"").append(escapeJson(timestamp)).append("\"");
            }

            sb.append("}");
            return sb.toString();
        }
    }
}
