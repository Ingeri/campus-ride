#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
exec mvn -q compile exec:java
