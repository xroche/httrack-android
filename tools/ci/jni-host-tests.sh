#!/bin/bash
# Builds and runs each host test of the JNI glue in app/src/test/c.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
jni="$root/app/src/main/jni"
test="$root/app/src/test/c"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT

for src in "$test"/*_test.c; do
    bin="$out/$(basename "$src" .c)"
    ${CC:-cc} -std=c99 -W -Wall -Wextra -Werror -Wno-unused-function \
        -I"$test/include" -I"$jni" -I"$jni/httrack/src" -I"$jni/httrack/src/coucal" \
        "$src" -o "$bin"
    "$bin"
done
