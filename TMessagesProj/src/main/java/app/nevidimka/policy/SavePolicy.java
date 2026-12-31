/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka.policy;

/**
 * Decides whether an old version of an edited message or a deleted message may be kept on the phone.
 * No Android or Telegram classes here, so the rules are covered by plain unit tests.
 */
public final class SavePolicy {

    private SavePolicy() {
    }

    /** What is known about the message. Everything is false or zero for an ordinary message. */
    public static final class Facts {
        /** The message belongs to a secret chat. */
        public boolean secretChat;
        /** The chat or the message forbids saving and forwarding. */
        public boolean contentProtected;
        /** Self-destruct timer of the message, seconds. */
        public int ttl;
        /** Auto-delete timer of the chat, seconds. */
        public int ttlPeriod;
        /** Timer of the media, seconds. View-once media has Integer.MAX_VALUE here. */
        public int mediaTtl;
        /** Media that is shown for a payment. */
        public boolean paidMedia;
        /** Service messages that live only on the screen. */
        public boolean ephemeral;
    }

    public static boolean maySaveFromChat(boolean secretChat, boolean contentProtected) {
        return !secretChat && !contentProtected;
    }

    public static boolean maySave(Facts facts) {
        return facts != null
                && maySaveFromChat(facts.secretChat, facts.contentProtected)
                && facts.ttl == 0
                && facts.ttlPeriod == 0
                && facts.mediaTtl == 0
                && !facts.paidMedia
                && !facts.ephemeral;
    }

    /** An edit is kept only if both the old and the new version may be kept. */
    public static boolean maySaveEdit(Facts oldVersion, Facts newVersion) {
        return maySave(oldVersion) && maySave(newVersion);
    }
}
