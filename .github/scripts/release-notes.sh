#!/usr/bin/env bash
# Prints Markdown release notes: the merged pull requests whose commits are in
# <previous_tag>..<head>. With an empty previous tag, every pull request up to <head>.
#
#   release-notes.sh <previous_tag|""> <head> <new_tag>
#
# Needs `gh` (authenticated) and GITHUB_REPOSITORY (owner/name).
set -euo pipefail
shopt -s inherit_errexit # a failed API call must fail the run, not drop PRs from the notes

previous_tag=$1
head=$2
new_tag=$3
repo=${GITHUB_REPOSITORY:?set GITHUB_REPOSITORY to owner/name}

range=$head
[[ -n $previous_tag ]] && range="$previous_tag..$head"

# Each commit maps to the pull request that merged it, whatever the merge method.
prs=$(
  for sha in $(git rev-list "$range"); do
    gh api "repos/$repo/commits/$sha/pulls" \
      --jq '.[] | select(.merged_at != null) | "\(.number)\t\(.title)"'
  done | sort -t $'\t' -k1,1n -u
)

echo "## What's changed"
echo
if [[ -n $prs ]]; then
  while IFS=$'\t' read -r number title; do
    echo "- $title (#$number)"
  done <<<"$prs"
else
  echo "No pull requests merged since ${previous_tag:-the start of the project}."
fi
echo
if [[ -n $previous_tag ]]; then
  echo "**Full changelog:** https://github.com/$repo/compare/$previous_tag...$new_tag"
else
  echo "**Full changelog:** https://github.com/$repo/commits/$new_tag"
fi
