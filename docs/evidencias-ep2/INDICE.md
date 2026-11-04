# Índice de evidencias — EP2 MesaTech Cloud

Nombre de archivo: `NN-descripcion-corta.png`. El número ordena dentro de la
carpeta; la descripción tiene que decir **qué demuestra**, no qué pantalla es.

Cada captura debe poder explicarse: el documento penaliza "capturas aisladas
sin explicación".

---

## 01-rds — dos instancias exclusivas (criterio C2, 20 pts)

| Archivo | Qué debe mostrarse |
|---|---|
| `01-rds-dos-instancias-disponibles.png` | Lista con los dos identificadores en Disponible |
| `02-rds-catalogo-endpoint.png` | Conectividad: endpoint, puerto, VPC, acceso público = No |
| `03-rds-solicitudes-endpoint.png` | Lo mismo de la otra instancia: endpoint distinto |
| `04-rds-catalogo-sg.png` | Su grupo de seguridad: 5432 solo desde la EC2 A |
| `05-rds-solicitudes-sg.png` | Su grupo de seguridad: 5432 solo desde la EC2 B |
| `06-psql-catalogo-tablas.png` | `\dt` y select sobre `categorias` desde la EC2 A |
| `07-psql-solicitudes-tablas.png` | `\dt` y select sobre `categorias_catalogo` desde la EC2 B |

## 02-ec2 — tres máquinas separadas (C1, 10 pts)

| Archivo | Qué debe mostrarse |
|---|---|
| `01-ec2-tres-instancias.png` | Lista con los tres Instance ID, tipo, IP privada |
| `02-ec2-catalogo-detalle.png` | Detalle de la EC2 A: ID, IP privada, grupo de seguridad |
| `03-ec2-solicitudes-detalle.png` | Ídem EC2 B |
| `04-ec2-rabbitmq-detalle.png` | Ídem EC2 C, con Ubuntu 24.04 visible |
| `05-procesos-catalogo.png` | `systemctl status` del catálogo y el BFF en la EC2 A |
| `06-procesos-solicitudes.png` | `systemctl status` del consumidor en la EC2 B |
| `07-versiones.png` | `java -version`, versión de Spring Boot, Docker y Compose |

## 03-rabbitmq — instalación desde cero (C3, 15 pts)

| Archivo | Qué debe mostrarse |
|---|---|
| `01-docker-instalado.png` | `docker --version` y `docker compose version` en la EC2 C |
| `02-compose-config.png` | `docker compose config --quiet` sin errores |
| `03-compose-pull-up.png` | `docker compose pull` y `up -d` |
| `04-compose-ps.png` | Contenedor activo y sano |
| `05-logs-broker.png` | `docker logs` y `rabbitmq-diagnostics ping` |
| `06-compose-yaml.png` | El archivo **sin secretos**: imagen, hostname, puertos, volumen, restart |
| `07-vhost.png` | Virtual host `mesatech` en el panel |
| `08-usuarios-permisos.png` | Los dos usuarios de aplicación y sus permisos |
| `09-exchange.png` | `catalogo.exchange` direct y durable |
| `10-cola-binding.png` | `solicitudes.catalogo.queue` y su binding con `categoria.creada` |
| `11-volumen.png` | `docker volume ls` con el volumen del broker |

## 04-red — puertos y orígenes autorizados (C4, 10 pts)

| Archivo | Qué debe mostrarse |
|---|---|
| `01-sg-rabbitmq.png` | 5672 desde los grupos de A y B; 15672 y 22 desde tu IP /32 |
| `02-sg-catalogo.png` | Reglas de la EC2 A |
| `03-sg-solicitudes.png` | 8081 solo desde el grupo de la EC2 A |
| `04-mapeo-puertos.png` | `docker compose ps` con el mapeo, junto a la regla de AWS |
| `05-credenciales-catalogo.png` | `/etc/mesatech/` en la EC2 A: permisos 640, dueño root:mesatech |
| `06-credenciales-solicitudes.png` | Lo mismo en la EC2 B |

## 05-pruebas — P1 a P8 (C6, 15 pts · C7, 5 pts)

| Archivo | Prueba |
|---|---|
| `p1-separacion-real.png` | IDs de EC2 y endpoints RDS distintos, cada proceso con su conexión |
| `p2-flujo-completo-*.png` | Crear categoría → RDS Catálogo → publicación → log del consumidor → RDS Solicitudes |
| `p3-consumidor-detenido.png` | Categoría en Catálogo, mensaje Ready en la cola, sin copia local |
| `p4-consumo-diferido.png` | Al iniciar el consumidor procesa el pendiente y la cola queda vacía |
| `p5-reinicio-broker.png` | Recrear el contenedor conservando volumen: siguen vhost, cola y mensaje |
| `p6-reinicio-aplicaciones.png` | Reiniciar los microservicios: no se pierde nada en ninguna RDS |
| `p7-fallo-publicacion.png` | Broker detenido: respuesta 502 controlada y el registro igual guardado |
| `p8-continuidad-ep1.png` | Login, 401 sin token, 403 por rol, 409 de la regla de estados, v1 y v2 |

## 06-entregables — código y documentación (C8, 5 pts)

| Archivo | Qué debe mostrarse |
|---|---|
| `01-repositorio.png` | Estructura del repo y el commit entregado |
| `02-sin-secretos.png` | `.gitignore` y `git ls-files` sin `.env` ni `.pem` |
| `03-env-example.png` | Las plantillas con valores ficticios |
