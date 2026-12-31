#!/usr/bin/env bash
# Writes the Kotlin version of the version catalog to the `version` output.
# It fails when there is none: an empty version would give a cache key that never changes.
#
# Env:
#   GITHUB_OUTPUT (set by the runner)

set -euo pipefail

catalog="gradle/libraries.versions.toml"
version="$(sed -n 's/^kotlin *= *"\([0-9A-Za-z._-]*\)".*$/\1/p' "$catalog")"

if [[ -z "$version" ]]; then
  echo "::error::No kotlin version in $catalog"
  exit 1
fi
echo "version=$version" >> "$GITHUB_OUTPUT"
