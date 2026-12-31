package com.radolyn.ayugram.utils;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import app.nevidimka.GhostRequests;
import app.nevidimka.policy.GhostPolicy;
import tw.nekomimi.nekogram.NekoConfig;

public class AyuGhostUtils {

    private static final int OFFLINE_DELAY_MS = 1000;

    public static Long getDialogId(TLRPC.InputPeer peer) {
        long dialogId;
        if (peer.chat_id != 0) {
            dialogId = -peer.chat_id;
        } else if (peer.channel_id != 0) {
            dialogId = -peer.channel_id;
        } else {
            dialogId = peer.user_id;
        }

        return dialogId;
    }

    public static Long getDialogId(TLRPC.InputChannel peer) {
        return -peer.channel_id;
    }

    public static Long getDialogId(TLRPC.TL_inputEncryptedChat peer) {
        if (peer == null) {
            return null;
        }
        return (long) DialogObject.getEncryptedChatId(peer.chat_id);
    }

    public static ConnectionsManager getConnectionsManager() {
        return ConnectionsManager.getInstance(UserConfig.selectedAccount);
    }

    public static MessagesController getMessagesController() {
        return MessagesController.getInstance(UserConfig.selectedAccount);
    }

    public static MessagesStorage getMessagesStorage() {
        return MessagesStorage.getInstance(UserConfig.selectedAccount);
    }

    public static void markReadOnServer(int messageId, TLRPC.InputPeer peer, boolean internal) {
        TLObject req;
        if (peer instanceof TLRPC.TL_inputPeerChannel) {
            TLRPC.TL_channels_readHistory request = new TLRPC.TL_channels_readHistory();
            request.channel = MessagesController.getInputChannel(peer);
            request.max_id = messageId;
            req = request;
        } else {
            TLRPC.TL_messages_readHistory request = new TLRPC.TL_messages_readHistory();
            request.peer = peer;
            request.max_id = messageId;
            req = request;
        }

        AyuState.setAllowReadPacket(true, 1);
        getConnectionsManager().sendRequest(req, (response, error) -> {
            if (error == null) {
                if (response instanceof TLRPC.TL_messages_affectedMessages res) {
                    getMessagesController().processNewDifferenceParams(-1, res.pts, -1, res.pts_count);
                }
                if (internal) FileLog.d("GhostMode: Read-after-send request completed.");
                // Go offline after sending
                if (NekoConfig.sendOfflinePacketAfterOnline.Bool() && !internal) {
                    scheduleOffline(UserConfig.selectedAccount);
                }
            }
        });
    }

    public static void markReadOnServer(MessageObject message, boolean internal) {
        int messageId = message.getId();
        long dialogId = message.getDialogId();
        TLRPC.EncryptedChat encryptedChat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
        TLRPC.InputPeer inputPeer = getMessagesController().getInputPeer(message.messageOwner.peer_id);
        boolean readMessageContents = message.isVoice() || message.isRoundVideo();
        TLObject req;
        if (inputPeer instanceof TLRPC.TL_inputPeerChannel) {
            if (readMessageContents) {
                TLRPC.TL_channels_readMessageContents request = new TLRPC.TL_channels_readMessageContents();
                request.channel = MessagesController.getInputChannel(inputPeer);
                request.id.add(messageId);
                req = request;
            } else {
                TLRPC.TL_channels_readHistory request = new TLRPC.TL_channels_readHistory();
                request.channel = MessagesController.getInputChannel(inputPeer);
                request.max_id = messageId;
                req = request;
            }
        } else if (encryptedChat != null) {
            TLRPC.TL_messages_readEncryptedHistory request = new TLRPC.TL_messages_readEncryptedHistory();
            request.peer = new TLRPC.TL_inputEncryptedChat();
            request.peer.chat_id = encryptedChat.id;
            request.peer.access_hash = encryptedChat.access_hash;
            request.max_date = message.messageOwner.date != 0 ? message.messageOwner.date : getConnectionsManager().getCurrentTime();
            req = request;
        } else if (readMessageContents) {
            TLRPC.TL_messages_readMessageContents request = new TLRPC.TL_messages_readMessageContents();
            request.id.add(messageId);
            req = request;
        } else {
            TLRPC.TL_messages_readHistory request = new TLRPC.TL_messages_readHistory();
            request.peer = inputPeer;
            request.max_id = messageId;
            req = request;
        }

        AyuState.setAllowReadPacket(true, 1);
        getConnectionsManager().sendRequest(req, (response, error) -> {
            if (error == null) {
                if (response instanceof TLRPC.TL_messages_affectedMessages res) {
                    getMessagesController().processNewDifferenceParams(-1, res.pts, -1, res.pts_count);
                }
                if (internal) FileLog.d("GhostMode: Read-after-send request completed.");
                // Go offline after sending
                if (NekoConfig.sendOfflinePacketAfterOnline.Bool() && !internal) {
                    scheduleOffline(UserConfig.selectedAccount);
                }
            }
        });
    }

