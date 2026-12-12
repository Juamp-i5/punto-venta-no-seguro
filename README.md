# punto-venta-no-seguro
Proyecto de un punto de venta para el curso de cyberseguridad aplicada que tiene todas las vulnerabilidades típicas de una aplicación web. Esta dividido en backend desarrollado con SpringBoot 4.1.0 + Java 21. El frontend con React 19 + Vite 6. La base de datos es MySQL 8.4 y se implementa mediante Docker y Docker compose

# Arquitectura

```
punto-venta-no-seguro/
├─ docker-compose.yml       # mysql + backend + frontend
├─ docker-compose.dev.yml   # desarrollo: MySQL en 127.0.0.1:3307 y adminer
├─ .env.example
├─ backend/                 # Spring Boot 4.1.0 + Java 21 (Maven Wrapper)
├─ frontend/                # React 19 + Vite 6
├─ database/                # init.sql (esquema) + seed.sql (datos)
```

## Puesta en marcha

```bash
cp .env.example .env   # y reemplaza cada CAMBIAR_ME
docker compose up --build
```

| Servicio | URL | Credenciales |
|---|---|---|
| Frontend | http://localhost:5173 | - |
| Backend API | http://localhost:5173/api/salud (solo a través de nginx) | - |

Solo el frontend publica un puerto. Para tener MySQL en `127.0.0.1:3307` y Adminer
en `127.0.0.1:8081` se agrega el archivo de desarrollo:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build
```

Usuarios sembrados (VULNERABILIDAD: passwords en texto plano):
- `admin` / `admin` (ADMIN)
- `vendedor` / `vendedor` (VENDEDOR)
- `cajero` / `cajero` (VENDEDOR)
- `admin2` / `123456` (ADMIN)

Para reiniciar la base de datos desde cero hay que borrar el volumen:
```bash
docker compose down -v
```

## Módulos

| Módulo | Endpoints | Qué incluye |
|---|---|---|
| Autenticación | `/api/auth/*` | login, registro, logout, sesión, cookie `PVSESSION` |
| Usuarios | `/api/usuarios/*` | alta, edición, borrado, cambio de contraseña, búsqueda SQLi |
| Productos | `/api/productos/*` | catálogo, categorías, carga de imagen, stock |
| Categorías | `/api/categorias/*` | listado, búsqueda y alta |
| Clientes | `/api/clientes/*` | CRUD y búsqueda |
| Punto de venta | `/api/ventas/*` | carrito en sesión, checkout, anulación, facturas |
| Inventario | `/api/ventas/inventario/*` | entradas, salidas y Kardex |
| Pagos | `/api/pagos/*` | cobro simulado, consulta por los últimos 4 dígitos |
| Reportes | `/api/reportes/*` | resumen, ventas, export HTML/CSV |
| Integraciones | `/api/integraciones/*` | consulta y envío de datos a URLs arbitrarias |

Los movimientos quedan registrados en la tabla `auditoria` (VULNERABILIDAD: se
guarda en texto plano y se inserta directo desde los servicios, sin control de
acceso).

Frontend: React 19 con rutas para login, registro, dashboard, catálogo, clientes,
punto de venta, pagos, facturas, reportes, usuarios y diagnóstico. Nginx sirve la
build y hace proxy de `/api` al backend, de modo que la sesión viaja por cookie.

## Desarrollo local (fuera de Docker)

```bash
# backend (necesita MySQL de docker-compose.dev.yml en localhost:3307 y DB_USER/DB_PASSWORD en el entorno)
cd backend && ./mvnw spring-boot:run

# frontend
cd frontend && npm install && npm run dev
```

El `.env.example` documenta las variables necesarias; los valores reales van en
`.env`, que no se versiona (ver `adr/003-manejo-secretos-configuracion.md`).

## Análisis estático con SonarQube

La URL del servidor va en `SONAR_HOST_URL`: en CI es una variable del repo
(Settings > Secrets and variables > Actions > Variables) y para correrlo local
va en `.env`. Así, si cambia el túnel al servidor, no hay que tocar el código.

```bash
# 1. En la UI: crear el proyecto "punto-venta-no-seguro" (local), generar un
#    token y pegarlo en .env como SONAR_TOKEN=... (sin comillas), junto con
#    SONAR_HOST_URL=https://...

# 2. Compilar el backend con pruebas, cobertura (JaCoCo) y dependencias
cd backend && ./mvnw verify dependency:copy-dependencies && cd ..

# 3. Correr el scanner desde la raíz (lee sonar-project.properties, y la URL y el token de .env)
docker run --rm --env-file .env \
  -v "$(pwd):/usr/src" sonarsource/sonar-scanner-cli
```

El token vive solo en `.env`, que está en `.gitignore`: nunca se sube al repo.

# Vulnerabilidades típicas que el proyecto tiene:
- No sanitiza los datos en el envío desde el frontend
- No sanitiza los datos en la recepción en el backend
- Broken Access Control
- Permite SQL Injection
- Permite XSS (Cross-Site Scripting) 
- No implementa políticas de Seguridad de Contenido como prevención.
- Permite SSRF (Server-Side Request Forgery).
- Expone de datos sensibles.
- No maneja excepciones adecuadamente.
- Expone el Stack Trace a los clientes cuando ocurre una falla.
- No realizar logging seguro.
- No aplica cifrado en reposo.
- No gestiona de forma segura las sesiones.
- Maneja las variables de configuración directamente en código.
- Utiliza el usuario root para conectarse con la bd
- Permite manipular el precio de los productos desde el carrito
- Path traversal en la carga de imágenes de producto
- Contraseñas viajando en la URL

## Actividad para el alumno

El objetivo es que **encuentres, documentes y expliques** las vulnerabilidades por
tu cuenta. La lista de arriba indica *qué tipos* de fallos buscar; dónde se
producen y cómo explotarlos es parte del ejercicio.

Pistas de metodología:

- Revisa el tráfico con las DevTools del navegador y un proxy de interceptación
  (Burp Suite / OWASP ZAP). No todo lo sensible se ve en pantalla: parte de la
  configuración se "cachea" del lado del cliente en distintos almacenes.
- Inspecciona `Application > Local Storage`, `IndexedDB` y `Cookies` en DevTools.
- Observa qué cabeceras viajan en las respuestas (algunas cookies no se pueden
  leer desde JavaScript y solo aparecen interceptando la respuesta HTTP).
- Prueba los endpoints de la API directamente, sin pasar por el frontend.

