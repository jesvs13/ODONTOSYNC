#!/bin/sh
# Build-only. Do not execute any servlet or access any database here.
set -eu
cd /build
JASPER=/opt/odontosync-jasper
WAR=/build/target/odontosync.war
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
WEB="$WORK/webapp"
mkdir -p "$WEB"
(cd "$WEB" && jar xf "$WAR")
# Ant is needed by Jasper JspC itself, not by the deployed application.
mvn -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
    -Dartifact=org.apache.ant:ant:1.10.15 -DoutputDirectory="$WORK/ant"
mvn -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
    -Dartifact=org.apache.ant:ant-launcher:1.10.15 -DoutputDirectory="$WORK/ant"
# Explicit list: JSP fragments are included by the owning JSP, never mapped as pages.
# Paths are relative to uriroot; run inside it for Jasper's file resolution.
VIEWS='login login-otp saas panel demo cambiar-password'
set --
for view in $VIEWS; do
    test -f "$WEB/WEB-INF/views/$view.jsp"
    set -- "$@" "WEB-INF/views/$view.jsp"
done
(cd "$WEB" && java -Dcatalina.home="$JASPER" -Dcatalina.base="$JASPER" \
    -cp "$JASPER/lib/*:$JASPER/bin/tomcat-juli.jar:$WORK/ant/*" \
    org.apache.jasper.JspC -die1 -uriroot "$WEB" -d "$WEB/WEB-INF/classes" \
    -source 17 -target 17 -compile -webinc "$WORK/jsp-mappings.xml" -addwebxmlmappings "$@")
# Fail the build if any entry mapping or compiled class is missing.
for view in $VIEWS; do
    grep -Fq "/WEB-INF/views/$view.jsp</url-pattern>" "$WEB/WEB-INF/web.xml"
done
CLASSES="$WEB/WEB-INF/classes/org/apache/jsp"
test "$(find "$CLASSES" -type f -name '*_jsp.class' | wc -l)" -ge 6
find "$CLASSES" -type f -name '*.java' -delete
jar uf "$WAR" -C "$WEB" WEB-INF/web.xml -C "$WEB" WEB-INF/classes/org/apache/jsp
printf '%s\n' 'ODONTOSYNC: 6 vistas de acceso precompiladas correctamente.'
