# Servidor

API que recibe y guarda en MySQL los registros de cada gimnasio. Solo recibe: todavía no hay panel web ni consulta.
Usa Java 21 o posterior, Spring Boot y MySQL 8.

## Cómo funciona

1. El equipo guarda cada alta o cambio en SQLite y, en la misma transacción, lo anota en su cola (`cola_web`).
2. Cada 5 minutos envía lo pendiente a `POST /v1/negocios/{id}/eventos`, en lotes de 500.
3. El servidor guarda el lote completo o nada, y responde `204`. Solo entonces el equipo lo quita de la cola.
4. Cada evento tiene un identificador único; si llega dos veces, la segunda se ignora.

`eventos` conserva el historial completo. Las demás tablas tienen la versión actual de cada registro, lista para
consultarse desde una web. Las contraseñas y los códigos de recuperación nunca se envían.

## Instalar en el VPS

Ejemplo para Ubuntu o Debian. Cambia `api.tudominio.com` y las contraseñas.

**1. Base de datos y usuario propios**

```sql
CREATE DATABASE gestiongym CHARACTER SET utf8mb4;
CREATE USER 'gestiongym'@'localhost' IDENTIFIED BY 'una-contraseña-larga';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES ON gestiongym.* TO 'gestiongym'@'localhost';
```

**2. Programa y configuración**

```bash
sudo useradd --system --home /opt/gestiongym --shell /usr/sbin/nologin gestiongym
sudo mkdir -p /opt/gestiongym
sudo cp gestiongym-servidor.jar /opt/gestiongym/
sudo install -m 600 /dev/null /etc/gestiongym.env
sudo nano /etc/gestiongym.env
```

```ini
GYM_DB_URL=jdbc:mysql://127.0.0.1:3306/gestiongym?allowPublicKeyRetrieval=true&useSSL=false
GYM_DB_USUARIO=gestiongym
GYM_DB_CLAVE=una-contraseña-larga
```

**3. Servicio**, en `/etc/systemd/system/gestiongym.service`

```ini
[Unit]
Description=Gestion Gym
After=network.target mysql.service

[Service]
User=gestiongym
EnvironmentFile=/etc/gestiongym.env
ExecStart=/usr/bin/java -Xmx256m -jar /opt/gestiongym/gestiongym-servidor.jar
SuccessExitStatus=143
Restart=always
RestartSec=5
NoNewPrivileges=true
ProtectSystem=strict
PrivateTmp=true

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now gestiongym
curl http://127.0.0.1:8089/salud
```

**4. HTTPS.** La API solo escucha dentro del VPS. Publícala con el proxy que ya uses; en nginx:

```nginx
server {
    server_name api.tudominio.com;
    client_max_body_size 5m;
    location / { proxy_pass http://127.0.0.1:8089; }
}
```

Después, `sudo certbot --nginx -d api.tudominio.com`. No abras los puertos 8089 ni 3306 en el firewall.

## Claves de los gimnasios

Cada gimnasio tiene una clave, que se muestra una sola vez y se escribe en **Configuración → Respaldos → En la web**.
Queda ligada al primer gimnasio que la usa.

```bash
gym() { sudo systemd-run --quiet --pipe --wait -p User=gestiongym -p EnvironmentFile=/etc/gestiongym.env \
    /usr/bin/java -jar /opt/gestiongym/gestiongym-servidor.jar "$@"; }

gym --crear-clave="Gym Titan"
gym --revocar-clave="Gym Titan"
gym --crear-clave="Gym Titan 2" --negocio=IDENTIFICADOR    # Reemplaza la clave de un gimnasio que ya subió datos
```

El identificador está en la tabla `negocios`.

## Respaldo del propio VPS

Un error que se sube también llega aquí, y el VPS puede fallar. Programa un `mysqldump --single-transaction gestiongym`
diario y guárdalo fuera del VPS. Esto aún no está automatizado.

## Pruebas

Necesitan un MySQL con una base vacía cuyo nombre incluya `prueba`. Sin esas variables, las pruebas se omiten.

```powershell
$env:GYM_DB_URL = "jdbc:mysql://127.0.0.1:3306/gym_prueba"; $env:GYM_DB_USUARIO = "..."; $env:GYM_DB_CLAVE = "..."
mvn package
```

El programa queda en `target/gestiongym-servidor.jar`.
