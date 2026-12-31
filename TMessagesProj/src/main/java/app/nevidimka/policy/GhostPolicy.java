/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka.policy;

/**
 * Rules of the ghost mode. No Android or Telegram classes here, so the rules are covered by plain unit tests.
 * <p>
 * While the user is hidden, the app sends no regular "online"/"offline" packets at all. The only status
 * packets allowed out are single "offline" ones: when the mode is switched on and right after the user did
 * something visible (sent a message, put a reaction). That is what keeps "last seen" from moving by itself.
 */
public final class GhostPolicy {

    /** What the app is about to send to the server. */
    public enum Action {
        /** Messages, media, forwards, stickers from bots, secret chat messages. */
        SEND_MESSAGE,
        /** Reactions on messages and stories. */
        REACTION,
        /** Other things done by the user: editing, voting, ticking a checklist. */
        OTHER_USER_ACTION,
        /** Everything the app does on its own. */
        NONE
    }

    private GhostPolicy() {
    }

    /**
     * @param hideOnline    the user is hidden
     * @param sentByGhost   the packet was created by the ghost mode itself
     * @return true if the status packet may be sent
     */
    public static boolean maySendStatus(boolean hideOnline, boolean sentByGhost) {
        return !hideOnline || sentByGhost;
    }

    /**
     * @return true if an "offline" packet has to follow this request
     */
    public static boolean mustGoOfflineAfter(boolean hideOnline, boolean offlineAfterAction, boolean chatExcluded, Action action) {
        return hideOnline && offlineAfterAction && !chatExcluded && action != Action.NONE;
    }

    /**
     * Opening disappearing media is always reported, otherwise it would stay unopened for the sender.
     *
     * @return true if the read receipt must not be sent
     */
    public static boolean mustHideRead(boolean hideRead, boolean allowedOnce, boolean chatExcluded, boolean disappearingMedia) {
        return hideRead && !allowedOnce && !chatExcluded && !disappearingMedia;
    }
}
