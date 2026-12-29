# Fork delivery

### Verifying

- A pull request's CI builds the nightly and runs no unit tests. Run the tests of the modules you changed
  (`./gradlew :features:foo:impl:testDebugUnitTest`) and `./gradlew ktlintCheck`, and
  `python3 -B -m unittest discover -s tools/fork/tests` after a change to `tools/fork` or the fork's workflows.
- Upstream's screenshot recording is turned off here, so the `Record-Screenshots` label does nothing. Don't
  commit recorded screenshots.

### Finishing a change

- **Pull requests** follow the [template](../../.github/pull_request_template.md). Write the description yourself. A
  visible change shows pictures or a recording; otherwise write `No visible change:` and why. The
  **Visual evidence** check fails without either.
- **A link to try it.** After a code change, end your reply with a link that opens that version in the app on the
  owner's phone, and put it in the pull request under **Try it**. `tools/fork/share.sh "What changes"` builds,
  uploads and prints it. Read [share a build](share-a-build.md) first: some changes are one-way for the data on the
  phone.

## Pull Request Guidelines

- Sentence-style titles (no conventional commits).
- Exactly one `pr-` label (see `.github/release.yml`).
- Title = changelog entry — descriptive, no "Fixes #…".
- Follow the fork template above and write the description yourself.
- Screenshots/videos for visual changes.
- 500 additions max into production code. Test code can be larger — split large changes.
- Commits need a title and description; no tiny or massive commits.
- No history rewrites.
- When creating a pull request and if changes contain new or update(s) of the Composable Previews, add the label "Record-Screenshots" to the PR so that the CI will record the screenshots.

---
