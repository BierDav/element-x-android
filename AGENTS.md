# AGENTS.md — Element X Android

> **Repo:** `element-hq/element-x-android` — Android Matrix client (Compose UI + `matrix-rust-sdk`).

---

## This fork

This is `BierDav/element-x-android`, the owner's fork of Element X. This section is about the fork and wins
wherever the rest of the file, which is upstream's, says something else. [docs/custom-fork.md](docs/custom-fork.md)
explains releases, updates and the sync with upstream.

The owner's priorities, in this order:

1. **Quality.** What works on one screen works on every screen that offers it.
2. **A fast loop.** The owner tries a change on their phone before it is merged.
3. **Few moving parts.** A change is made in one place, and the difference to upstream stays small.

### The ways to hurt yourself

1. **Real chats.** This repository is public. Screenshots, recordings, logs and test data come from a test
   account, never from the owner's.
2. **Upstream.** Branch from `main` and open pull requests in `BierDav/element-x-android` (`gh --repo`), never in
   `element-hq/element-x-android`.
3. **Signing keys and application IDs.** Changing one means the installed app can't be updated any more.
4. **Upstream's files.** Changes from upstream are merged into `main` all the time. Prefer a new file to a change in theirs, and
   claim every upstream file you change under a `[[patch]]` in `.fork-kit.toml`.

### Hit every surface

Before calling UI work done, walk this list:

- **Themes and sizes.** Light and dark, a large font, a long name or text.
- **Back.** The button, the gesture from both edges, and a cancelled gesture.
- **Rooms.** Direct chats, groups, spaces, bridged and archived chats, encrypted or not.
- **States.** Loading, empty, offline, failed.
- **TalkBack.** Every control has a label, and focus goes where a person expects it.
- **Text.** English and German, in the module's `values/temporary.xml` and `values-de/temporary.xml`.

### Verifying

- A pull request's CI builds the nightly and runs no unit tests. Run the tests of the modules you changed
  (`./gradlew :features:foo:impl:testDebugUnitTest`) and `./gradlew ktlintCheck`, and
  `python3 -B -m unittest discover -s tools/fork/tests` after a change to `tools/fork` or the fork's workflows.
- Upstream's screenshot recording is turned off here, so the `Record-Screenshots` label does nothing. Don't
  commit recorded screenshots.

### Finishing a change

- **Pull requests** follow the [template](.github/pull_request_template.md). Write the description yourself. A
  visible change shows pictures or a recording; otherwise write `No visible change:` and why. The
  **Visual evidence** check fails without either.
- **A link to try it.** After a code change, end your reply with a link that opens that version in the app on the
  owner's phone, and put it in the pull request under **Try it**. The installed app can't open such a link yet.
  Until it can, say in one line that there is none.

### Skills

Step-by-step guides for one kind of task live in `docs/skills/`. Read the one that fits before you start:

- [test-element-x-app](docs/skills/test-element-x-app.md): try a visible change in the running app, and add the
  pictures to the pull request.

---

## Strong Conventions

PRs must meet these rules.

### Code Style

- Style enforced by **Editor config** (`.editorconfig`).
- Set "Hard wrap at" to 160 chars in Android Studio.

### PII & Logging

- We use **Timber** for logging. Never use `android.util.Log`.
- **Never log secrets, passwords, keys, or user content** (e.g. message bodies).
- Matrix IDs (User IDs, Room IDs, Event IDs) are safe to log.

### Strings & Localisation

