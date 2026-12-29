# Element X Android

Work in BierDav's Android fork. Its rules take precedence over upstream.
Branch from main and open PRs only in this fork. Minimize upstream edits
and claim every changed upstream file in [the patch ledger](.fork-kit.toml).
Read [the fork guide](docs/custom-fork.md) for sync and release changes.

- Use test accounts only. No real chat data in evidence or logs. Never
  log keys, passwords, secrets or user content. Preserve signing identities,
  application IDs and the nightly's fixed version code. Never hand-edit
  generated localisation.
- Before code changes read [the Android conventions](docs/skill/android.md).
  Apply the change to every relevant screen. Before visible changes read
  [the UI checklist](docs/skill/surfaces.md) and [app verification](docs/skill/test-element-x-app.md).
- Run module tests and `./gradlew ktlintCheck`. Run the fork tests for
  tooling or workflow changes. CI alone does not run unit tests.
  Before opening a PR follow [delivery and evidence](docs/skill/delivery.md).
  The owner tries app changes on their phone before merging: after a change,
  [share a build](docs/skill/share-a-build.md) and end your reply with its link.
