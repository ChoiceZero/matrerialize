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

# A merged PR's merge commit (squash, merge or last rebased commit) is the commit that put it on
# the branch, so keep the PRs whose merge commit is in the range. (The commits/{sha}/pulls API
# can miss fresh squash commits for a long time.)
commits=$(git rev-list "$range")
prs=$(
  gh api --paginate "repos/$repo/pulls?state=closed&per_page=100" \
    --jq '.[] | select(.merged_at != null) | "\(.merge_commit_sha)\t\(.number)\t\(.title)"' |
    awk -F '\t' 'NR == FNR { in_range[$1] = 1; next } in_range[$1] { print $2 "\t" $3 }' \
      <(echo "$commits") - |
    sort -t $'\t' -k1,1n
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
