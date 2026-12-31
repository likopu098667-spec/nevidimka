/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The base app has a large screen of extra options. This app has no such screen, so nobody could
 * change those options back. Their values are fixed here and values saved by older versions are ignored.
 */
public final class FixedSettings {

    /** This app shows no sponsored posts, sponsored videos or promoted chats. */
    public static final boolean NO_ADS = true;

    /** This app offers no Premium, Stars, gifts or business features. */
    public static final boolean NO_PAID_FEATURES = true;

    /** Voice messages have no button that turns them into text. */
    public static final boolean NO_VOICE_TO_TEXT = true;

    /** Options with a value chosen for this app. */
    private static final Map<String, Object> CHOSEN = new HashMap<>();

    /** Options that always keep the default value of the base app. */
    private static final Set<String> DEFAULTS = new HashSet<>(Arrays.asList(
            // former "General" screen
            "AlwaysShowDownloadIcon", "CenterActionBarTitle", "CenterActionBarTitleType", "ChatDecoration",
            "CustomTitleUserName", "DefaultHlsVideoQuality", "DisableAvatarBlur", "DisableBotOpenButton",
            "DisableDialogsFloatingButton", "DisableProxyWhenVpnEnabled", "DoNotUnarchiveBySwipe",
            "FolderNameAsTitle", "HideArchive", "HideDividers", "IconReplacements",
            "IgnoreUnreadCount", "MainTabsHideContacts", "MainTabsHideTitles", "NotificationIcon",
            "PreferCommonGroupsTab", "SaveToChatSubfolder", "SliderStyle", "SortByUnread", "SwitchStyle",
            "ActionBarDecoration", "ArchiveFiles", "Win32ExecutableFiles", "disableNotificationBubbles",
            "DisableNumberRounding", "DisableSystemAccount", "DisplayPersianCalendarByLatin", "HidePhone",
            "MapPreviewProvider", "MediaPreview", "NameOrder", "OpenArchiveOnPull", "TabletMode", "TabTitleType",
            "TypefaceUseDefault", "UsePersianCalendar",
            // former "Chat" screen
            "Reply", "Edit", "SelectBetween", "Copy", "Forward", "ChatMenuItemClearDeleted",
            "ChatMenuItemDeleteOwnMessages", "ChatMenuItemGoToMessage", "ChatMenuItemLinkedChat",
            "ChatMenuItemToBeginning", "ChatMenuItemViewDeleted", "ConfirmAllLinks", "CustomEditedMessage",
            "DateOfForwardedMsg", "DefaultDeleteMenu", "DeleteBanUsers", "DeleteReportSpam", "DeleteAll",
            "DoActionsInCommonGroups", "DeleteChatForBothSides", "DisableChannelMuteButton",
            "DisableClickCommandToSend", "DisableMarkdown", "DisablePreviewVideoSoundShortcut",
            "DontAutoPlayNextVoice", "FixLinkPreview",
            "GroupedMessageMenu", "HideBotButtonInInputField", "HideReactions", "HideShareButtonInChannel",
            "MarkdownParser", "MediaViewerMenuItemCopyFrame", "MediaViewerMenuItemCopyPhoto",
            "MediaViewerMenuItemForward", "MediaViewerMenuItemNoQuoteForward", "MediaViewerMenuItemScanQRCode",
            "MediaViewerMenuItemSetProfilePhoto", "MessageColoredBackground", "SearchHashtagDefaultPageChannel",
            "SearchHashtagDefaultPageChat", "ChannelAdministrators", "GroupMembers", "ChannelPermissions",
            "EventLog", "Statistics", "ShowAddToBookmark", "AddToFavorites", "AddToStickers", "CopyPhotoAsSticker",
            "MessageMenuCopyFrame", "CopyLink", "CopyPhoto", "ShowFullAbout", "ShowMessageID", "NoQuoteForward",
            "ShowOnlineStatus", "ShowQuickReplyInBotCommands", "Reactions", "RepeatAsCopy", "ReplyInPrivate",
            "ShowSendAsUnderMessageHint", "SetReminder", "ShowSmallGIF", "TextBold", "TextItalic", "TextMonospace",
            "TextMonoCode", "TextStrikethrough", "TextUnderline", "TextQuote", "TextSpoiler", "TextLink",
            "TextCreateMention", "TextCreateDate", "TextRegular", "TextTranslate", "TextStyleOrder",
            "ShowTimeHint", "TranslateMessageLLM", "TypeMessageHintUseGroupName", "UseEditedIcon", "ZalgoFilter",
            "AskBeforeCalling", "AutoPauseVideo", "ConfirmAVMessage", "DisableInstantCamera",
            "DisableLinkPreviewByDefault", "DisableProximityEvents", "disableSwipeToNextChannel",
            "disableSwipeToNextTopic", "DisableTrending", "DisableVibration", "DontSendGreetingSticker",
            "hideGroupSticker", "HideKeyboardOnChatScroll", "hideSendAsChannel", "HideTimeForSticker",
            "maxRecentStickerCount", "rememberAllBackMessages", "repeatConfirm", "SendCommentAfterForward",
            "showAddToSavedMessages", "showAdminActions", "showChangePermissions", "showMessageHide", "showReport",
            "showSeconds", "showShareMessages", "showSpoilersDirectly", "showTranslate", "showViewHistory",
            "SkipOpenLinkConfirm", "stickerSize", "TakeGIFasVideo", "unreadBadgeOnBackButton",
            "UseChatAttachEnterMenu",
            // former "Experimental" screen, except the saving of deleted and edited messages
            "BackAnimationStyle", "CustomDeletedMark", "EnablePanguOnSending", "EnhancedVideoBitrate",
            "HideStoriesFromHeader", "NoiseSuppressAndVoiceEnhance", "PerformanceClass", "VideoPlayerDecoder",
            "RegexFilters", "SaveLocalLastSeen", "MessageSavingSaveMedia", "SaveDeletedMessageForBot",
            "SaveDeletedMessageForBotUser", "SaveMediaInPrivateChannels", "SaveMediaInPrivateChats",
            "SaveMediaInPrivateGroups", "SaveMediaInPublicChannels", "SaveMediaInPublicGroups",
            "SendMp4DocumentAsVideo", "SpringAnimationCrossfade", "TranslucentDeletedMessages", "UseDeletedIcon",
            "customAudioBitrate", "disableChoosingSticker", "forceFontWeightFallback", "UnlimitedFavoredStickers",
            "UnlimitedPinnedDialogs", "PremiumItemEmojiStatus"
    ));

