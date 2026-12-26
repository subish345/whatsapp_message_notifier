#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build/tests
javac -encoding UTF-8 -d build/tests app/src/main/java/dev/subish/notifier/Router.java app/src/main/java/dev/subish/notifier/Learning.java tests/RouterTest.java
java -cp build/tests dev.subish.notifier.RouterTest
