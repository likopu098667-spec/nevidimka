/*
 * Nevidimka, an unofficial Telegram client. Licensed under GNU GPL v. 3 or later.
 */

package app.nevidimka;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Properties;

/**
 * api_id and api_hash of the person who signs the app. They are not a part of the source code or of
 * the public build: the file is put into the APK right before signing, see Tools/nevidimka/sign_apk.py.
 */
public final class ApiKeys {

    private static final String ASSET = "nevidimka_api.properties";

    private static int id;
    private static String hash = "";

    static {
        try (InputStream stream = ApplicationLoader.applicationContext.getAssets().open(ASSET)) {
            Properties properties = new Properties();
            properties.load(stream);
            id = Integer.parseInt(properties.getProperty("TELEGRAM_APP_ID", "0").trim());
            hash = properties.getProperty("TELEGRAM_APP_HASH", "").trim();
        } catch (FileNotFoundException e) {
            FileLog.d("The build has no API keys, they can be entered on the login screen");
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private ApiKeys() {
    }

    public static int id() {
        return id;
    }

    public static String hash() {
        return hash;
    }
}
