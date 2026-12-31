package app.nevidimka;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FixedSettingsTest {

    @Test
    public void ghostModeAndSavingStayInTheHandsOfTheUser() {
        for (String key : new String[]{"DontSendReadMessagePackets", "DontReadStoriesPackets", "DontSendOnlinePackets",
                "DontSendUploadProgress", "SendOfflinePacketAfterOnline", "MarkReadAfterSend", "SilentMessageByDefault",
                "EnableSaveDeletedMessages", "EnableSaveEditsHistory"}) {
            assertNull(key, FixedSettings.valueOf(key, false));
        }
    }

    @Test
    public void allChatsTabAndPaidFeaturesAreOff() {
        assertEquals(true, FixedSettings.valueOf("HideAllTab", false));
        assertEquals(true, FixedSettings.valueOf("HidePremiumSection", false));
        assertEquals(false, FixedSettings.valueOf("localPremium", true));
        assertTrue(FixedSettings.NO_ADS);
        assertTrue(FixedSettings.NO_PAID_FEATURES);
    }

    @Test
    public void lockedOptionsKeepTheirDefault() {
        assertEquals(5, FixedSettings.valueOf("NameOrder", 5));
    }

    /** A key with a typo would silently do nothing. */
    @Test
    public void everyKeyExists() throws Exception {
        final String options = read("src/main/java/tw/nekomimi/nekogram/NekoConfig.java")
                + read("src/main/kotlin/xyz/nextalone/nagram/NaConfig.kt");
        for (String key : FixedSettings.allKeys()) {
            assertTrue(key, options.contains('"' + key + '"'));
        }
    }

    @Test
    public void onlyTheFourTabsAreBuiltIn() {
        for (int id = 0; id < 256; id++) {
            assertFalse(ChatTabs.isBuiltIn(id));
        }
        for (int id = 1001; id <= 1004; id++) {
            assertTrue(ChatTabs.isBuiltIn(id));
        }
        assertFalse(ChatTabs.isBuiltIn(1005));
    }

    private static String read(String file) throws Exception {
        Path path = Paths.get(file);
        if (!Files.exists(path)) {
            path = Paths.get("TMessagesProj", file);
        }
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
