#!/usr/bin/env bash
# Refuses on purpose. The real Windows cut is packaging/build-windows-edition.sh, one edition at a time.
# This file used to build a different, older package shape: a hardcoded 2.0.0-infinity.1 version and
# -lite/-full zips with no receipt to match. It is kept only so an old caller gets a clear answer.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
printf 'this script cuts nothing any more.\nThe Windows cut is: %s/build-windows-edition.sh <lite|max|infinity>, with PKG_REV set.\n' "$here" >&2
exit 2
