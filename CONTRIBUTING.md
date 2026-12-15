# Contributing

Thank you for considering a contribution to ManyFaces. Bug reports and focused pull requests are welcome. See the [README](./README.md) for features and usage.

## Development

The project requires Git, JDK 17, Android SDK Platform 35, and Build-Tools 35.0.0. Point `ANDROID_HOME` at the SDK or write `sdk.dir` into `local.properties`.

Build a debug APK:

```bash
./gradlew --no-daemon --no-configuration-cache assembleDebug
```

Install it on a connected Android 8.0+ device:

```bash
./gradlew --no-daemon --no-configuration-cache installDebug
```

Release builds read `keystore.properties` and a local keystore when present. Both are ignored by Git and must not be committed. Enable the repository hooks before making a commit:

```bash
git config core.hooksPath .githooks
```

Project layout:

- `src/tech/hawkon/manyfaces/`: notification listener, rule storage, alert playback, and permissions helpers
- `src/tech/hawkon/manyfaces/ui/`: Compose screens, theme, and reusable settings components
- `src/tech/hawkon/manyfaces/updates/`: release checks, APK downloads, verification, and installer handoff
- `res/`: notification layouts, values, and XML resources
- `docs/`: logo and interface reference screenshots

## Validation

Run the same checks as the [Checks workflow](./.github/workflows/checks.yml) before opening a pull request:

```bash
./gradlew --no-daemon --no-configuration-cache testDebugUnitTest lintDebug assembleDebug
git diff --check
```

The Gradle task checks the debug build and Android lint; the unit-test task currently has no test sources. Documentation-only changes may skip the Gradle checks, but must still run `git diff --check` and state that the code checks were skipped in the pull request. Changes to notification, permission, update, or UI behavior also need verification on an Android 15 emulator and, when possible, a HyperOS device; include the device model, Android version, and result in the pull request.

## Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/) for every commit message and pull request title:

```text
type(scope): summary
```

- **English is required** for the entire title, including the scope and summary.
- **A scope is required**. Start it with a lowercase English letter and use only lowercase English letters, digits, and hyphens.
- **The entire commit message must be a single title line**. Do not add a body, footers, trailers, or a second `-m` argument.
- **The complete title must be 72 characters or fewer**, including the type, scope, spaces, and punctuation.
- Keep the type and scope lowercase. Start the summary with a lowercase imperative verb, such as `add`, `fix`, `remove`, `update`, or `document`.
- Proper names and technical identifiers in the summary may retain their original capitalization, such as `Android`, `GitHub`, `SDK`, and `JAVA_HOME`.
- Do not end the title with a period or whitespace, and do not use emoji.
- Keep each commit focused on one logical change. Describe the actual change; avoid vague summaries such as `update code` or `fix bug`.
- For an incompatible change, put `!` after the scope and before the colon: `type(scope)!: summary`.
- Put context, issue references, validation details, and migration notes in the pull request description.
- Apply the same rules to pull request titles and final squash-merge commit messages. When squash-merging, keep only the title and remove any automatically generated body or trailers.

Use one of these types:

| Type | Use for |
| --- | --- |
| `feat` | New user-visible functionality |
| `fix` | Bug, regression, or compatibility fixes |
| `refactor` | Code restructuring without behavior changes |
| `ui` | Visual styling or interaction adjustments |
| `perf` | Performance improvements |
| `docs` | Documentation changes |
| `test` | Test additions or updates |
| `build` | Build configuration, dependencies, tooling, or packaging |
| `ci` | CI workflows and automation |
| `chore` | Maintenance that fits no other type |
| `revert` | Reverting an earlier commit |

Use `feat` for new functionality and `fix` for defects, including changes to the UI. Use `ui` for other visual or interaction adjustments.

Preferred scopes:

| Scope | Area |
| --- | --- |
| `android` | Notification listener, rule storage, alert playback, and permissions |
| `ui` | Compose screens, theme, and interaction details |
| `updates` | Release checks, update downloads, and installation |
| `build` | Build configuration, dependencies, tooling, and packaging |
| `ci` | CI workflows and automation |
| `docs` | README files and project documentation |
| `repo` | Repository-level configuration and contribution guidelines |

Prefer the scopes listed above. Use another concise scope only for a distinct area not covered by them, and keep it consistent. Tests should normally use the scope of the code they cover.

Examples:

```text
feat(android): add per-rule alias notifications
fix(updates): verify downloaded apk signature
test(android): cover source name cleanup
ui(ui): adjust settings row spacing
docs(repo): document the release checklist
feat(android)!: change the rule storage format
```

## Pull requests

- Keep each pull request focused on one problem and target the `main` branch.
- Explain the problem, the resulting behavior, and any compatibility impact. Link related issues.
- Add or update tests when behavior changes, and list the commands you ran.
- Attach a screenshot or short recording for visible interface changes.
- Update both README files when setup, behavior, or supported platforms change.
- Do not include `local.properties`, `keystore.properties`, `keystore/`, `*.jks`, `*.keystore`, generated APKs (`dist/`, `build/`), logs, CI secrets, or private device configuration exports.
- Identify new dependencies and third-party code clearly, and confirm their licenses are compatible with the project.
- Report security-sensitive issues privately to the maintainer or through GitHub private vulnerability reporting instead of publishing exploit details.

## License

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](./LICENSE).
