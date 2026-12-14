# Versioning and release names

These rules are strict. A tag that breaks them is not a valid cl0udly release.

## Format

```
vMAJOR.MINOR.PATCH[-STAGE.N]
```

- Starts with a lowercase `v`: `v0.0.3-rc-2`.
- Numbers have no leading zeros.
- Only lowercase ASCII, digits and hyphens. No spaces.
- `STAGE` is one of `alpha`, `beta`, `rc`.
- `N` starts at `1` and only grows.
- A stable release has no suffix: `v0.0.3`.

Valid: `v0.0.3-alpha-1`, `v0.0.3-beta-2`, `v0.0.3-rc-2`, `v0.0.3`.

Invalid: `0.0.3-rc-2`, `v0.0.3rc2`, `v0.0.3-RC-2`, `v0.0.3-rc-2-final`, `v0.0.3-rc2`, `v0.0.3-rc-02`.

## Order

```
alpha.1 < alpha.2 < beta.1 < beta.2 < rc.1 < rc.2 < stable
```

- Never reuse a tag.
- Never go backwards inside one series.
- A stable tag closes the series. The next change starts a new `PATCH`.
- Before `1.0.0`, `PATCH` is the normal release increment. `MINOR` is for an intentional milestone or a breaking change. `1.0.0` is the first stable contract.
- From `1.0.0`, normal SemVer applies: `MAJOR` for breaking changes, `MINOR` for features, `PATCH` for fixes.

## One prerelease, one direction

One prerelease contains exactly **one direction**: either fixes **or** one coherent improvement. It must not be a mix.

Allowed directions:

1. **Fix** — one defect or one class of related defects, plus their regressions. No new feature.
2. **Improvement** — one capability or one coherent area, for example "grouped settings" or "`.env` editor". It may include the tests, translations and documentation needed for that area.
3. **Stabilization** — an `rc` contains only fixes to the candidate. It adds no new features, screens, settings or behavior.

Forbidden in a single prerelease:

- a fix plus a feature;
- two unrelated features;
- a feature plus an unrelated refactor;
- a dependency bump plus UI polish;
- "small extras" that belong to another direction.

Allowed companions for any direction: tests, Russian translations, release notes, the version bump and the build/CI fix required by that same direction.

If two directions are ready, publish two prereleases in order. A release candidate may only fix the candidate; a new feature after `rc` starts a new series or waits for the next `PATCH`.

## Immutability

- A **published** tag and its assets are immutable. Never move or delete them.
- A tag whose Release run failed **before publishing any asset** may be moved once to the fix commit on `main`, after the separate `Tests` run is green. Document the move in the release notes.
- If any asset was published, the fix gets the next `N` (`rc-3`, not a rewritten `rc-2`).

## Release notes and titles

- Release notes file: `docs/releases/<tag>.md`, for example `docs/releases/v0.0.3-rc-2.md`.
- Heading and title: `<version> <stage>-<N> — <direction>`, for example `0.0.3 rc-2 — grouped settings`.
- The notes list only the changes in that one direction. If an unrelated change appears, it moves out.
- Do not use `final`, `latest`, `stable`, `hotfix`, dates or build numbers in a tag. Stable is the tag without a stage suffix.
- `versionName` is the tag without `v`. `versionCode` comes from the GitHub Actions run number.
- APK names come from the release workflow: `cl0udly-mobile-<tag>.apk` and `cl0udly-mobile-<tag>-armv7.apk.zip`.
- Older notes (before rc-7) predate the heading rule and some tags predate the notes file itself; published notes are kept as they are — do not rewrite history to match this format.

## Release checklist

1. State the one direction of this prerelease in one sentence.
2. Check `git diff --name-only <previous-tag>..HEAD`. If the changes belong to more than one direction, split them.
3. Run the unit tests and `git diff --check`.
4. Confirm the separate `Tests` workflow is green on the exact `main` commit.
5. Bump the default `versionName` fallback in `app/build.gradle.kts` and regenerate the README badges (`tools/badges/gen.py`). `versionCode` comes from the GitHub Actions run number — do not bump it manually.
6. Write `docs/releases/<tag>.md` with only that direction.
7. Push `main`, then push the tag.
8. Watch the `Release` workflow. Do not announce the version until the APK and armv7 assets exist.
9. If it failed before publishing, follow the immutability rule above; otherwise use the next `N`.
