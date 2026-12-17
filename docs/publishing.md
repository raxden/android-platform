# Publishing

This page explains how the libraries are built, versioned and published to `https://maven.raxdenstudios.com`.
Back to the [root README](../README.md).

## Where the artifacts go

- The repository is a Cloudflare R2 bucket (`raxdenstudios-maven`) behind `maven.raxdenstudios.com`.
- The shared action `raxden/android-github-actions/publish_maven_r2@master` uploads the files.
- Maven Central is not used for new versions. Older versions stay there.
- A published version never changes. To fix a bug, publish a new version.

## Workflows

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | Pull request | Checkstyle, build, unit tests, and a dry run of the publication for changed modules and the BOM. |
| `ci_publish.yml` | Push to `master`, manual | Makes one release: bumps versions, publishes, pushes the bump commits and the BOM tag. |
| `ci_bump.yml` | Manual | Bumps module versions by hand. |
| `ci_reports.yml` | Push to `master`, manual | Creates coverage reports and sends them to Codecov. |
| `man_backfill_maven_r2.yml` | Manual | Copies old artifacts from Maven Central to R2. |

The shared actions are used directly from `raxden/android-github-actions` at `@master`.
Nothing is copied into this repository.
A change in the shared repository reaches this repository on the next run, with no review here.
To test such a change, point the `uses:` lines of a draft PR to a branch of the shared repository.
Switch back to `@master` before you merge.

## How a release works

A release happens for each merge to `master` that changes library modules.
Modules and the BOM are released together.

1. Checkstyle, build and unit tests run on the changed modules.
2. The `release` job bumps the changed modules and the BOM. The bump type comes from the PR title:
   - `[Major]` makes a major bump.
   - `[Feature]` makes a minor bump.
   - Anything else makes a patch bump.

   The case of the tag does not matter (`[feature]` works too). The whole word `major` or `minor` anywhere in the title also sets that bump (for example `[Fix] Minor: x`). `[Major]` is checked first, then `[Feature]`. The same rule is used by the `publishDryRun` job of `ci.yml`.
3. The signed artifacts are built in a staging repository and uploaded to R2. The BOM goes last. Then `maven-metadata.xml` is created again.
4. After a good upload, the bump commits and the BOM tag are pushed in one step. So `master` never has a version that was not published.
5. The event `update-platform-bom` is sent to `android-convention` with the new BOM version.

If a version already exists in the bucket, the release fails before it uploads anything.
If a run stopped half way (no `.pom` file uploaded yet), you can run it again.

## Run a release by hand

Open *Run workflow* on `ci_publish.yml`. These are the inputs:

| Input | Meaning |
|---|---|
| `modules` | JSON array of modules (for example `[":platform:featureflag"]`), `all`, or empty to detect them. |
| `module-bump` | `auto` (from the PR title), `none` (publish the current version), `patch`, `minor` or `major`. |
| `bom-bump` | Same values, for the BOM. |
| `bom-module` | BOM module path. The default is `:bom`. |
| `build-type` | `Release` (default) or `Debug`. |

Example: `modules=[":platform:featureflag"]`, `module-bump=none`, `bom-bump=minor`.
This publishes that module at its current version (if R2 does not have it yet) and a new minor BOM.

## Check a publication on your machine

```bash
./gradlew :bom:publishAllPublicationsToStagingRepository
```

The files are written to `build/staging-repo`. The same task exists for every module.

## Secrets and variables

The `ci_publish.yml` workflow needs these GitHub settings:

| Kind | Name | Used for |
|---|---|---|
| Secret | `CLOUDFLARE_R2_ACCESS_KEY_ID`, `CLOUDFLARE_R2_SECRET_ACCESS_KEY` | R2 API token with Object Read and Write on the bucket. |
| Variable | `CLOUDFLARE_R2_ACCOUNT_ID`, `CLOUDFLARE_R2_BUCKET` | R2 endpoint and bucket name. |
| Secret | `SIGNING_KEY`, `SIGNING_KEY_ID`, `SIGNING_PASSWORD` | GPG signing of the artifacts. |
| Secret | `SSH_PRIVATE_KEY` | Deploy key to push the bump commits and the tag. |
| Variable | `CI_GIT_USER_NAME`, `CI_GIT_USER_EMAIL` | Author of the bump commits. |
| Variable and secret | `CI_CONVENTION_REPOSITORY`, `CI_CONVENTION_PAT` | Send `update-platform-bom` to `android-convention`. |

## Backfill from Maven Central

This is temporary. Run `man_backfill_maven_r2.yml` with `dry-run` on to see what would be copied.
Run it again with `dry-run` off to copy the files.
It checks each file against the Central `.sha1`, never overwrites, and creates the metadata again.
Run it twice: the second run must upload 0 files.

## See also

- [Root README](../README.md)
- [`.github/workflows/README.md`](../.github/workflows/README.md)
