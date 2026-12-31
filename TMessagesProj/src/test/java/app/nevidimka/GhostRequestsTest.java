package app.nevidimka;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import app.nevidimka.policy.GhostPolicy.Action;

public class GhostRequestsTest {

    @Test
    public void sendingIsRecognized() {
        assertEquals(Action.SEND_MESSAGE, GhostRequests.actionOf(new TLRPC.TL_messages_sendMessage()));
        assertEquals(Action.SEND_MESSAGE, GhostRequests.actionOf(new TLRPC.TL_messages_sendMedia()));
        assertEquals(Action.SEND_MESSAGE, GhostRequests.actionOf(new TLRPC.TL_messages_sendMultiMedia()));
        assertEquals(Action.SEND_MESSAGE, GhostRequests.actionOf(new TLRPC.TL_messages_forwardMessages()));
        assertEquals(Action.SEND_MESSAGE, GhostRequests.actionOf(new TLRPC.TL_messages_sendInlineBotResult()));
    }

    @Test
    public void reactionsAreRecognized() {
        TLRPC.TL_messages_sendReaction reaction = new TLRPC.TL_messages_sendReaction();
        reaction.peer = new TLRPC.TL_inputPeerUser();
        assertEquals(Action.REACTION, GhostRequests.actionOf(reaction));
        assertSame(reaction.peer, GhostRequests.peerOf(reaction));
        assertEquals(Action.REACTION, GhostRequests.actionOf(new TLRPC.TL_messages_sendPaidReaction()));
        assertEquals(Action.REACTION, GhostRequests.actionOf(new TL_stories.TL_stories_sendReaction()));
    }

    @Test
    public void readingAndStatusAreNotUserActions() {
        assertEquals(Action.NONE, GhostRequests.actionOf(new TLRPC.TL_messages_readHistory()));
        assertEquals(Action.NONE, GhostRequests.actionOf(new TLRPC.TL_messages_getHistory()));
        assertEquals(Action.NONE, GhostRequests.actionOf(new TL_account.updateStatus()));
        assertNull(GhostRequests.peerOf(new TLRPC.TL_messages_getHistory()));
    }

    @Test
    public void disappearingMediaReceiptIsDistinguished() {
        assertTrue(GhostRequests.isDisappearingMediaOpened(new GhostRequests.DisappearingMediaOpened()));
        assertTrue(GhostRequests.isDisappearingMediaOpened(new GhostRequests.DisappearingChannelMediaOpened()));
        assertFalse(GhostRequests.isDisappearingMediaOpened(new TLRPC.TL_messages_readMessageContents()));
    }
}
