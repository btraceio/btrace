#!/usr/bin/env bash
# Open a pull request for the uncommitted changes in a checkout. Used by the release workflow for
# changes it must not push to a protected branch: the documented version and the snapshot bump on main, and the
# //DEPS pin in btraceio/agent-plugins.
#
# Usage: release-pr.sh <owner/repo> <base> <branch> <title> <body-file>
#
# Run it inside a checkout of <owner/repo> at <base> whose `origin` accepts a push, with GH_TOKEN
# set. It commits the modified tracked files to <branch>, pushes that branch and opens the pull
# request through the REST API. It never pushes to <base> and never force-pushes, and it is safe to
# run twice: no changes means nothing to do, an existing <branch> is not pushed over, and a pull
# request that already exists for <branch> (open, closed or merged) is not opened again.

set -euo pipefail

if [[ $# -ne 5 ]]; then
  echo "usage: release-pr.sh <owner/repo> <base> <branch> <title> <body-file>" >&2
  exit 2
fi
REPO="$1"
BASE="$2"
BRANCH="$3"
TITLE="$4"
BODY_FILE="$5"

if [[ "${BRANCH}" == "${BASE}" ]]; then
  echo "release-pr: refusing to use the base branch '${BASE}' as the pull request branch" >&2
  exit 2
fi

if git diff --quiet; then
  echo "release-pr: no changes in $(pwd); nothing to propose for ${REPO}"
  exit 0
fi

if git ls-remote --exit-code --heads origin "${BRANCH}" >/dev/null; then
  echo "release-pr: ${BRANCH} already exists in ${REPO}; not pushing over it"
else
  git checkout -q -b "${BRANCH}"
  git -c user.name="github-actions[bot]" \
    -c user.email="github-actions[bot]@users.noreply.github.com" \
    commit -q -a -m "${TITLE}"
  git push -q origin "HEAD:refs/heads/${BRANCH}"
  echo "release-pr: pushed ${BRANCH} to ${REPO}"
fi

URL=$(gh api "repos/${REPO}/pulls?head=${REPO%%/*}:${BRANCH}&base=${BASE}&state=all" \
  --jq '.[0].html_url // empty')
if [[ -n "${URL}" ]]; then
  echo "release-pr: pull request already exists: ${URL}"
else
  URL=$(gh api "repos/${REPO}/pulls" -f title="${TITLE}" -f head="${BRANCH}" -f base="${BASE}" \
    -F body=@"${BODY_FILE}" --jq '.html_url')
  echo "release-pr: opened ${URL}"
fi
if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  echo "- Pull request for \`${REPO}\`: ${URL}" >> "${GITHUB_STEP_SUMMARY}"
fi
