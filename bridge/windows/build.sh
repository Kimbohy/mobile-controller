#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
dest=../../build/distributions
mkdir -p "$dest"
compiler=${CC:-x86_64-w64-mingw32-gcc}
windres=${WINDRES:-x86_64-w64-mingw32-windres}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$windres" --preprocessor="$compiler" --preprocessor-arg=-E --preprocessor-arg=-xc \
    --preprocessor-arg=-DRC_INVOKED tirety.rc -O coff -o "$tmp/tirety.res"
"$compiler" -std=c11 -Os -Wall -Wextra -Werror -D_WIN32_WINNT=0x0601 -DUNICODE -D_UNICODE \
    -mwindows -municode -static -s -Wl,--no-insert-timestamp \
    tirety.c network.c midi.c loopback.c vendor/qrcodegen.c "$tmp/tirety.res" \
    -lws2_32 -liphlpapi -lwinmm -lole32 -lgdi32 -o "$dest/Tirety-MIDI-Bridge-Windows-x64.exe"
