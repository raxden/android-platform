# Contributing

This page explains how to add or change a plugin, a version or a rule in this repo.

## Repo layout

```
android-convention/
├── convention/                    # plugin module
│   ├── build.gradle.kts           # plugin classpath
│   └── src/main/kotlin/
│       ├── *.gradle.kts           # convention plugins
│       ├── extension/             # helpers
│       ├── model/Versions.kt      # catalog keys
│       └── task/                  # sync and check tasks
├── config/detekt/detekt.yml       # detekt rules
├── gradle/libraries.versions.toml # version catalog
├── docs/                          # documentation
└── settings.gradle.kts
```

## Add a plugin

1. Create `convention/src/main/kotlin/<name>.gradle.kts`. The file name is the plugin id.
2. Keep one job per plugin. Apply a parent plugin with `id("<parent>")` instead of copying code.
3. If the plugin needs an external Gradle plugin, add it to `[libraries]` as `<name>-gradlePlugin`. Then add it in `convention/build.gradle.kts` with `implementation`.
4. Add an alias at the end of `[plugins]` in the catalog.
5. Add a section to the docs and update the plugin table in the [README](../README.md).

Keep one-off logic in the module that needs it.

## Change a plugin

- Keep changes backwards compatible when you can. All consumer repos get the change at their next sync.
- Read versions from the catalog. Do not write version numbers in the plugins.
- Update the matching page in `docs/`.

## Add or change a version

1. Edit `gradle/libraries.versions.toml`. Keep the section order and the comments.
2. Use a BOM when one exists.
3. Do not edit the BOM versions by hand if you can wait. The update workflow sets them.

## Change a detekt rule

Edit `config/detekt/detekt.yml`. See [Static analysis](static-analysis.md).

## Check your change

Build a consumer repo against your branch before you merge. Copy your `convention/` folder into its `build-logic/` and run a build. Remember that consumers sync from `master`.

## Documentation rules

- Write short sentences in simple English.
- One page for one topic. Keep pages under about 150 lines.
- Every page has a "See also" list and a link to the README.
- The README is copied to every consumer repo, so it uses full GitHub links to the docs.

## See also

- [Syncing](syncing.md)
- [Version catalog](version-catalog.md)
- [Project plugin](plugin-project.md)

Back to the [README](../README.md).
