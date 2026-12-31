/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.net.URI;
import java.net.URISyntaxException;

/** Links to Instagram are opened by ClearFeed, another app of the same user, if it is installed. */
public final class InstagramLinks {

    static final String CLEARFEED_PACKAGE = "app.clearfeed";
    static final String CLEARFEED_ACTIVITY = "app.clearfeed.MainActivity";

    private InstagramLinks() {
    }

    /** @return the https link if this is a page of Instagram, otherwise null. */
    static String instagramUrl(String url) {
        if (url == null) {
            return null;
        }
        final URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            return null;
        }
        final String scheme = uri.getScheme();
        final String host = uri.getHost();
        // a link written without "https://" gets "http://" in this app
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)
                || !"instagram.com".equalsIgnoreCase(host) && !"www.instagram.com".equalsIgnoreCase(host)
                || uri.getRawUserInfo() != null || uri.getPort() != -1) {
            return null;
        }
        return "https" + uri.toString().substring(scheme.length());
    }

    /** @return false if the link must be opened as usual. */
    public static boolean openInClearFeed(Context context, Uri link) {
        final String url = link == null ? null : instagramUrl(link.toString());
        if (url == null) {
            return false;
        }
        final Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            // Before Android 13 an older ClearFeed that knows nothing of links would open without the link.
            intent.setPackage(CLEARFEED_PACKAGE);
            if (context.getPackageManager().queryIntentActivities(intent, 0).isEmpty()) {
                return false;
            }
            intent.setPackage(null);
            intent.setComponent(new ComponentName(CLEARFEED_PACKAGE, CLEARFEED_ACTIVITY));
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
