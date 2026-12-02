#!/usr/bin/env bash
# On /clear: save a readable transcript and append a DRAFT summary entry to docs/AI_USAGE.md.
set -euo pipefail
INPUT=$(cat)
TRANSCRIPT=$(jq -r '.transcript_path' <<<"$INPUT")
DIR="${CLAUDE_PROJECT_DIR:-$(pwd)}"
TS=$(date +%Y%m%d-%H%M%S)
OUT="$DIR/docs/ai-sessions/$TS.md"
mkdir -p "$DIR/docs/ai-sessions"
touch "$DIR/docs/AI_USAGE.md"

jq -r 'select(.type=="user" or .type=="assistant")
  | "### \(.type)\n" + (.message.content
      | if type=="string" then . else (map(select(.type=="text").text) | join("\n")) end)' \
  "$TRANSCRIPT" > "$OUT"

( claude -p --model haiku \
  "Summarise this Claude Code session as ONE markdown entry in exactly this format:
### Session $TS — <short title>
- Prompt(s): <key prompts, verbatim, short>
- AI response (summary): ...
- Decision: DRAFT — Accepted/Edited/Rejected (human to confirm)
- Files touched: ...
- Verification: <tests run and results, if any>
Under 15 lines. Do not include secrets, keys or personal data." < "$OUT" \
  | { printf '\n'; cat; } >> "$DIR/docs/AI_USAGE.md" ) >/dev/null 2>&1 &
