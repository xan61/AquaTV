#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
P=app/src/main/java/dev/aquatv/launcher
javac -encoding UTF-8 --release 17 -d "$D" "$P/StreamUrl.java" "$P/LaunchPolicy.java" "$P/RecoveryTracker.java" "$P/LanServer.java" "$P/HttpCheck.java" tests/HttpTest.java tests/LogicTest.java
java -cp "$D" dev.aquatv.launcher.LogicTest
java -cp "$D" dev.aquatv.launcher.HttpTest
