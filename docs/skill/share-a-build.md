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
tools/fork/overdub.sh share
```

This is [`overdub share`](https://github.com/BierDav/overdub/blob/main/docs/tracks.md#share-a-checkout) in the version
that the app is built with. The last line is the link, such as `https://overdub.quickme.at/element-x-android/track/…`.
It takes about a minute, and up to three in a new checkout. Run it again after more changes: the link stays the same.

People see the title of the pull request, or else of your last commit. Without both, pass `--title "Camera in the
composer"`. The build leaves out R8 and lint, so it is larger and a little slower than Main. **Check nightly** in the
pull request still builds with both.

If this computer has no token yet, the command says how to get one. Never show a token in a chat or a log.

## Live code, only for `fork/`

A change to Kotlin under `fork/src/` appears in the running app within a second or so, without a build of the app:

```sh
tools/fork/overdub.sh share --live
```

It works with the last ten nightlies and with the last build of this checkout, and finds out which one the phone has.
If a change needs a build, it says so.

Post the `https://` link that it prints. It works while the command runs. The app asks once whether to trust the
computer, so also post the short code from the next line.

## Where the link goes

In your reply in the chat, and in the pull request under **Try it**. The job **Track** shows the build under the number
of the pull request, and ends it when the pull request is closed. If the pull request was there first, that happens with
the next push or edit.
