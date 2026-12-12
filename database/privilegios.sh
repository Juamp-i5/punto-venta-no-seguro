#!/bin/bash
# La imagen de MySQL le da ALL PRIVILEGES sobre punto_venta al usuario de la app.
# Se lo cambiamos a solo lectura/escritura de datos: no puede crear, alterar ni borrar tablas.
set -e
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
REVOKE ALL PRIVILEGES ON \`punto_venta\`.* FROM '$MYSQL_USER'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON \`punto_venta\`.* TO '$MYSQL_USER'@'%';
FLUSH PRIVILEGES;
SQL
