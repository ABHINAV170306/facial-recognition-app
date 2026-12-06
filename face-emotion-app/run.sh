#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
[ -f target/face-emotion-app-1.0.jar ] || mvn -q package -DskipTests
java -jar target/face-emotion-app-1.0.jar
