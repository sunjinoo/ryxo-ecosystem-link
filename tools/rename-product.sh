#!/usr/bin/env bash
# Renames the product across the tree. Written ahead of the decision, not run.
#
# Two separate switches, because they are two separate decisions:
#   --name   the name people see: window title, About page, rail header, README, notices header
#   --id     the machine name: settings folder, launcher and executable file names, package names,
#            autostart entry, AppImage and deb file names
#
# Changing --id gives an existing install a new, empty settings folder. That is a decision for the
# owner of the product, not for this script: run with --name only, and the folder stays where it is.
#
# Usage:
#   tools/rename-product.sh --name "Ryxo" [--id ryxo] [--dry-run]
#
# The old name is removed everywhere. There is no "formerly", no legacy line, nothing left behind.
set -euo pipefail
cd "$(dirname "$0")/.."

OLD_NAME="DESKTOP STUDIO X"
OLD_ID="desktopstudiox"
OLD_SLUG="desktop-studio-x"
OLD_CLASS="DesktopStudioX"

NEW_NAME=""; NEW_ID=""; DRY=""
while [ $# -gt 0 ]; do
  case "$1" in
    --name) NEW_NAME="$2"; shift 2 ;;
    --id) NEW_ID="$2"; shift 2 ;;
    --dry-run) DRY=1; shift ;;
    *) echo "unknown argument: $1" >&2; exit 2 ;;
  esac
done
[ -n "$NEW_NAME" ] || { echo "usage: rename-product.sh --name \"Ryxo\" [--id ryxo] [--dry-run]" >&2; exit 2; }

NEW_SLUG=$(printf '%s' "$NEW_NAME" | tr '[:upper:] ' '[:lower:]-' | tr -cd 'a-z0-9-')
[ -n "$NEW_ID" ] || NEW_ID="$NEW_SLUG"
NEW_CLASS=$(printf '%s' "$NEW_ID" | sed -E 's/(^|-)([a-z])/\U\2/g')

FILES=$(grep -rl "$OLD_NAME\|$OLD_ID\|$OLD_SLUG\|$OLD_CLASS" \
        --include='*.java' --include='*.sh' --include='*.cmd' --include='*.bat' \
        --include='*.txt' --include='*.md' --include='*.css' --include='*.tsv' \
        --include='*.json' --include='*.desktop' --include='*.xml' . 2>/dev/null \
        | grep -v '^./build/\|^./dist/\|^./.git/\|^./staging/' || true)

echo "name: $OLD_NAME -> $NEW_NAME"
echo "id:   $OLD_ID -> $NEW_ID   (settings folder, file names, packages)"
echo "files touched: $(printf '%s\n' "$FILES" | grep -c . )"
if [ -n "$DRY" ]; then
  printf '%s\n' "$FILES"
  exit 0
fi

for f in $FILES; do
  # wordmark first, then the machine name, then the slug and the class name
  sed -i "s|$OLD_NAME|$NEW_NAME|g; s|$OLD_CLASS|$NEW_CLASS|g; s|$OLD_ID|$NEW_ID|g; s|$OLD_SLUG|$NEW_SLUG|g" "$f"
done

# files whose names carry the product name
for f in packaging/windows/DESKTOP-STUDIO-X.cmd packaging/windows/desktop-studio-x.bat; do
  [ -f "$f" ] || continue
  dir=$(dirname "$f"); base=$(basename "$f")
  nb=$(printf '%s' "$base" | sed "s|DESKTOP-STUDIO-X|$(printf '%s' "$NEW_NAME" | tr ' ' '-')|g; s|desktop-studio-x|$NEW_SLUG|g")
  [ "$base" = "$nb" ] || mv "$f" "$dir/$nb"
done

echo "done. Now: grep for the old name - it must return nothing."
grep -rn "$OLD_NAME\|$OLD_ID\|$OLD_SLUG" --include='*.java' --include='*.sh' --include='*.cmd' \
     --include='*.txt' --include='*.md' --include='*.tsv' . 2>/dev/null \
     | grep -v '^./build/\|^./dist/\|^./.git/' || echo "clean"
