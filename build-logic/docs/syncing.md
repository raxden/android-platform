# Syncing

This page explains how a consumer repo gets updates from android-convention. The repo does not use a Git submodule or a published plugin. It downloads a copy of the `master` branch.

## The tasks

`android-project-conventions` adds three tasks to the root project. They are in the `dependencies` group.

| Task | What it does |
|------|--------------|
| `downloadGradleDependencies` | Replaces `build-logic/` with the latest `master`. Also updates the version catalog. |
| `downloadCheckStyles` | Replaces the folders in the host `config/` with the ones from this repo's `config/` (detekt). |
| `downloadDependencies` | Runs the two tasks above. |

```sh
./gradlew downloadDependencies
```

Both tasks download `https://github.com/raxden/android-convention/archive/refs/heads/master.zip`.

## downloadGradleDependencies

1. Downloads the zip.
2. Deletes `build-logic/` and unpacks the zip into it. It skips `.github/` and `config/`.
3. Copies `build-logic/gradle/libraries.versions.toml` to the host `gradle/libraries.versions.toml`. It overwrites the host file.
4. Deletes `build-logic/gradle` and `build-logic/gradle.properties`.

So everything in `build-logic/` comes from this repo, including `README.md` and `docs/`. Do not edit those files in a consumer repo.

## downloadCheckStyles

1. Downloads the zip into `.checkstyles_tmp/`.
2. For each folder in its `config/`, it deletes the host folder with the same name and moves the new one in.
3. Deletes the temporary folder.

Other folders in the host `config/` stay as they are.

## Suggested flow

1. Run `./gradlew downloadDependencies` on a new branch.
2. Check the diff of `build-logic/`, `config/` and `gradle/libraries.versions.toml`.
3. Build the project and open a pull request.

The task `downloadGithubActions` does not exist any more. Workflows use the shared actions directly from the `raxden/android-github-actions` repo.

## Notes

- The sync always reads `master`. Merge your change here before you sync.
- If a consumer repo needs a local change in the catalog, it is lost on the next sync. Put the change in this repo instead.

## See also

- [Getting started](getting-started.md)
- [Version catalog](version-catalog.md)
- [Static analysis](static-analysis.md)
- [Contributing](contributing.md)

Back to the [README](../README.md).
