#!/usr/bin/env bash
# Developer environment helper: source this file to pin a JDK 17 and a Gradle 8.6 installation.
# Override the defaults if your tools live somewhere else:
#   JAVA_HOME=/usr/lib/jvm/java-17-openjdk GRADLE_HOME=/opt/gradle-8.6 source env.sh
if [ -z "${JAVA_HOME:-}" ]; then
  for candidate in "$HOME/tools/jdk-17.0.21.1+2" /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk; do
    if [ -x "$candidate/bin/javac" ]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi
if [ -z "${JAVA_HOME:-}" ]; then
  echo "env.sh: no JDK 17 found. Install Java 17 or set JAVA_HOME before sourcing this file." >&2
else
  export PATH="$JAVA_HOME/bin:$PATH"
fi
GRADLE_HOME="${GRADLE_HOME:-$HOME/tools/gradle-8.6}"
if [ -d "$GRADLE_HOME/bin" ]; then
  export GRADLE_HOME
  export PATH="$GRADLE_HOME/bin:$PATH"
else
  echo "env.sh: Gradle 8.6 not found at $GRADLE_HOME (gradle wrapper jar is absent, run 'gradle wrapper')." >&2
fi
