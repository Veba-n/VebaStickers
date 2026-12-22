package com.veba.sticker.manager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BanInfoTest {

    @Test
    @DisplayName("Permanent Ban Logic")
    void testPermanentBan() {
        PlayerDataManager.BanInfo info = new PlayerDataManager.BanInfo(-1, "Permanent ban test");
        assertFalse(info.isExpired(), "Permanent ban should never expire");
        assertEquals(-1, info.getRemainingMinutes());
        assertEquals("Permanent ban test", info.reason);
    }

    @Test
    @DisplayName("Temporary Ban Expiration Logic")
    void testTemporaryBan() {
        long futureExpire = System.currentTimeMillis() + (30 * 60 * 1000L); // 30 mins
        PlayerDataManager.BanInfo activeBan = new PlayerDataManager.BanInfo(futureExpire, "30m ban");
        assertFalse(activeBan.isExpired());
        assertTrue(activeBan.getRemainingMinutes() >= 29 && activeBan.getRemainingMinutes() <= 30);

        long pastExpire = System.currentTimeMillis() - 10000L;
        PlayerDataManager.BanInfo expiredBan = new PlayerDataManager.BanInfo(pastExpire, "Expired ban");
        assertTrue(expiredBan.isExpired());
        assertEquals(0, expiredBan.getRemainingMinutes());
    }
}
