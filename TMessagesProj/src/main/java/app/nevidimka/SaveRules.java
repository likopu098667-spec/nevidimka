/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.concurrent.CountDownLatch;

import app.nevidimka.policy.SavePolicy;

/** Collects facts about a message for {@link SavePolicy}. */
public final class SaveRules {

    private SaveRules() {
    }

    public static boolean maySaveFromDialog(int account, long dialogId) {
        return SavePolicy.maySaveFromChat(DialogObject.isEncryptedDialog(dialogId), isDialogProtected(account, dialogId));
    }

    public static boolean maySaveMessage(int account, long dialogId, TLRPC.Message message) {
        return message != null && SavePolicy.maySave(factsOf(account, dialogId, message));
    }

    public static boolean maySaveEdit(int account, long dialogId, TLRPC.Message oldMessage, TLRPC.Message newMessage) {
        return oldMessage != null && newMessage != null
                && SavePolicy.maySaveEdit(factsOf(account, dialogId, oldMessage), factsOf(account, dialogId, newMessage));
    }

    static SavePolicy.Facts factsOf(int account, long dialogId, TLRPC.Message message) {
        SavePolicy.Facts facts = new SavePolicy.Facts();
        facts.secretChat = DialogObject.isEncryptedDialog(dialogId)
                || message instanceof TLRPC.TL_message_secret
                || message instanceof TLRPC.TL_messageService && message.action instanceof TLRPC.TL_messageEncryptedAction;
        facts.contentProtected = message.noforwards || !facts.secretChat && isDialogProtected(account, dialogId);
        facts.ttl = message.ttl;
        facts.ttlPeriod = message.ttl_period;
        facts.mediaTtl = message.media != null ? message.media.ttl_seconds : 0;
        facts.paidMedia = message.media instanceof TLRPC.TL_messageMediaPaidMedia;
        facts.ephemeral = MessageObject.isEphemeral(message);
        return facts;
    }

    /** A group or a channel that is not known to the app is treated as protected. */
    private static boolean isDialogProtected(int account, long dialogId) {
        if (dialogId == 0) {
            return true;
        }
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return true;
        }
        MessagesController controller = MessagesController.getInstance(account);
        MessagesStorage storage = MessagesStorage.getInstance(account);
        if (DialogObject.isChatDialog(dialogId)) {
            TLRPC.Chat chat = controller.getChat(-dialogId);
            if (chat == null) {
                chat = onStorageQueue(storage) ? storage.getChat(-dialogId) : storage.getChatSync(-dialogId);
            }
            return chat == null || controller.isChatNoForwards(chat);
        }
        TLRPC.UserFull userFull = controller.getUserFull(dialogId);
        if (userFull == null) {
            userFull = loadUserFull(storage, dialogId);
        }
        return controller.isUserNoForwards(userFull);
    }

    private static boolean onStorageQueue(MessagesStorage storage) {
        return Thread.currentThread() == storage.getStorageQueue();
    }

    private static TLRPC.UserFull loadUserFull(MessagesStorage storage, long userId) {
        if (onStorageQueue(storage)) {
            return readUserFull(storage, userId);
        }
        CountDownLatch latch = new CountDownLatch(1);
        TLRPC.UserFull[] result = new TLRPC.UserFull[1];
        storage.getStorageQueue().postRunnable(() -> {
            try {
                result[0] = readUserFull(storage, userId);
            } finally {
                latch.countDown();
            }
        });
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return result[0];
    }

    private static TLRPC.UserFull readUserFull(MessagesStorage storage, long userId) {
        SQLiteCursor cursor = null;
        try {
            cursor = storage.getDatabase().queryFinalized("SELECT info FROM user_settings WHERE uid = " + userId);
            if (cursor.next()) {
                NativeByteBuffer data = cursor.byteBufferValue(0);
                if (data != null) {
                    TLRPC.UserFull info = TLRPC.UserFull.TLdeserialize(data, data.readInt32(false), false);
                    data.reuse();
                    return info;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return null;
    }
}
