#!/usr/bin/env sh

# Gradle start-up script for UN*X
APP_BASE_NAME=`basename "$0"`
APP_HOME=`dirname "$0"`

# Resolve APP_HOME
while [ -h "$APP_HOME/$APP_BASE_NAME" ] ; do
  ls=`ls -ld "$APP_HOME/$APP_BASE_NAME"`
  link=`expr "$ls" : '.*-> \(.*\)$'`
  if expr "$link" : '.*/.*' > /dev/null; then
    APP_HOME=`dirname "$link"`
  else
    APP_HOME="$APP_HOME/$link"
  fi
done
CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar
JAVA_EXE=java
exec "$JAVA_EXE" -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
