package com.veba.sticker.discord;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DiscordWebhookPayloadTest {

    @Test
    @DisplayName("Payload JSON should correctly format username, avatar, and content with escaping")
    void testJsonPayloadGeneration() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername("Steve_Pro");
        payload.setAvatarUrl("https://mc-heads.net/avatar/Steve/128.png");
        payload.setContent("Hello \"World\" & :fire:\nNew line test!");

        String json = payload.toJson();
        assertNotNull(json);
        assertTrue(json.contains("\"username\":\"Steve_Pro\""));
        assertTrue(json.contains("\"avatar_url\":\"https://mc-heads.net/avatar/Steve/128.png\""));
        assertTrue(json.contains("\\\"World\\\""));
        assertTrue(json.contains("\\nNew line test!"));
    }

    @Test
    @DisplayName("Payload with Embed should produce valid Discord JSON")
    void testJsonWithEmbed() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setUsername("ServerBot");
        payload.setContent("Sticker message");

        DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
        embed.setTitle("Pepe Dance");
        embed.setDescription("Pepe dancing sticker");
        embed.setColor(0xFFAA00);
        embed.setImageUrl("https://myserver.com/stickers/pepe_dance.png");
        embed.setAuthor("Steve", "https://mc-heads.net/avatar/Steve/128.png");
        embed.setFooter("VebaStickers");

        payload.addEmbed(embed);

        String json = payload.toJson();
        assertTrue(json.contains("\"embeds\":["));
        assertTrue(json.contains("\"title\":\"Pepe Dance\""));
        assertTrue(json.contains("\"color\":16755200")); // 0xFFAA00 = 16755200
        assertTrue(json.contains("\"image\":{\"url\":\"https://myserver.com/stickers/pepe_dance.png\"}"));
        assertTrue(json.contains("\"author\":{\"name\":\"Steve\""));
        assertTrue(json.contains("\"footer\":{\"text\":\"VebaStickers\"}"));
    }

    @Test
    @DisplayName("Payload with targetUrl and embed thumbnail should serialize properly")
    void testTargetUrlAndThumbnail() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setTargetUrl("https://discord.com/api/webhooks/123/abc");
        assertEquals("https://discord.com/api/webhooks/123/abc", payload.getTargetUrl());

        DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
        embed.setTitle("Player Achievement");
        embed.setThumbnail("https://mc-heads.net/avatar/Steve/128.png");
        embed.setColor(0xF1C40F);
        payload.addEmbed(embed);
        String json = payload.toJson();
        assertTrue(json.contains("\"thumbnail\":{\"url\":\"https://mc-heads.net/avatar/Steve/128.png\"}"));
        assertTrue(json.contains("\"color\":15844367")); // 0xF1C40F = 15844367
    }

    @Test
    @DisplayName("Embed with timestamp and footer icon should serialize correctly in JSON")
    void testEmbedTimestampAndFooterIcon() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
        embed.setTitle("Server Restart");
        embed.setDescription("Scheduled maintenance");
        embed.setTimestamp("2026-10-09T14:40:00Z");
        embed.setFooter("VebaStickers • Bridge", "https://myserver.com/icon.png");
        payload.addEmbed(embed);

        String json = payload.toJson();
        assertTrue(json.contains("\"timestamp\":\"2026-10-09T14:40:00Z\""));
        assertTrue(json.contains("\"footer\":{"));
        assertTrue(json.contains("\"text\":\"VebaStickers • Bridge\""));
        assertTrue(json.contains("\"icon_url\":\"https://myserver.com/icon.png\""));
    }

    @Test
    @DisplayName("Payload should always enforce allowed_mentions to prevent role/user ping exploits")
    void testAntiExploitAllowedMentions() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        payload.setContent("<@&999999999> <@111111111> @everyone");
        String json = payload.toJson();
        assertTrue(json.contains("\"allowed_mentions\":{\"parse\":[],\"users\":[],\"roles\":[]}"));
    }

    @Test
    @DisplayName("Payload should safely clamp oversized content and embed lengths")
    void testOversizedContentCapping() {
        DiscordWebhookPayload payload = new DiscordWebhookPayload();
        StringBuilder massive = new StringBuilder();
        for (int i = 0; i < 3000; i++) {
            massive.append("A");
        }
        payload.setContent(massive.toString());
        assertTrue(payload.getContent().length() <= 2000);
        assertTrue(payload.getContent().endsWith("..."));

        DiscordWebhookPayload.Embed embed = new DiscordWebhookPayload.Embed();
        embed.setTitle(massive.toString());
        assertTrue(embed.getTitle().length() <= 256);
        embed.setDescription(massive.toString() + massive.toString());
        assertTrue(embed.getDescription().length() <= 4096);
    }
}

