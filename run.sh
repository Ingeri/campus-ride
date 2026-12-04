#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
exec mvn -q clean compile exec:java
