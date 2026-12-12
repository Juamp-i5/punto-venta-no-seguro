#!/bin/bash
# La imagen de MySQL le da ALL PRIVILEGES al usuario de la app
set -e
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
REVOKE ALL PRIVILEGES ON \`punto_venta\`.* FROM '$MYSQL_USER'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON \`punto_venta\`.* TO '$MYSQL_USER'@'%';
FLUSH PRIVILEGES;
SQL
