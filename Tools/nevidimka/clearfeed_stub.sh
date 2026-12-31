#!/usr/bin/env bash
# Builds two tiny stand-ins for ClearFeed for the launch test: version 12 knows no links, version 13 does.
#   clearfeed_stub.sh out-dir
set -euo pipefail
out="$1"
tools="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -n 1)"
platform="$(ls -d "$ANDROID_HOME"/platforms/android-[0-9]* | sort -V | tail -n 1)/android.jar"
mkdir -p "$out/src/app/clearfeed" "$out/classes"
cat > "$out/src/app/clearfeed/MainActivity.java" << 'JAVA'
package app.clearfeed;

public class MainActivity extends android.app.Activity {
    @Override
    protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView view = new android.widget.TextView(this);
        view.setPadding(50, 400, 50, 50);
        view.setText("opened " + getIntent().getDataString());
        setContentView(view);
    }
}
JAVA
javac -source 8 -target 8 -nowarn -cp "$platform" -d "$out/classes" "$out/src/app/clearfeed/MainActivity.java"
"$tools/d8" --min-api 26 --lib "$platform" --output "$out" "$out"/classes/app/clearfeed/*.class
keytool -genkeypair -alias stub -keyalg RSA -validity 30 -dname 'CN=stub' -keystore "$out/stub.p12" -storetype PKCS12 -storepass stub-test
for version in 12 13; do
  filter=''
  [ "$version" = 13 ] && filter='<intent-filter><action android:name="android.intent.action.VIEW"/><category android:name="android.intent.category.DEFAULT"/><category android:name="android.intent.category.BROWSABLE"/><data android:scheme="https" android:host="instagram.com"/><data android:scheme="https" android:host="www.instagram.com"/></intent-filter>'
  cat > "$out/AndroidManifest.xml" << XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.clearfeed">
  <application android:label="ClearFeed stub" android:hasCode="true">
    <activity android:name=".MainActivity" android:exported="true">
      <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
      $filter
    </activity>
  </application>
</manifest>
XML
  "$tools/aapt2" link --manifest "$out/AndroidManifest.xml" -I "$platform" --min-sdk-version 26 --target-sdk-version 35 \
    --version-code "$version" --version-name "$version" -o "$out/unsigned.apk"
  (cd "$out" && zip -q -j unsigned.apk classes.dex)
  "$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/clearfeed-$version.apk"
  "$tools/apksigner" sign --ks "$out/stub.p12" --ks-pass pass:stub-test "$out/clearfeed-$version.apk"
done
