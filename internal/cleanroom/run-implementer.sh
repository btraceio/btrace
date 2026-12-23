#!/usr/bin/env bash
# Runs one clean-room implementer: a fresh headless Claude Code session that has no tools, no
# MCP servers and no settings, started in a new empty directory outside the repository. Its only
# input is the prompt file; its reply is written verbatim to the output file.
#
# Next to the output it writes <output>.run.txt: the exact command, the Claude Code version, the
# model, the empty working directory, the time, and SHA-256 sums of the prompt, the system prompt
# and the reply.
#
# Usage: internal/cleanroom/run-implementer.sh <prompt.md> <output.md>
#
# CLEANROOM_SYSTEM_PROMPT names the system prompt file in this directory; the default is
# implementer-system-prompt.md (Java source). implementer-system-prompt-text.md is for message
# and usage text.
set -euo pipefail

prompt_file=$1
output_file=$2
here=$(cd "$(dirname "$0")" && pwd)
system_prompt_name=${CLEANROOM_SYSTEM_PROMPT:-implementer-system-prompt.md}
system_prompt_file="$here/$system_prompt_name"
system_prompt=$(cat "$system_prompt_file")
model=${CLEANROOM_MODEL:-claude-opus-5-5}

workdir=$(mktemp -d)
trap 'rm -rf "$workdir"' EXIT

args=(
  -p
  --tools ""
  --strict-mcp-config
  --setting-sources ""
  --no-session-persistence
  --model "$model"
  --system-prompt "<contents of internal/cleanroom/$system_prompt_name>"
  "<contents of $prompt_file>"
)

prompt=$(cat "$prompt_file")
started=$(date -u +%Y-%m-%dT%H:%M:%SZ)
(
  cd "$workdir"
  claude -p \
    --tools "" \
    --strict-mcp-config \
    --setting-sources "" \
    --no-session-persistence \
    --model "$model" \
    --system-prompt "$system_prompt" \
    "$prompt" < /dev/null
) > "$output_file"
finished=$(date -u +%Y-%m-%dT%H:%M:%SZ)

sha() { sha256sum "$1" | cut -d' ' -f1; }
{
  echo "started:        $started"
  echo "finished:       $finished"
  echo "claude version: $(claude --version)"
  echo "model:          $model"
  echo "working dir:    $workdir (created empty for this run, deleted afterwards)"
  echo "stdin:          /dev/null"
  printf 'command:        (cd <working dir> && claude'
  printf ' %q' "${args[@]}"
  printf ')\n'
  echo "system prompt:  internal/cleanroom/$system_prompt_name sha256=$(sha "$system_prompt_file")"
  echo "prompt:         $prompt_file sha256=$(sha "$prompt_file")"
  echo "reply:          $output_file sha256=$(sha "$output_file")"
} > "$output_file.run.txt"
