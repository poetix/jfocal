#!/usr/bin/env bash
# Mutation testing of jfocal-core with pitest, killed by every test that exercises it: core's own
# tests and the integration and property tests in jfocal-tests. Report: target/pit-reports/index.html
set -euo pipefail
cd "$(dirname "$0")/.."
. ./env.sh
mvn -q install -DskipTests
mvn -q -pl jfocal-tests -Pmutation dependency:build-classpath \
  -Dmdep.includeScope=test -Dmdep.excludeArtifactIds=jfocal-core \
  -Dmdep.outputFile=target/pit-classpath.txt
mkdir -p target
ROOT="$(pwd)"
# drop the installed core jar (core is mutated from its classes), and give pitest the ASM its
# other ASM jars were built with, not the older one compile-testing brings
ASM="$HOME/.m2/repository/org/ow2/asm/asm/9.11/asm-9.11.jar"
mvn -q dependency:get -Dartifact=org.ow2.asm:asm:9.11 >/dev/null
DEPS="$(tr ':' '\n' < jfocal-tests/target/pit-classpath.txt \
  | grep -v -e '/jfocal-core-' -e '/org/ow2/asm/asm/' | paste -sd: -):$ASM"
CP="$ROOT/jfocal-core/target/classes:$ROOT/jfocal-core/target/test-classes:$ROOT/jfocal-tests/target/classes:$ROOT/jfocal-tests/target/test-classes:$DEPS"
exec java -cp "$CP" org.pitest.mutationtest.commandline.MutationCoverageReport \
  --reportDir "$ROOT/target/pit-reports" \
  --timestampedReports=false \
  --targetClasses 'jfocal.*' \
  --excludedClasses 'jfocal.sample.*,jfocal.tests.*,jfocal.properties.*,jfocal.processor.*,jfocal.bench.*,jfocal.Focus' \
  --targetTests 'jfocal.OpticsTest,jfocal.tests.*,jfocal.properties.*' \
  --excludedTestClasses 'jfocal.tests.CompileTest' \
  --mutableCodePaths "$ROOT/jfocal-core/target/classes" \
  --sourceDirs "$ROOT/jfocal-core/src/main/java" \
  --mutators STRONGER \
  --outputFormats HTML,XML,CSV \
  --threads 4 \
  --timeoutConst 10000 \
  "$@"
