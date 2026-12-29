# Element X QuickMe nightly

## Install on either Android phone

1. Open <https://overdub.quickme.at/element-x-android/main.apk> on the phone, or take the same
   [universal APK](https://github.com/BierDav/element-x-android/releases/latest/download/Element-X.apk) from GitHub.
   No GitHub account or developer key is needed.
2. Allow the browser to install apps when Android asks. Install **Element X QuickMe nightly**.
3. Sign in and verify the new Matrix device. The separate package
   `at.quickme.element.nightly` has its own data. Keep the official client until you
   have verified the new session and can read encrypted history.
4. Allow notifications. Once the session is verified, the F-Droid build registers
   the built-in QuickMe distributor automatically. Existing distributor choices
   are kept. To switch, select **QuickMe** in notification settings. Run the
   notification troubleshooter and check delivery and calls with the screen locked.
   If Android delays notifications, check the app's battery restrictions.

The app updates itself: it asks when there is a newer build of Main, and Android confirms the first installation.
Updates keep all data. If the app is still in Obtainium, remove it there: all nightlies have the same version code, so
Obtainium could replace the build of a branch. The APK certificate SHA-256 is
`936ff0c8410f64bfb8116f6f30f76b1f97817ca3f6ef7c41a6738221a4606369`.

## Notifications and crash reports

A quiet ongoing notification keeps the connection to `matrix-push.quickme.at`
open. Each account on this installation has a separate random subscription URL.
Keep this URL private. The homeserver sends event and room IDs and counts to the
gateway. Element fetches message content from the homeserver. The gateway buffers
notifications in memory for up to an hour so the app can catch up after a disconnect.
Turning off notifications for this device or signing out ends the subscription.

The fork automatically sends Android crash reports to `sentry.quickme.at`.
PostHog and Element analytics are disabled. The app skips the analytics prompt
and does not record session replays, interaction breadcrumbs or performance traces.

## Check an over-the-air update

The nightly checks automatically on startup and after five seconds in the
foreground. Open **Settings → Overdub updates** to check again or retry a
failed check. This checks for patches compatible with the installed build.
**Settings → Overdub** also checks for a new APK.

A downloaded patch takes effect the next time the app process starts. To apply
it immediately, tap **App info**, choose **Force stop**, then reopen the app.
Swiping the app out of Recents may leave it running. Never clear storage.
The short Git commit at the end of the version in Settings should change to
the published one while the numeric Android version code stays the same.

[Overdub](https://github.com/BierDav/overdub) is experimental. It checks signatures
and the native build ID. The server receives a random installation ID and health
reports. A background start does not count as a failed launch. A foreground start
is marked healthy after five seconds resumed. The runtime can roll back a bad
patch. Repository writers can take a rollout back in the
[console](https://overdub.quickme.at/). That returns the phone to the shipped APK.

## Try a branch or live code

**Settings → Overdub** lists Main, the builds of all open branches and the last live previews. A link from a pull
request or a chat opens the same question directly. Your account and your data stay. A bar at the top shows what runs
instead of Main. Tap it to go back. [Tracks](https://github.com/BierDav/overdub/blob/main/docs/tracks.md) explains
what the app checks, and [share-a-build](skill/share-a-build.md) how to make such a build.

* **All nightlies have the version code 2000000000.** Android then takes each of them over the others. It never takes a
  lower one, so this number stays for ever.
* **The server signs branches** with the APK key and a key of its own. Main is only signed in GitHub Actions. The app
  accepts no branch as Main.
* **A build says what data it can read:** the hashes of all `*.sqm` files, the highest `AppMigration`, and the date of
  the Matrix SDK. The app does not open one that knows less than the phone has seen.
* **If a branch crashes at the start,** open its link in a browser and choose **Install Main**.
* **Live code** covers only `fork/`. **Keep this version** holds the current state in memory until the app is closed.

## Self-updating development build

Fleet installs `at.quickme.element.debug` on the Pixel only when that package
is missing. It verifies the current signed Overdub offer and the APK before
installing it. The nightly stays installed with its data. Sign in separately
in the debug app. Use a test account because this build is debuggable.

Open **Settings → Overdub** to manage the debug app’s own updates.
On Main, **Install now** checks for a newer signed APK or installs the verified
download. **Install when idle** waits until sign-in, calls and open conversations
are finished. Track checks normally run on foreground entry at most once every
15 minutes. A live dev server checks the installed APK feed every ten seconds
in the foreground and starts installation as soon as verification succeeds,
even in an open chat. Package replacement stops the app. Reopen it afterwards.

To use **Enable Shizuku**, start Shizuku and grant access from Overdub settings.
The grant covers the whole debug app, including code from live previews.
Only authorise it if you trust every source. Revoke the grant in Shizuku.
Android may ask you to confirm installation when Shizuku is unavailable.

On pushes to `main`, the debug jobs in `fork-kit.yml` build an unsigned
F-Droid debug APK with `-PquickmeDebug=true -PforkCode=<Unix seconds>`.
The isolated `debug-apk-signing` job uses a dedicated Android signer and
Overdub key. It publishes to the `development` channel of
`https://overdub.quickme.at/element-x-android-debug` using GitHub Actions OIDC.
Keep that environment restricted to `main`. Keep both private keys backed
up. Changing the Android signer prevents in-place upgrades.

### Switch sources on a debug build

Open **Overdub** at the top of Settings or on the first sign-in screen.
When a preview or another track is selected, tap the bar above the app to
open this page from anywhere. Select **Main** to end a preview and return
to the installed app and the default rollout.

* **Tracks** select an Overdub rollout group on the signed APK feed. Add the
  group name configured by the publisher, then select it. Static feeds ignore
  groups. Switching tracks changes future offers. It cannot downgrade an APK
  or replace the configured channel, feed or verification key.
* **Dev servers** accept the public link printed by `overdub dev --project fork --target android`.
  Only select computers you trust with your Matrix account. Selecting one
  runs its code with the app’s permissions. Saved links require a fresh
  selection after process restart. A local build with `-PoverdubLocalDev=true`
  can connect automatically to the checkout that built it. Select **Main**
  to disable that connection. A disconnected server may leave its last
  revision visible until you switch away.
* **Pin live revision** stops live changes and keeps the current code as a
  snapshot. Switch among the last five snapshots or select a server to
  resume hot reload. Snapshots exist only in the current app process.
* **Snapshots** pause installation. Switch back to Main or a dev server to resume.
  A preview link only changes the live Kotlin source. It cannot change the
  installed APK’s update feed, Android signer or Overdub verification key.
  A “New build required” message means a compatible native build must reach
  that feed. On older builds, select Main once to let the upgrade install.

### What a dev server can change

A connected Overdub server runs the functions compiled by [fork](../fork/build.gradle.kts).
Calling a regular Android screen from a live composable leaves that screen in the APK.

| Edit | What happens in a compatible preview |
| --- | --- |
| [Live Kotlin sources](../fork/live-sources.txt) and `fork/src/androidMain/kotlin/` | Overdub compiles the change in memory. Examples include the theme, text, navigation transitions and space badge. Reopen a screen to see values that were computed once. |
| A published translation | Schmäh refreshes the Compose resources in the foreground. The Android strings stay available offline. |
| Other Kotlin, Android resources, manifests, libraries or Gradle scripts | The APK watcher can build a signed update. Reopen the preview after Android replaces the package. |
| The list of live files, dependencies of the live module or a new native entry point | Rebuild the preview and restart the server with the updated Android manifest from the build. |

The preview compiles the listed files directly from the Android modules and excludes those same
files from their Android compilation. One listed file, `SemanticColors.kt`, is compiled in
`fork/tokens` without live instrumentation because its generated constructor would exceed
the JVM method size limit. Editing it triggers an APK build. Keep the list sorted and include
dependencies used in the same package. Generated resource IDs, dependency injection, Android services and the
Rust SDK belong to the native build. Check the compiler report after a real edit. The regular
nightly still uses the smaller live module and its original release checks.

### Live translations

[Schmäh](https://schmaeh.quickme.at) serves the `element-x-android` project on `stable`.
Use the resource name under `string` or `plurals`. Keep the numbered slots and their types.
The app sends only its catalogue digest and language to the public delivery service. Formatting
with names, counts and other user data happens locally. Corrections apply to the matching
catalogue and leave Android's original resources available for missing translations and
non-Compose consumers.

Keep upstream's generated XML intact. After adding or updating source strings, regenerate
[the catalogue](../app/src/main/assets/schmaeh/catalog.json) with `python3 -B tools/fork/schmaeh.py`
and commit it with the XML. After the commit reaches Main, use `schmaeh projects sync element-x-android`
to carry unchanged translations forward. For a first import, `python3 -B tools/fork/schmaeh.py --seed`
publishes existing Android translations for missing keys. Already edited keys in that catalogue
are left alone. There is no Schmäh write token in the app.

### Watch Android edits during a local preview

Use a separate development feed, signing key and package for a local preview. The installed Fleet
build trusts the signing service on Main. Its server picker cannot replace that trust.
On the first run, compile the host with `./gradlew -p fork -PoverdubLocalDev=true compileAndroidMain`.
Start `overdub dev --project fork --target android`, copy the printed `overdub://dev/` link and
stop it before adding the feed. Run `overdub keygen` outside the checkout for a new feed.
Set the Gradle project environment variables `ORG_GRADLE_PROJECT_overdubApkServer` to this
checkout's public Overdub link and `ORG_GRADLE_PROJECT_overdubApkPublicKey` to the public
part of the local feed key. Set `PREVIEW_SIGNING_KEY` to the private key file outside the
checkout, `PREVIEW_FEED` to the public directory and `PREVIEW_GRADLE_INIT` to a Gradle init
script that supplies the distinct preview application ID.

Build once with `python3 tools/fork/live.py --build`. Use the resulting APK for the first install.
Start `overdub dev --project fork --target android --apk-feed "$PREVIEW_FEED/apk/<preview-id>/development"`.
Run `nix shell nixpkgs#watchexec -c python3 tools/fork/live.py --watch` next to it.
The watcher publishes successful Android builds to that local feed and queues edits made
during a build. It never writes to the Main feed.

## Try a separate development feed

Overdub’s [APK installer](https://github.com/BierDav/overdub/blob/v0.1.0-beta.8/docs/android-apk.md)
requires Android 8 or later. Local debug builds use the public debug keystore
in this repository and cannot replace the Fleet build. Use a separate device
or emulator for local testing.

1. Use the matching Overdub CLI to run `overdub keygen` once outside the checkout.
   Keep the private key for publishing. Use a dedicated HTTPS feed and the public
   key printed by the CLI. Keep them separate from the nightly patch rollout.
2. Set `overdubApkServer` and `overdubApkPublicKey` as Gradle properties and build
   a universal debug APK. Increase `forkCode` for each publication.

   ```sh
   ./gradlew :app:assembleFdroidDebug -PforkCode="$(date +%s)" \
     -PoverdubApkServer="$FEED_URL" -PoverdubApkPublicKey="$PUBLIC_KEY"
   ```

3. Install the first build manually. To prepare a later build for a static feed, run
   `overdub publish-apk app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk --key "$KEY_FILE" --to public/`.
   Serve the contents of `public/` at the feed URL. Upload the APK before its
   `latest` descriptor. Keep the same Android signer and the default `development` channel.
4. Open **Settings → Overdub → Overdub APK updates** to check manually. Android may ask
   for installation approval. Enabling Shizuku is optional.

Omitting all feed properties keeps the usual debug build and its Android 7 minimum.
Release builds never include the installer, and the nightly only the one for Main and branches.

## Ship a change

* The normal Android Gradle modules stay native. Overdub targets Kotlin
  Multiplatform, so `fork/` is a separate Android KMP build included in the app.
  Put updateable Kotlin and Jetpack Compose code under `fork/src/androidMain/kotlin/`.
  The main content frame and version formatter are examples. Adding new entry
  points to the surrounding app requires an APK.
* Keep the Overdub version in the Gradle catalogue and the CLI version and
  SHA-256 in `fork-kit.yml` and `fork-nightly.yml` in sync. Ship a new APK and its manifests after
  upgrading Overdub, before publishing patches built with the new compiler.
* Every push to `main` queues a cumulative update. The job compares each release
  with the full pushed tree. It restores the seven latest nightlies up to the
  last native change from their `overdub.zip` release assets. Keep the assets
  with their tags. Each contains the exact Android manifest and library list
  used for that APK. A new revision getter makes even a revert reach phones.
* A library, resource, build script or native app change, a compiler refusal,
  missing release data or a publishing failure leaves the OTA run red and
  requests a [native build](https://github.com/BierDav/element-x-android/actions/workflows/fork-nightly.yml)
  immediately. Check that release on both phones. Devices older than the supported
  set must update their APK. A scheduled build runs every day at 02:17 UTC.
  Unix seconds name the release and the version, while the Android version code stays the same.
  The job **Offer it in the app as Main** then publishes the APK for the app itself.
* The OTA caller lives in `fork-kit.yml` so an expected OTA refusal cannot hold
  the next sync indefinitely. The guard runs only for pull requests. The native
  workflow runs separately and its failures still block automatic merges.
* Run `python3 -B -m unittest discover -s tools/fork/tests` to test release selection.
  With JDK 21, Android SDK 37.1 and the matching Overdub CLI installed, run
  `./gradlew -p fork overdubRelease`, edit a function and run `overdub update --project fork`.
  Inspect a local patch with `overdub inspect fork/build/overdub/updates/local/android.ovd`.
  Local release data stays out of Git.

## Maintenance

[BierDav/fork-kit](https://github.com/BierDav/fork-kit/actions/workflows/sync-forks.yml)
checks upstream `element-hq/element-x-android:develop` every two hours. Clean changes
merge through a PR to `main` after **Check nightly** and **fork-kit/hold** pass.
Apply `fork-kit:hold` to pause a PR. Resolve conflicts on `fork-kit/sync`.
Review upstream changes to `.github/` before dispatching the central workflow
for this repository with `allow-workflow-changes`. Check for new upstream workflows
and disable them in Actions. The inherited workflows remain unchanged on disk.

Keep the `apk-signing`, `debug-apk-signing` and `ota-signing` environments restricted to the branch
`main` only. PR builds are unsigned. The publishing runners never check out app code.
An encrypted external backup holds the PKCS12 keystore, its password and the
Overdub signing key. Restore the original keys if an environment must be recreated.
Changing the APK signer prevents in-place upgrades.
