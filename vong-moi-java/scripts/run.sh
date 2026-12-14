#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
exec mvn -f backend/pom.xml spring-boot:run "$@"