    static {
        // the chat list: groups, private chats, channels and bots, without "All chats"
        CHOSEN.put("HideAllTab", true);
        // the look of the early versions: no bottom bar, no stories
        CHOSEN.put("HideBottomNavigationBar", true);
        CHOSEN.put("DisableStories", true);
        // search is a button in the header
        CHOSEN.put("HideDialogsSearchField", true);
        CHOSEN.put("ShowStickersRowToplevel", false);
        // a double tap sends a reaction, as in the official app
        CHOSEN.put("DoubleTapAction", 1);
        CHOSEN.put("DoubleTapActionOut", 1);
        CHOSEN.put("HideHelpSection", true);
        CHOSEN.put("IdDcType", 0);
        CHOSEN.put("ShowIdAndDc", false);
        CHOSEN.put("CameraInVideoMessages", 0);
        CHOSEN.put("showRepeat", false);
        CHOSEN.put("showMessageDetails", false);
        CHOSEN.put("showDeleteDownloadedFile", false);
        CHOSEN.put("ChatMenuItemHideTitle", false);
        // no "Translate" bar at the top of the chats, a single message can still be translated
        CHOSEN.put("TelegramUIAutoTranslate", false);
        // no paid features, and no pretending to have them
        CHOSEN.put("HidePremiumSection", true);
        CHOSEN.put("localPremium", false);
        CHOSEN.put("ChatMenuItemBoostGroup", false);
        CHOSEN.put("PremiumItemBoosts", false);
        // several parts of a file are requested at once
        CHOSEN.put("enhancedFileLoader", true);
        CHOSEN.put("uploadBoost", true);
        // quick access to the ghost mode, and a sign that it is on
        CHOSEN.put("showGhostInDrawer", true);
        CHOSEN.put("showGhostModeStatus", true);
        CHOSEN.put("CustomTitle", "Невидимка");
        CHOSEN.put("customSavePath", "Nevidimka");
    }

    private FixedSettings() {
    }

    /** @return the value that must be used for the option, or null if the saved value may be used. */
    public static Object valueOf(String key, Object defaultValue) {
        final Object chosen = CHOSEN.get(key);
        if (chosen != null) {
            return chosen;
        }
        return DEFAULTS.contains(key) ? defaultValue : null;
    }

    static Set<String> allKeys() {
        final Set<String> keys = new HashSet<>(DEFAULTS);
        keys.addAll(CHOSEN.keySet());
        return keys;
    }

    static Map<String, Object> chosen() {
        return CHOSEN;
    }

    static Set<String> defaults() {
        return DEFAULTS;
    }
}
