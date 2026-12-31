/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import app.nevidimka.policy.GhostPolicy;

/** Maps Telegram requests to the terms used by {@link GhostPolicy}. */
public final class GhostRequests {

    private GhostRequests() {
    }

    /** Status packet created by the ghost mode, see {@link GhostPolicy#maySendStatus}. */
    public static final class GhostStatus extends TL_account.updateStatus {
    }

    /** "Opened" receipt for disappearing media in private chats. */
    public static final class DisappearingMediaOpened extends TLRPC.TL_messages_readMessageContents {
    }

    /** "Opened" receipt for disappearing media in groups. */
    public static final class DisappearingChannelMediaOpened extends TLRPC.TL_channels_readMessageContents {
    }

    public static boolean isDisappearingMediaOpened(TLObject request) {
        return request instanceof DisappearingMediaOpened || request instanceof DisappearingChannelMediaOpened;
    }

    public static GhostPolicy.Action actionOf(TLObject request) {
        if (request instanceof TLRPC.TL_messages_sendMessage
                || request instanceof TLRPC.TL_messages_sendMedia
                || request instanceof TLRPC.TL_messages_sendMultiMedia
                || request instanceof TLRPC.TL_messages_forwardMessages
                || request instanceof TLRPC.TL_messages_sendInlineBotResult
                || request instanceof TLRPC.TL_messages_sendQuickReplyMessages
                || request instanceof TLRPC.TL_messages_sendScheduledMessages
                || request instanceof TLRPC.TL_messages_startBot
                || request instanceof TLRPC.TL_messages_sendEncrypted
                || request instanceof TLRPC.TL_messages_sendEncryptedFile
                || request instanceof TLRPC.TL_messages_sendEncryptedMultiMedia) {
            return GhostPolicy.Action.SEND_MESSAGE;
        }
        if (request instanceof TLRPC.TL_messages_sendReaction
                || request instanceof TLRPC.TL_messages_sendPaidReaction
                || request instanceof TL_stories.TL_stories_sendReaction) {
            return GhostPolicy.Action.REACTION;
        }
        if (request instanceof TLRPC.TL_messages_editMessage
                || request instanceof TLRPC.TL_messages_sendVote
                || request instanceof TLRPC.TL_messages_toggleTodoCompleted
                || request instanceof TLRPC.TL_messages_appendTodoList
                || request instanceof TLRPC.TL_messages_sendScreenshotNotification
                || isDisappearingMediaOpened(request)) {
            return GhostPolicy.Action.OTHER_USER_ACTION;
        }
        return GhostPolicy.Action.NONE;
    }

    /** @return the chat the action is addressed to, or null if it is unknown */
    public static TLRPC.InputPeer peerOf(TLObject request) {
        if (request instanceof TLRPC.TL_messages_sendMessage r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendMedia r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendMultiMedia r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_forwardMessages r) {
            return r.to_peer;
        } else if (request instanceof TLRPC.TL_messages_sendInlineBotResult r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendQuickReplyMessages r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendScheduledMessages r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_startBot r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendReaction r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendPaidReaction r) {
            return r.peer;
        } else if (request instanceof TL_stories.TL_stories_sendReaction r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_editMessage r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendVote r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_toggleTodoCompleted r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_appendTodoList r) {
            return r.peer;
        } else if (request instanceof TLRPC.TL_messages_sendScreenshotNotification r) {
            return r.peer;
        }
        return null;
    }
}