- Default localisation: `en` (en-GB strings), shared with Element X iOS via [Localazy](https://localazy.com/p/element).
- **Never edit `localazy.xml`** — it is auto-generated and overwritten.
- New English strings go in **`temporary.xml`**. The core team imports these to Localazy.
- **Key naming**:
  - Cross-screen verbs: `action_` (e.g., `action_copy`).
  - Common nouns/other: `common_` (e.g., `common_error`).
  - Accessibility: `a11y_`.
  - Screen-specific: `screen_<name>_<key>` (e.g., `screen_onboarding_welcome_title`).
  - Errors: `error_` prefix.
  - Platform-specific: `_ios` or `_android` suffix.
  - Placeholders: Use numbered form `%1$s`, `%2$d`.

### Previews

- Create previews for **all main states** of a Composable.
- Use `@PreviewsDayNight` for consistency.
- Use `PreviewParameterProvider` (e.g., `FooStatePreviewParam`) to provide states. Always add new states to existing providers at the end of the sequence.
- Wrap previews in `ElementPreview { ... }`.
- When writing tests, never try to record the screenshots, the CI will do it.

---

## Pull Request Guidelines

- Sentence-style titles (no conventional commits).
- Exactly one `pr-` label (see `.github/release.yml`).
- Title = changelog entry — descriptive, no "Fixes #…".
- Leave description template for the developer. Redirect them to the [contributing etiquette](CONTRIBUTING.md#etiquette).
- Screenshots/videos for visual changes.
- 500 additions max into production code. Test code can be larger — split large changes.
- Commits need a title and description; no tiny or massive commits.
- No history rewrites.
- When creating a pull request and if changes contain new or update(s) of the Composable Previews, add the label "Record-Screenshots" to the PR so that the CI will record the screenshots.

---

## Project Structure

### Build System

Common Gradle tasks:
- Build: `./gradlew assembleDebug`
- Unit Tests: `./gradlew test`
- Lint: `./gradlew lint`
- Format: `./gradlew ktlintFormat`
- Update Docs TOC: `./gradlew generateDocsToc`

### Gradle Modules

Features follow a 3-module structure:
- `features/foo/api`: Public interfaces and data classes.
- `features/foo/impl`: Internal implementation, Presenter, and View.
- `features/foo/test`: Test fakes and utilities.

---

## Architecture: Appyx + Molecule

We use [Appyx](https://bumble-tech.github.io/appyx/) for navigation and [Molecule](https://github.com/cashapp/molecule) for Presenters.

### Files Per Screen (`Foo`)

| File | Purpose |
| :--- | :--- |
| `FooNode.kt` | Appyx Node: Handles navigation and wires the Presenter to the View. |
| `FooPresenter.kt` | A `@Composable` function that produces `FooState` from `FooEvent`s. |
| `FooView.kt` | Stateless Composable rendering the UI from `FooState`. |
| `FooState.kt` | Data class representing the immutable UI state. |
| `FooEvent.kt` | Sealed interface for UI actions sent to the Presenter. |
| `FooStatePreviewParam.kt` | Provides sample states for Previews and Screenshot tests. |
| `FooPresenterTest.kt` | Unit tests for the Presenter logic using Turbine. |

---

## Dependency Injection (Metro)

- We use [Metro](https://zacsweers.github.io/metro/) for DI.
- Inject via constructor parameters using `@Inject`.
- Use `@AssistedInject` and `@AssistedFactory` for components requiring runtime arguments (like Navigators or IDs).
- Use `@ContributesBinding(AppScope::class)` for singleton-like services.
- Use `@ContributesNode(RoomScope::class)` for Appyx Nodes.

---

## Compound Design System

Always prefer Compound components and tokens from `libraries/compound/` module.

- **Colours**: `ElementTheme.colors.textPrimary`, `ElementTheme.colors.bgCanvasDefault`.
- **Typography**: `ElementTheme.typography.fontBodyMdRegular`.
- **Icons**: Use `CompoundIcons.IconName()` (e.g., `CompoundIcons.UserProfileSolid()`).

---

## The Rust SDK Layer

We wrap the `matrix-rust-sdk` to isolate the UI from the underlying SDK.
- Naming: SDK `Room` → `JoinedRoom` or `RoomInfo`.
- Type Mapping: Map Rust SDK types to Kotlin data classes in the `api` module to avoid leaking `MatrixRustSDK` into the UI.
- Always follow Kotlin naming conventions (e.g., `userId` instead of `userID`).
