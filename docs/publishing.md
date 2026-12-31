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
| `ci.yml` | Pull request | Checkstyle, build, unit tests, iOS compile, and a dry run of the publication for changed modules and the BOM. |
| `ci_publish.yml` | Push to `master`, manual | Makes one release: bumps versions, publishes, pushes the bump commits and the BOM tag. |
| `ci_bump.yml` | Manual | Bumps module versions by hand. |
| `ci_reports.yml` | Push to `master`, manual | Runs unit tests and creates coverage reports in one job, then sends them to Codecov. |

The shared actions are used directly from `raxden/android-github-actions` at `@master`.
Nothing is copied into this repository.
A change in the shared repository reaches this repository on the next run, with no review here.
To test such a change, point the `uses:` lines of a draft PR to a branch of the shared repository.
Switch back to `@master` before you merge.

## Pull request checks

`ci.yml` has these jobs:

- `checkstyle`: runs Detekt.
- `verify`: assembles the debug build and runs the unit tests in one Gradle call.
- `compileIos`: compiles the iOS code of the Kotlin Multiplatform (KMP) modules.
- `publishDryRun`: bumps versions locally from the PR title, builds and signs the artifacts, and checks them against the public repository. It fails if a version is already published. It also fails if a KMP module has no iOS artifacts.
- `status`: one final check that depends on the others. Its name is `Status`, and it is the required check.

## Kotlin Multiplatform modules

A KMP module has the targets `android`, `iosArm64` and `iosSimulatorArm64`. It has a `src/commonMain` folder.

### iOS compile

The unit tests only build the Android and common code. The `compileIos` job runs `compileKotlinIosArm64` and `compileKotlinIosSimulatorArm64` on Linux. Gradle runs them only in the modules that have these tasks. It is a separate job, so it runs at the same time as `verify` and does not use its 20 minutes.

### Kotlin/Native cache

The Kotlin/Native compiler is in `~/.konan` and is more than 1 GB. The local action `.github/local-actions/konan-cache` caches it, with one entry for each Kotlin version. Only `ci_reports.yml` saves this cache. Other jobs only restore it. After a new Kotlin version, the jobs download the compiler until `master` saves the new cache.

### Published artifacts

Each KMP module publishes four artifacts. For `core` they are `platform-core`, `platform-core-android`, `platform-core-iosarm64` and `platform-core-iossimulatorarm64`.

If a machine cannot build iOS, Gradle still ends without error and publishes `platform-core` without iOS. A published version never changes. The script `.github/scripts/check_kmp_publication.sh` stops this. It checks the local staging folder, and fails if:

- an iOS artifact has no `.pom`, `.module` or `.klib` file, or
- the `.module` file of the main artifact does not list an iOS target.

The artifact name must be `platform-` and the folder name of the module.

Both the pull request dry run and the release run this check. They pass the script in the `staging-check` input of `publish_maven_r2`. The action runs it after the build and before the upload. If the check fails, nothing is uploaded. If you move or rename the script, change the input in `ci.yml` and in `ci_publish.yml`.

To run the check on your machine, publish to the staging folder first. Then run:

```bash
MODULES='[":platform:core"]' bash .github/scripts/check_kmp_publication.sh
```

## How a release works

A release happens for each merge to `master` that changes library modules.
Modules and the BOM are released together.

1. Checkstyle and unit tests run at the same time on the changed modules. The release job waits for both.
2. The `release` job bumps the changed modules and the BOM. The bump type comes from the PR title:
   - `[Major]` makes a major bump.
   - `[Feature]` makes a minor bump.
   - Anything else makes a patch bump.
3. The signed artifacts are built in a staging repository and uploaded to R2. The BOM goes last. Then `maven-metadata.xml` is created again.
4. After a good upload, the bump commits and the BOM tag are pushed in one step. So `master` never has a version that was not published.
5. The event `update-platform-bom` is sent to `android-convention` with the new BOM version.

If a version already exists in the bucket, the release fails before it uploads anything.
If a run stopped half way (no `.pom` file uploaded yet), you can run it again.

## Dependencies between libraries

The published `.pom` and `.module` files list the other `platform-*` libraries that a library needs. For example, `platform-engagement` needs `platform-device`, and `platform-device` needs `platform-ui`.

Old versions have a problem: their published files also contain excludes, so an app does not get the `platform-*` libraries that come through another library. For example, an app that adds an old `platform-engagement` does not get `platform-ui`, and must add it too. A published version never changes, so each library has the correct files only from its first release after this fix.

The root `build.gradle.kts` stops the build from using published `platform-*` artifacts instead of the local modules. It replaces them with a dependency substitution. Do not use `exclude` for this. Gradle also publishes the excludes, and apps would lose the libraries that come through another library.

## Run a release by hand

Open *Run workflow* on `ci_publish.yml`. These are the inputs:

| Input | Meaning |
|---|---|
| `modules` | JSON array of modules (for example `[":platform:featureflag"]`), `all`, or empty to detect them. |
| `module-bump` | `auto` (from the PR title), `none` (publish the current version), `patch`, `minor` or `major`. |
| `bom-bump` | Same values, for the BOM. |
| `bom-module` | BOM module path. The default is `:bom`. |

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

## See also

- [Root README](../README.md)
- [`.github/workflows/README.md`](../.github/workflows/README.md)
