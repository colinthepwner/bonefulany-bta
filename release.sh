#!/bin/sh
#builds the regular + leather workbench jars and puts both on the release. ./release.sh v1.0.0
set -e
tag="$1"
./gradlew build -q
./gradlew build -Pleather=true -q
gh release upload "$tag" build/libs/bonefulany-[0-9]*.jar build/libs/bonefulany-leather-[0-9]*.jar --clobber
./gradlew --stop -q
