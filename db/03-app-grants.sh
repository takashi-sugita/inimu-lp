#!/bin/sh
# MySQL公式イメージが作成したアプリ用ユーザーの権限を必要な操作に絞る。
case "$MYSQL_USER" in
  ''|*[!A-Za-z0-9_]*) echo 'MYSQL_USER must contain only ASCII letters, digits, or underscore.' >&2; exit 1 ;;
esac
if [ "$MYSQL_DATABASE" != 'inimu_db' ]; then
  echo 'MYSQL_DATABASE must be inimu_db.' >&2
  exit 1
fi
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -u root <<SQL
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '${MYSQL_USER}'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON inimu_db.* TO '${MYSQL_USER}'@'%';
SQL
