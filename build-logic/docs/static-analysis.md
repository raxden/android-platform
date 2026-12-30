# Static analysis

This page covers detekt, the code checker used in all repos. `android-project-conventions` sets it up. The rules are in `config/detekt/detekt.yml`.

## How it works

The root plugin applies `dev.detekt` (detekt 2) in the root project and in every subproject. It sets:

- `config`: the file `config/detekt/detekt.yml` in the host repo.
- `parallel = true`.
- `ignoredBuildTypes = ["release"]`: no detekt tasks for release.
- `basePath`: the root project folder, for short paths in reports.

Each subproject also gets two extra rule sets (`detektPlugins`):

- `detekt-formatting`: ktlint rules wrapped for detekt.
- `detekt-compose`: [Compose Rules](https://mrmans0n.github.io/compose-rules/detekt/).

Both come from the version catalog.

## Run it

```sh
./gradlew detekt               # check the code
./gradlew detekt --auto-correct # fix what can be fixed
./gradlew detektBaseline       # save current issues as a baseline
```

## Kotlin Multiplatform modules

In a KMP module, the plain `detekt` task finds no files by default. It passes without checking anything. `kmp-library-conventions` fixes this: `detekt` and `detektBaseline` read all the source sets of the module, for example `commonMain`, `androidMain`, `iosMain`, `commonTest` and `androidHostTest`. Source sets that you add later are included. Generated code in `build/` is not.

Some rules do not run on tests. The `excludes` lists in the rule file have the Android and the KMP test folders. If you add a target with a new test folder, add the folder there.

## The rule file

`config/detekt/detekt.yml` has the usual detekt sections, plus `ktlint` and `Compose`.

Some project choices:

- Maximum line length is 120.
- `LongMethod` allows 80 lines.
- `LongParameterList` allows 8 function parameters and 12 constructor parameters.
- Compose rules are on. The `Material2` rule is off.
- `CompositionLocalAllowlist` allows `LocalSharedTransitionScope`, `LocalAnimatedVisibilityScope` and `LocalIs24HourFormat`.

## Change a rule

Edit `config/detekt/detekt.yml` in this repo and merge to `master`. Consumers get the change when they run `downloadCheckStyles`. See [Syncing](syncing.md).

Do not edit the file in a consumer repo. The next sync overwrites it.

## See also

- [Project plugin](plugin-project.md)
- [Syncing](syncing.md)
- [Contributing](contributing.md)

Back to the [README](../README.md).
