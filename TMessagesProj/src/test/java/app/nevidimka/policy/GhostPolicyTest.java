package app.nevidimka.policy;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.nevidimka.policy.GhostPolicy.Action;

public class GhostPolicyTest {

    @Test
    public void statusIsSentAsUsualWhenModeIsOff() {
        assertTrue(GhostPolicy.maySendStatus(false, false));
        assertTrue(GhostPolicy.maySendStatus(false, true));
    }

    @Test
    public void hiddenUserSendsOnlyOwnOfflinePackets() {
        assertFalse(GhostPolicy.maySendStatus(true, false));
        assertTrue(GhostPolicy.maySendStatus(true, true));
    }

    @Test
    public void messageAndReactionAreFollowedByOffline() {
        assertTrue(GhostPolicy.mustGoOfflineAfter(true, true, false, Action.SEND_MESSAGE));
        assertTrue(GhostPolicy.mustGoOfflineAfter(true, true, false, Action.REACTION));
        assertTrue(GhostPolicy.mustGoOfflineAfter(true, true, false, Action.OTHER_USER_ACTION));
    }

    @Test
    public void nothingIsSentWhenUserDidNothing() {
        assertFalse(GhostPolicy.mustGoOfflineAfter(true, true, false, Action.NONE));
    }

    @Test
    public void modeOffOrExcludedChatStaysOnline() {
        for (Action action : Action.values()) {
            assertFalse(GhostPolicy.mustGoOfflineAfter(false, true, false, action));
            assertFalse(GhostPolicy.mustGoOfflineAfter(true, false, false, action));
            assertFalse(GhostPolicy.mustGoOfflineAfter(true, true, true, action));
        }
    }

    @Test
    public void readReceiptsAreHiddenExceptForDisappearingMedia() {
        assertTrue(GhostPolicy.mustHideRead(true, false, false, false));
        assertFalse(GhostPolicy.mustHideRead(true, false, false, true));
        assertFalse(GhostPolicy.mustHideRead(true, true, false, false));
        assertFalse(GhostPolicy.mustHideRead(true, false, true, false));
        assertFalse(GhostPolicy.mustHideRead(false, false, false, false));
    }
}
