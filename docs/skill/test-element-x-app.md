# Show a change in Element X

Try a visible change in the running app, take pictures before and after, and add them to the pull request. The
primary agent does this once, after everything is integrated.

## Build the app

```sh
./gradlew :app:assembleFdroidDebug
```

This writes an APK for 64-bit ARM to `app/build/outputs/apk/fdroid/debug/`. Its package is
`at.quickme.element.debug`. For the pictures from before the change, build the merge base with `main` in a second
worktree.

## Open it on an emulator

Use an ARM emulator on the `david-mb` device host, never the owner's phone: a local build has another signature than
the app installed there.

1. `device_list`, then `device_open` with `hostId: "david-mb"` and the emulator's ID. If the host isn't listed, say
   so and go on with [previews](#without-a-device).
2. Copy the APK to that host and install it with `adb install -r`.
3. Open the app with the `agent-device` command that `device_open` returned, and use it for every tap, text,
   screenshot and recording.
4. Sign in with a test account. If you have none, ask for it with `request_secret`.

## Take the pictures

- Show the screens the change affects, before and after, with the same content and in the same state.
- Take each in light and in dark. If only one theme matters, say why.
- Record a gesture, transition or animation as a short video.
- Look at every picture before you use it. Only test accounts and test rooms may be visible.

## Without a device

Render the affected previews with Paparazzi, as [Screenshot testing](../screenshot_testing.md) describes, and use
those pictures. Say in the pull request that the change was not tried in the running app. Leave the recorded files
out of the commit.

## Add them to the pull request

Refer to the files in the description's **Visual evidence** section, with a caption for each:

```markdown
| Before | After |
| --- | --- |
| ![Chat list before, light](./before-light.png) | ![Chat list after, light](./after-light.png) |
```

`gh` uploads the files and replaces the paths:

```sh
gh pr create --repo BierDav/element-x-android --base main --title "…" --body-file body.md \
  --attach ./before-light.png --attach ./after-light.png
```

`gh pr edit <number>` takes the same options for an open pull request. Run it in the folder with the pictures and
keep them out of the commit.
