#!/usr/bin/env bash
# Works out the next version from the repo's git tags.
#
#   next-version.sh release      -> 0.0.1, 0.0.2, ...        (tag v0.0.2)
#   next-version.sh prerelease   -> 0.0.2-beta 1, -beta 2... (tag v0.0.2-beta.1)
#
# A stable release bumps the patch number of the latest stable tag (0.0.1 if there is none).
# A pre-release previews the next stable version, so it uses that same number plus a beta
# counter that restarts at 1 after each stable release.
#
# Prints key=value lines (append them to $GITHUB_OUTPUT in a workflow):
#   version       0.0.2 or 0.0.2-beta 1 (the app's versionName and the release title)
#   tag           v0.0.2 or v0.0.2-beta.1
#   version_code  Android versionCode; grows with every release and pre-release
#   previous_tag  the tag whose changes this one lists: the latest stable tag for a release,
#                 the latest pre-release tag for a pre-release; empty if there is none
set -euo pipefail

channel=${1:?usage: next-version.sh release|prerelease}

stable_tags=$(git tag --list 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V || true)
beta_tags=$(git tag --list 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+-beta\.[0-9]+$' | sort -V || true)

latest_stable=$(tail -n 1 <<<"$stable_tags")
latest_beta=$(tail -n 1 <<<"$beta_tags")

if [[ -n $latest_stable ]]; then
  IFS=. read -r major minor patch <<<"${latest_stable#v}"
  patch=$((patch + 1))
else
  major=0 minor=0 patch=1
fi
base="$major.$minor.$patch"

case $channel in
  release)
    version=$base
    tag="v$base"
    beta=999
    previous_tag=$latest_stable
    ;;
  prerelease)
    last=$(grep -E "^v${base//./\\.}-beta\.[0-9]+$" <<<"$beta_tags" | tail -n 1 || true)
    beta=$((${last##*.} + 1))
    version="$base-beta $beta"
    tag="v$base-beta.$beta"
    previous_tag=$latest_beta
    ;;
  *)
    echo "unknown channel: $channel" >&2
    exit 1
    ;;
esac

# major.minor.patch-beta N -> MMmmmpppbbb style code: betas sort before their stable release.
if ((major > 20 || minor > 99 || patch > 999 || beta > 999)); then
  echo "version $version does not fit the versionCode scheme" >&2
  exit 1
fi
version_code=$((major * 100000000 + minor * 1000000 + patch * 1000 + beta))

if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
  echo "tag $tag already exists" >&2
  exit 1
fi

echo "version=$version"
echo "tag=$tag"
echo "version_code=$version_code"
echo "previous_tag=$previous_tag"
