#!/usr/bin/env bash
# Build EmployeeApp, deploy it to the local Tomcat 9 and (re)start Tomcat.
# Usage: ./run.sh            build + deploy + restart
#        TOMCAT_HOME=/path/to/tomcat ./run.sh
set -euo pipefail

cd "$(dirname "$0")"
TOMCAT_HOME="${TOMCAT_HOME:-$HOME/Desktop/Employee/tools/tomcat9}"
OUT=build/EmployeeApp

if [ ! -x "$TOMCAT_HOME/bin/catalina.sh" ]; then
  echo "Tomcat not found at $TOMCAT_HOME (set TOMCAT_HOME)" >&2
  exit 1
fi

# MySQL (Docker container created on first setup)
if command -v docker >/dev/null && docker ps -a --format '{{.Names}}' | grep -qx employeeapp-mysql; then
  docker start employeeapp-mysql >/dev/null
fi

echo "Compiling..."
rm -rf "$OUT"
mkdir -p "$OUT/WEB-INF/classes"
cp -R src/main/webapp/. "$OUT/"
javac --release 17 -encoding UTF-8 \
  -cp "src/main/compile-lib/servlet-api.jar:src/main/webapp/WEB-INF/lib/*" \
  -d "$OUT/WEB-INF/classes" $(find src/main/java -name '*.java')

echo "Deploying..."
"$TOMCAT_HOME/bin/shutdown.sh" >/dev/null 2>&1 || true
sleep 2
rm -rf "$TOMCAT_HOME/webapps/EmployeeApp"
cp -R "$OUT" "$TOMCAT_HOME/webapps/"
"$TOMCAT_HOME/bin/startup.sh" >/dev/null

echo "Started: http://localhost:8080/EmployeeApp/"
