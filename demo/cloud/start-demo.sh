#!/usr/bin/env bash
set -Eeuo pipefail
umask 077
# Reject accidental inheritance of production configuration before starting any process.
for name in ODONTOSYNC_DB_URL ODONTOSYNC_DB_USER ODONTOSYNC_DB_PASSWORD ODONTOSYNC_BREVO_API_KEY ODONTOSYNC_BREVO_FROM ODONTOSYNC_PUBLIC_URL; do
    if [[ -n "${!name-}" ]]; then
        echo "DEMO ERROR: variable del sistema principal presente: $name" >&2
        exit 1
    fi
done
# These values cannot be overridden by service environment variables.
export ODONTOSYNC_DEMO_MODE=true ODONTOSYNC_DEMO_SLOTS=3 ODONTOSYNC_DEMO_PREWARM=true
export ODONTOSYNC_REAL_EMAIL=false ODONTOSYNC_LEGACY_MAILPIT=false ODONTOSYNC_HEART_ENABLED=false
export ODONTOSYNC_MAIL_PROVIDER=smtp ODONTOSYNC_REQUIRE_HTTPS=true ODONTOSYNC_HTTPS_PORT=443
export ODONTOSYNC_DEMO_DB_URL=jdbc:mysql://127.0.0.1:3306/odemo_control
export ODONTOSYNC_DEMO_DB_USER=odemo_app
export ODONTOSYNC_RADIOGRAFIAS_DIR=/var/lib/odontosync-demo/radiografias
export ODONTOSYNC_DEMO_PUBLIC_URL="${ODONTOSYNC_DEMO_PUBLIC_URL:-http://localhost:8080/odontosync}"
# Never log the generated password. Root will be locked after local initialization.
ODONTOSYNC_DEMO_DB_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
[[ "$ODONTOSYNC_DEMO_DB_PASSWORD" =~ ^[0-9a-f]{48}$ ]]
export ODONTOSYNC_DEMO_DB_PASSWORD
unset MYSQL_PWD
export CATALINA_OPTS='-Xms48m -Xmx128m -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:MaxMetaspaceSize=112m -XX:ReservedCodeCacheSize=32m -XX:MaxDirectMemorySize=24m -Xss512k -Djava.awt.headless=true'

work=$(mktemp -d /tmp/odemo.XXXXXX)
mkdir "$work/data" "$work/tmp"
socket="$work/mysql.sock"
db_pid='' app_pid=''
cleanup() {
    trap - EXIT TERM INT
    if [[ -n "$app_pid" ]]; then kill -TERM "$app_pid" 2>/dev/null || true; wait "$app_pid" 2>/dev/null || true; fi
    if [[ -n "$db_pid" ]]; then kill -TERM "$db_pid" 2>/dev/null || true; wait "$db_pid" 2>/dev/null || true; fi
    rm -rf -- "$work"
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT

common=(--no-defaults --basedir=/usr --datadir="$work/data" --tmpdir="$work/tmp" --socket="$socket" --pid-file="$work/mysql.pid"
    --secure-file-priv=NULL --skip-log-bin --mysqlx=OFF --performance-schema=OFF --skip-name-resolve
    --innodb-buffer-pool-size=32M --innodb-log-buffer-size=4M --innodb-redo-log-capacity=32M
    --max-connections=12 --thread-cache-size=2 --table-open-cache=128 --table-definition-cache=400
    --temptable-max-ram=32M --temptable-max-mmap=0 --max-allowed-packet=16M)
echo 'DEMO: inicializando MySQL temporal.'
mysqld "${common[@]}" --initialize-insecure
mysqld "${common[@]}" --bind-address=127.0.0.1 --port=3306 &
db_pid=$!
ready=false
for ((i=0;i<180;i++)); do
    if ! kill -0 "$db_pid" 2>/dev/null; then echo 'DEMO ERROR: MySQL terminó durante el arranque.' >&2; exit 1; fi
    if mysql --no-defaults --protocol=SOCKET --socket="$socket" -uroot --batch --skip-column-names -e 'SELECT 1' >/dev/null 2>&1; then ready=true; break; fi
    sleep 2
done
if [[ "$ready" != true ]]; then echo 'DEMO ERROR: MySQL no está listo.' >&2; exit 1; fi
# Password is passed via stdin, not command arguments. No binlog or general log.
mysql --no-defaults --protocol=SOCKET --socket="$socket" -uroot <<SQL
CREATE DATABASE odemo_control CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'odemo_app'@'127.0.0.1' IDENTIFIED BY '${ODONTOSYNC_DEMO_DB_PASSWORD}' REQUIRE SSL;
GRANT SELECT ON odemo_control.* TO 'odemo_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON \`odemo\_slot01\`.* TO 'odemo_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON \`odemo\_slot02\`.* TO 'odemo_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON \`odemo\_slot03\`.* TO 'odemo_app'@'127.0.0.1';
ALTER USER 'root'@'localhost' ACCOUNT LOCK;
SQL
# The JDBC driver uses TLS on the loopback connection; verify it before Tomcat.
MYSQL_PWD="$ODONTOSYNC_DEMO_DB_PASSWORD" mysql --no-defaults --protocol=TCP -h127.0.0.1 -P3306 -uodemo_app --ssl-mode=REQUIRED odemo_control --batch -e 'SELECT 1' >/dev/null
echo 'DEMO: MySQL interno listo; iniciando Tomcat con 3 espacios.'
"$CATALINA_HOME/bin/catalina.sh" run &
app_pid=$!
# If either process stops, exit so the platform can restart the entire demo.
set +e
wait -n "$db_pid" "$app_pid"
result=$?
set -e
echo "DEMO: un proceso terminó (código $result)." >&2
exit 1
