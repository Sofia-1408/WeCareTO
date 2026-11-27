# WeCareTO — Sofia's Maps Setup

## 1. Get the latest project

Pull the latest changes from `master` and open the project in Android Studio.
The shared Maps key is already included in `maps.properties`. You do not need
to create another key or start a Google Cloud trial.

If your `local.properties` contains a different `MAPS_API_KEY`, remove that
line to use the shared key. Keep your `sdk.dir` setting.

## 2. Find your debug SHA-1

In Android Studio, open **Gradle → app → Tasks → android → signingReport**
and run it.

If that task is not listed, open Android Studio's Terminal in the project
folder and run the command for your computer:

**macOS or Linux:**

```sh
bash ./gradlew :app:signingReport
```

**Windows PowerShell:**

```powershell
.\gradlew.bat :app:signingReport
```

In the output, find the section marked `Variant: debug`. Copy its complete
`SHA1` value, including the colons. Use `SHA1`, not `SHA-256` or a release
variant's fingerprint.

Send that fingerprint to Akin and say that it came from your debug variant.
Only the fingerprint is needed; do not send your keystore file or passwords.

## 3. Build after your fingerprint is authorized

Once Akin confirms your fingerprint has been added:

1. Sync the project with Gradle.
2. Select the `app` run configuration and a phone or emulator.
3. Build and run the app. If Maps still reports an authorization error, wait
   up to five minutes for the restriction update, then close and reopen the app.

The production Map Screen still needs the frontend implementation. A successful
app launch alone does not confirm that map tiles can load.

If you switch computers or recreate your debug keystore, repeat the SHA-1 step.

[Google's signing-report instructions](https://developers.google.com/android/guides/client-auth)
