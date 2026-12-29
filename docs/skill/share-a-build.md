# Share a build

Gives the owner a link that opens your version in the app on their phone, with their account and their data. They
try it before the merge and go back to Main from the bar at the top. Your computer builds and uploads it, so the
link works as soon as you have it.

## Before you start

- **Rebase onto `main`.** The app refuses a build with an older Matrix SDK or fewer migrations than the phone has
  already seen, because it could not read the data.
- **A migration is one-way.** After a build with a new `*.sqm` file, a new `AppMigration` or a newer Matrix SDK, the
  phone can only return to Main once Main has it as well. The app says so before the switch. Say it in your reply too.
- **Only code you would run yourself.** The build reads the owner's real chats.

## A build for any change

```sh
tools/fork/share.sh "Camera in the composer"
```

The last line is the link, such as `https://overdub.quickme.at/element-x-android/track/…`. It takes about 90 seconds,
and up to three minutes in a new checkout. Run it again after more changes: the link stays the same.

The build leaves out R8 and lint, so it is larger and a little slower than Main. **Check nightly** in the pull
request still builds with both.

If there is no token, this computer is not paired yet. On a computer that has the setup token, run this once and put
the output into `~/.config/overdub/tokens/overdub.quickme.at/element-x-android` on the new one, readable only for you
(`chmod 600`). Never show the token in a chat or a log.

```sh
OVERDUB_TOKEN=$(cat <file with the setup token>) \
  tools/fork/overdub.sh track token <new computer> --server https://overdub.quickme.at/element-x-android
```

## Live code, only for `fork/`

A change to Kotlin under `fork/src/` appears in the running app within a second or so, without a build of the app:

```sh
tools/fork/share.sh --live
```

It compares your code with the nightly on the phone, or with the last build of this checkout. If the checkout has a
build and the phone has a nightly, it names the release: run it again with `--live --release <number>`.

Post the `https://` link that it prints. It works while the command runs. The app asks once whether to trust the
computer, so also post the short code from the next line.

## Where the link goes

In your reply in the chat, and in the pull request under **Try it**. The job **Track** shows the build under the number
of the pull request, and ends it when the pull request is closed. If the pull request was there first, that happens with
the next push or edit.
