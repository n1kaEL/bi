#!/bin/sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
CONFIG="$HOME/.config/bimbam-bot.env"

mkdir -p "$ROOT/out"
find "$ROOT/src" -name '*.java' -print | sort | xargs javac -cp "$ROOT/lib/sqlite-jdbc.jar:$ROOT/lib/slf4j-api.jar" -d "$ROOT/out"

if [ "${1:-}" = "--build-only" ]; then
    exit 0
fi

if [ -f "$CONFIG" ]; then
    chmod 600 "$CONFIG"
    TELEGRAM_BOT_TOKEN=$(sed -n 's/^TELEGRAM_BOT_TOKEN=//p' "$CONFIG" | head -n 1)
    export TELEGRAM_BOT_TOKEN
fi

exec java -cp "$ROOT/out:$ROOT/lib/sqlite-jdbc.jar:$ROOT/lib/slf4j-api.jar" com.bimbam.Main
