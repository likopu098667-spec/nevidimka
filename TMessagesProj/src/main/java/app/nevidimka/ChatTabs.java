/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import android.util.SparseArray;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/**
 * The four tabs of the chat list: groups, private chats, channels and bots.
 * They exist only in this app. The folders of the account are neither shown nor changed.
 */
public final class ChatTabs {

    public static final boolean ENABLED = true;

    /** Ids of user folders are below 256, so they never meet these. */
    private static final int FIRST_ID = 1001;
    private static final int COUNT = 4;

    private ChatTabs() {
    }

    public static boolean isBuiltIn(int filterId) {
        return filterId >= FIRST_ID && filterId < FIRST_ID + COUNT;
    }

    private static int flagsOf(int index) {
        switch (index) {
            case 0:
                return MessagesController.DIALOG_FILTER_FLAG_GROUPS;
            case 1:
                return MessagesController.DIALOG_FILTER_FLAG_CONTACTS | MessagesController.DIALOG_FILTER_FLAG_NON_CONTACTS;
            case 2:
                return MessagesController.DIALOG_FILTER_FLAG_CHANNELS;
            default:
                return MessagesController.DIALOG_FILTER_FLAG_BOTS;
        }
    }

    public static String nameOf(int filterId) {
        switch (filterId - FIRST_ID) {
            case 0:
                return LocaleController.getString(R.string.NevidimkaTabGroups);
            case 1:
                return LocaleController.getString(R.string.NevidimkaTabPrivate);
            case 2:
                return LocaleController.getString(R.string.NevidimkaTabChannels);
            default:
                return LocaleController.getString(R.string.NevidimkaTabBots);
        }
    }

    /** Adds the tabs after "All chats", which stays in the list but is never shown. */
    public static void addTo(ArrayList<MessagesController.DialogFilter> filters, SparseArray<MessagesController.DialogFilter> filtersById) {
        for (int i = 0; i < filters.size(); i++) {
            filters.get(i).order = 0;
        }
        for (int i = 0; i < COUNT; i++) {
            final MessagesController.DialogFilter filter = new MessagesController.DialogFilter();
            filter.id = FIRST_ID + i;
            filter.order = i + 1;
            filter.color = -1;
            filter.name = nameOf(filter.id);
            filter.pendingUnreadCount = filter.unreadCount = -1;
            filter.flags = flagsOf(i) | MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_ARCHIVED;
            filters.add(filter);
            filtersById.put(filter.id, filter);
        }
    }

    /** A chat pinned in the account is on top of its tab too, in the same order. */
    public static void copyPinned(MessagesController.DialogFilter filter, ArrayList<TLRPC.Dialog> dialogs) {
        if (filter == null || !filter.isBuiltIn()) {
            return;
        }
        filter.pinnedDialogs.clear();
        for (int i = 0, n = dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (dialog != null && dialog.pinned && dialog.folder_id == 0 && !(dialog instanceof TLRPC.TL_dialogFolder)) {
                // the chat list puts larger numbers first, tabs put smaller numbers first
                filter.pinnedDialogs.put(dialog.id, -dialog.pinnedNum);
            }
        }
    }
}
