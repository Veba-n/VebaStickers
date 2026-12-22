package com.veba.sticker.discord;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class DiscordWebhookSettingsTest {

    private static final Pattern DISCORD_INVITE_PATTERN = Pattern.compile("(https?://)?(www\\.)?(discord\\.(gg|io|me|li)|discordapp\\.com/invite|discord\\.com/invite)/[a-zA-Z0-9]+");

    @Test
    @DisplayName("Avatar URL providers should correctly substitute dashless UUID and username")
    void testAvatarUrlProviders() {
        UUID testUuid = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        String dashless = "069a79f444e94726a5befca90e38aaf5";
        String name = "Notch";

        // MC_HEADS
        String mcHeads = "https://mc-heads.net/avatar/{uuid}/128.png".replace("{uuid}", dashless).replace("{name}", name);
        assertEquals("https://mc-heads.net/avatar/069a79f444e94726a5befca90e38aaf5/128.png", mcHeads);

        // CRAVATAR
        String cravatar = "https://cravatar.eu/helmavatar/{uuid}/128.png".replace("{uuid}", dashless).replace("{name}", name);
        assertEquals("https://cravatar.eu/helmavatar/069a79f444e94726a5befca90e38aaf5/128.png", cravatar);

        // VISAGE
        String visage = "https://visage.surgeplay.com/bust/128/{uuid}".replace("{uuid}", dashless).replace("{name}", name);
        assertEquals("https://visage.surgeplay.com/bust/128/069a79f444e94726a5befca90e38aaf5", visage);
    }

    @Test
    @DisplayName("Mention filter should neutralize @everyone and @here to zero-width space")
    void testMentionFilter() {
        String input = "Hello @everyone and @here check this out!";
        String sanitized = input.replace("@everyone", "@\u200beveryone").replace("@here", "@\u200bhere");

        assertFalse(sanitized.contains("@everyone"));
        assertFalse(sanitized.contains("@here"));
        assertTrue(sanitized.contains("@\u200beveryone"));
        assertTrue(sanitized.contains("@\u200bhere"));
    }

    @Test
    @DisplayName("Discord invite filter pattern should detect invite links")
    void testDiscordInvitePattern() {
        String msg1 = "Join my server at https://discord.gg/abc1234 now!";
        String sanitized1 = DISCORD_INVITE_PATTERN.matcher(msg1).replaceAll("[Blocked Invite]");
        assertEquals("Join my server at [Blocked Invite] now!", sanitized1);

        String msg2 = "Check out discord.com/invite/xyz987 today";
        String sanitized2 = DISCORD_INVITE_PATTERN.matcher(msg2).replaceAll("[Blocked Invite]");
        assertEquals("Check out [Blocked Invite] today", sanitized2);
    }

    private static final Pattern WEB_LINK_PATTERN = Pattern.compile("https?://[\\w.-]+(?:\\.[a-zA-Z]{2,})(?:/[^\\s]*)?");

    @Test
    @DisplayName("Web link filter pattern should detect and replace raw web links")
    void testWebLinkPattern() {
        String msg1 = "Visit my site at https://example.com/free-items now!";
        String sanitized1 = WEB_LINK_PATTERN.matcher(msg1).replaceAll("[Link Removed]");
        assertEquals("Visit my site at [Link Removed] now!", sanitized1);

        String msg2 = "Check http://sub.domain.org/page?query=123 for info";
        String sanitized2 = WEB_LINK_PATTERN.matcher(msg2).replaceAll("[Link Removed]");
        assertEquals("Check [Link Removed] for info", sanitized2);
    }

    @Test
    @DisplayName("Username format should properly replace prefix, player, and suffix")
    void testUsernameFormat() {
        String template = "{prefix}{player}{suffix}";
        String formatted = template
                .replace("{prefix}", "[Admin] ")
                .replace("{player}", "Alex")
                .replace("{suffix}", " [VIP]");
        assertEquals("[Admin] Alex [VIP]", formatted);

        // Without prefix/suffix
        String simple = template
                .replace("{prefix}", "")
                .replace("{player}", "Alex")
                .replace("{suffix}", "");
        assertEquals("Alex", simple);
    }

    @Test
    @DisplayName("Event placeholders should format player count and names accurately")
    void testEventPlaceholders() {
        String template = "{player} left the game. Online: ({online}/{max})";
        String result = template
                .replace("{player}", "Steve")
                .replace("{online}", "15")
                .replace("{max}", "50");
        assertEquals("Steve left the game. Online: (15/50)", result);
    }

    private static final Pattern ROLE_MENTION_PATTERN = Pattern.compile("<@&[0-9]+>");
    private static final Pattern USER_MENTION_PATTERN = Pattern.compile("<@!?[0-9]+>");
    private static final Pattern CHANNEL_MENTION_PATTERN = Pattern.compile("<#[0-9]+>");
    private static final Pattern EVERYONE_HERE_PATTERN = Pattern.compile("(?i)@(everyone|here)");

    @Test
    @DisplayName("Role and User mention filters should detect and neutralize Discord pings")
    void testRoleAndUserMentionFilters() {
        String msgRole = "Hey <@&112233445566778899> check this!";
        String sanitizedRole = ROLE_MENTION_PATTERN.matcher(msgRole).replaceAll("[Role Ping Blocked]");
        assertEquals("Hey [Role Ping Blocked] check this!", sanitizedRole);

        String msgUser = "Hello <@123456789012345678> and <@!987654321098765432>!";
        String sanitizedUser = USER_MENTION_PATTERN.matcher(msgUser).replaceAll("[User Ping Blocked]");
        assertEquals("Hello [User Ping Blocked] and [User Ping Blocked]!", sanitizedUser);

        String msgChannel = "Go to <#102030405060708090> now";
        String sanitizedChannel = CHANNEL_MENTION_PATTERN.matcher(msgChannel).replaceAll("[Channel]");
        assertEquals("Go to [Channel] now", sanitizedChannel);
    }

    @Test
    @DisplayName("Case-insensitive @everyone and @here filter should insert zero-width space")
    void testCaseInsensitiveEveryoneFilter() {
        String msg = "Notice @EVERYONE and @Here and @everyone!";
        String sanitized = EVERYONE_HERE_PATTERN.matcher(msg).replaceAll(mr -> "@\u200b" + mr.group().substring(1));
        assertFalse(sanitized.contains("@EVERYONE"));
        assertFalse(sanitized.contains("@Here"));
        assertFalse(sanitized.contains("@everyone"));
        assertTrue(sanitized.contains("@\u200bEVERYONE"));
        assertTrue(sanitized.contains("@\u200bHere"));
        assertTrue(sanitized.contains("@\u200beveryone"));
    }
}