    /** Tells the server the new status at once after the user has switched the mode. */
    public static void announceStatus() {
        if (NekoConfig.sendOnlinePackets.Bool()) {
            performStatusRequest(UserConfig.selectedAccount, false);
            return;
        }
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                performStatusRequest(account, true);
            }
        }
    }

    public static void scheduleOffline(int account) {
        Utilities.globalQueue.postRunnable(() -> performStatusRequest(account, true), OFFLINE_DELAY_MS);
    }

    private static void performStatusRequest(int account, boolean offline) {
        GhostRequests.GhostStatus request = new GhostRequests.GhostStatus();
        request.offline = offline;

        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> FileLog.d("GhostMode: Status request completed."));
    }

    public static InterceptResult interceptRequest(TLObject object, RequestDelegate onCompleteOrig) {
        Long dialogId = extractDialogId(object);
        boolean readExcluded = dialogId != null && AyuGhostPreferences.getGhostModeReadExclusion(dialogId);
        boolean typingExcluded = dialogId != null && AyuGhostPreferences.getGhostModeTypingExclusion(dialogId);
        boolean hideOnline = !NekoConfig.sendOnlinePackets.Bool();

        // Regular status packets are not sent at all, so that "last seen" does not move by itself
        if (object instanceof TL_account.updateStatus && !GhostPolicy.maySendStatus(hideOnline, object instanceof GhostRequests.GhostStatus)) {
            sendFakeTrue(onCompleteOrig);
            return InterceptResult.BLOCKED;
        }

        // Block typing if disabled
        if (!NekoConfig.sendUploadProgress.Bool() && (object instanceof TLRPC.TL_messages_setTyping || object instanceof TLRPC.TL_messages_setEncryptedTyping)) {
            if (!typingExcluded) {
                FileLog.d("GhostMode: Blocking typing status request.");
                sendFakeTrue(onCompleteOrig);
                return InterceptResult.BLOCKED;
            }
        }

        // Block read receipts if disabled
        if (!NekoConfig.sendReadMessagePackets.Bool() && isReadMessageRequest(object)) {
            boolean disappearingMedia = GhostRequests.isDisappearingMediaOpened(object);
            boolean allowedOnce = !disappearingMedia && AyuState.getAllowReadPacket();
            if (GhostPolicy.mustHideRead(true, allowedOnce, readExcluded, disappearingMedia)) {
                FileLog.d("GhostMode: Blocking read status request and sending fake response.");
                sendFakeReadResponse(onCompleteOrig);
                return InterceptResult.BLOCKED;
            }
        }
        if (!NekoConfig.sendReadStoriesPackets.Bool() && isReadStoriesRequest(object)) {
            if (!readExcluded) {
                FileLog.d("GhostMode: Blocking story read request.");
                return InterceptResult.BLOCKED;
            }
        }

        // Handle Mark read after sending
        handleReadAfterSend(object);

        // Go offline after the user did something
        boolean goOffline = GhostPolicy.mustGoOfflineAfter(
                hideOnline,
                NekoConfig.sendOfflinePacketAfterOnline.Bool(),
                typingExcluded,
                GhostRequests.actionOf(object)
        );
        return goOffline ? InterceptResult.PROCEED_THEN_OFFLINE : InterceptResult.PROCEED;
    }

    private static void handleReadAfterSend(TLObject object) {
        if (NekoConfig.markReadAfterSend.Bool() && !NekoConfig.sendReadMessagePackets.Bool()) {
            TLRPC.InputPeer peer = GhostRequests.actionOf(object) == GhostPolicy.Action.SEND_MESSAGE ? GhostRequests.peerOf(object) : null;

            if (peer != null) {
                var dialogId = AyuGhostUtils.getDialogId(peer);
                if (AyuGhostPreferences.getGhostModeReadExclusion(dialogId)) {
                    return;
                }
                getMessagesStorage().getStorageQueue().postRunnable(() ->
                    getMessagesStorage().getDialogMaxMessageId(dialogId, maxId ->
                        markReadOnServer(maxId, peer, true)
                    )
                );
            }
        }
    }

    private static Long extractDialogId(TLObject object) {
        if (object instanceof TLRPC.TL_messages_setTyping obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TLRPC.TL_messages_setEncryptedTyping obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TLRPC.TL_messages_readHistory obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TLRPC.TL_messages_readEncryptedHistory obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TLRPC.TL_messages_readDiscussion obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TL_stories.TL_stories_readStories obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TL_stories.TL_stories_incrementStoryViews obj) {
            return getDialogId(obj.peer);
        } else if (object instanceof TLRPC.TL_channels_readHistory obj) {
            return getDialogId(obj.channel);
        } else if (object instanceof TLRPC.TL_channels_readMessageContents obj) {
            return getDialogId(obj.channel);
        } else if (object instanceof TLRPC.TL_messages_getMessagesViews obj) {
            return getDialogId(obj.peer);
        }
        TLRPC.InputPeer actionPeer = GhostRequests.peerOf(object);
        return actionPeer != null ? getDialogId(actionPeer) : null;
    }

    private static void sendFakeTrue(RequestDelegate onCompleteOrig) {
        if (onCompleteOrig == null) {
            return;
        }
        Utilities.stageQueue.postRunnable(() -> {
            try {
                onCompleteOrig.run(new TLRPC.TL_boolTrue(), null);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private static void sendFakeReadResponse(RequestDelegate onCompleteOrig) {
        var fakeRes = new TLRPC.TL_messages_affectedMessages();
        fakeRes.pts = -1;
        fakeRes.pts_count = 0;
        Utilities.stageQueue.postRunnable(() -> {
            try {
                if (onCompleteOrig != null) {
                    onCompleteOrig.run(fakeRes, null);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private static boolean isReadMessageRequest(TLObject object) {
        return object instanceof TLRPC.TL_messages_readHistory ||
                object instanceof TLRPC.TL_messages_readEncryptedHistory ||
                object instanceof TLRPC.TL_messages_readDiscussion ||
                object instanceof TLRPC.TL_messages_readMessageContents ||
                object instanceof TLRPC.TL_channels_readMessageContents ||
                object instanceof TLRPC.TL_channels_readHistory ||
                object instanceof TLRPC.TL_messages_getMessagesViews obj && obj.increment;
    }

    private static boolean isReadStoriesRequest(TLObject object) {
        return object instanceof TL_stories.TL_stories_readStories ||
                object instanceof TL_stories.TL_stories_incrementStoryViews;
    }

    /**
     * @param blockRequest   the request must not reach the server
     * @param goOfflineAfter an "offline" packet has to follow the answer to this request
     */
    public record InterceptResult(boolean blockRequest, boolean goOfflineAfter) {
        static final InterceptResult BLOCKED = new InterceptResult(true, false);
        static final InterceptResult PROCEED = new InterceptResult(false, false);
        static final InterceptResult PROCEED_THEN_OFFLINE = new InterceptResult(false, true);
    }
}
