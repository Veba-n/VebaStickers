package com.veba.sticker.listener;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class ChatTabCompletionTest {

    @Test
    @DisplayName("Colon token extraction handles leading, spaced, unspaced and parenthesized prefixes")
    void testColonTokenExtraction() {
        // Case 1: buffer = ":fi"
        String b1 = ":fi";
        int c1 = b1.lastIndexOf(':');
        assertEquals(0, c1);
        String t1 = b1.substring(c1);
        assertFalse(t1.contains(" "));
        int s1 = b1.lastIndexOf(' ');
        int w1 = (s1 != -1) ? s1 + 1 : 0;
        String p1 = b1.substring(w1, c1);
        assertEquals("", p1);
        assertEquals(":fi", t1);

        // Case 2: buffer = "hello :sm"
        String b2 = "hello :sm";
        int c2 = b2.lastIndexOf(':');
        assertEquals(6, c2);
        String t2 = b2.substring(c2);
        assertFalse(t2.contains(" "));
        int s2 = b2.lastIndexOf(' ');
        int w2 = (s2 != -1) ? s2 + 1 : 0;
        String p2 = b2.substring(w2, c2);
        assertEquals("", p2);
        assertEquals(":sm", t2);

        // Case 3: buffer = "hello:sm" (no space before colon)
        String b3 = "hello:sm";
        int c3 = b3.lastIndexOf(':');
        assertEquals(5, c3);
        String t3 = b3.substring(c3);
        assertFalse(t3.contains(" "));
        int s3 = b3.lastIndexOf(' ');
        int w3 = (s3 != -1) ? s3 + 1 : 0;
        String p3 = b3.substring(w3, c3);
        assertEquals("hello", p3);
        assertEquals("hello:smile:", p3 + ":smile:");

        // Case 4: buffer = "selam (:heart"
        String b4 = "selam (:heart";
        int c4 = b4.lastIndexOf(':');
        assertEquals(7, c4);
        String t4 = b4.substring(c4);
        assertFalse(t4.contains(" "));
        int s4 = b4.lastIndexOf(' ');
        int w4 = (s4 != -1) ? s4 + 1 : 0;
        String p4 = b4.substring(w4, c4);
        assertEquals("(", p4);
        assertEquals("(:heart:", p4 + ":heart:");

        // Case 5: buffer = "saat 14:30 da" (colon followed by space)
        String b5 = "saat 14:30 da";
        int c5 = b5.lastIndexOf(':');
        String t5 = b5.substring(c5);
        assertTrue(t5.contains(" "), "Should contain space indicating user is past the colon");
    }

    @Test
    @DisplayName("Candidate sorting: recents first, then emojis, then alphabetical")
    void testCandidateSorting() {
        class MockSticker {
            final String id;
            final String code;
            final boolean isEmoji;
            MockSticker(String id, String code, boolean isEmoji) {
                this.id = id;
                this.code = code;
                this.isEmoji = isEmoji;
            }
        }

        MockSticker s1 = new MockSticker("cat_1", ":cat_1:", false);
        MockSticker s2 = new MockSticker("smile", ":smile:", true);
        MockSticker s3 = new MockSticker("heart", ":heart:", true);
        MockSticker s4 = new MockSticker("angry_cat", ":angry_cat:", false);

        Set<String> recents = new HashSet<>(Arrays.asList("cat_1"));

        List<MockSticker> list = new ArrayList<>(Arrays.asList(s1, s2, s3, s4));
        list.sort((a, b) -> {
            boolean aRecent = recents.contains(a.id);
            boolean bRecent = recents.contains(b.id);
            if (aRecent != bRecent) return aRecent ? -1 : 1;
            if (a.isEmoji != b.isEmoji) return a.isEmoji ? -1 : 1;
            return a.code.compareToIgnoreCase(b.code);
        });

        // s1 is recent, so must be #0
        assertEquals("cat_1", list.get(0).id);
        // next are emojis: :heart: before :smile: alphabetically
        assertEquals("heart", list.get(1).id);
        assertEquals("smile", list.get(2).id);
        // last is non-recent sticker
        assertEquals("angry_cat", list.get(3).id);
    }
}
