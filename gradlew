#!/usr/bin/env sh
DIR="$(cd "$(dirname "$0")"; pwd)"
exec "$DIR/gradle-9.5.1/bin/gradle" "$@"

