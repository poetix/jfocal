#!/usr/bin/env bash
# Builds the benchmarks and runs JMH. Arguments go to JMH, for example:
#   scripts/bench.sh                    # everything, with the GC profiler
#   scripts/bench.sh DeepSet -f 1       # benchmarks matching DeepSet
set -euo pipefail
cd "$(dirname "$0")/.."
. ./env.sh
mvn -q install -DskipTests
mvn -q -pl jfocal-benchmarks dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
cd jfocal-benchmarks
args=("$@")
if [ ${#args[@]} -eq 0 ]; then args=(-prof gc); fi
exec java -cp "target/classes:$(cat target/classpath.txt)" org.openjdk.jmh.Main "${args[@]}"
