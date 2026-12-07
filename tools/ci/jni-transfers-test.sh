#!/bin/bash
# Builds and runs the host test of the JNI glue's transfer-row selection.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
jni="$root/app/src/main/jni"
test="$root/app/src/test/c"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT

${CC:-cc} -std=c99 -W -Wall -Wextra -Werror -Wno-unused-function \
    -I"$test/include" -I"$jni" -I"$jni/httrack/src" -I"$jni/httrack/src/coucal" \
    "$test/transfers_test.c" -o "$out/transfers_test"
"$out/transfers_test"
