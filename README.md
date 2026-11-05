# MesaTech Cloud — DSY1107 Desarrollo Cloud Native I

Plataforma para gestionar solicitudes de soporte tecnológico.

- **EP1** — React + MSAL → Microsoft Entra ID → AWS API Gateway → BFF Spring Security → 2 microservicios → PostgreSQL, todo en una EC2.
- **EP2** — los microservicios se separan en **EC2 distintas**, cada uno con su **instancia RDS exclusiva**, y se comunican de forma asíncrona mediante **RabbitMQ** desplegado con Docker Compose en una tercera EC2.

Este README documenta el estado en la EP2.

---

## 1. Arquitectura

```mermaid
flowchart TB
    U[Usuario<br/>navegador] --> R[React SPA + MSAL<br/>localhost:3000]
    R -- "1. loginRedirect PKCE" --> E[Microsoft Entra ID]
    E -- "2. Access Token<br/>aud · scp · roles" --> R
    R -- "3. HTTPS Bearer" --> G[AWS API Gateway<br/>HTTP API · CORS · JWT Authorizer]

    subgraph A [EC2 A · mesatech-ec2-catalogo]
        B[BFF :8080<br/>OAuth2 Resource Server]
        C[ms-catalogo :8082<br/>PUBLICADOR · solo localhost]
    end

    subgraph Bm [EC2 B · mesatech-ec2-solicitudes]
        S[ms-solicitudes :8081<br/>CONSUMIDOR]
    end

    subgraph Cm [EC2 C · mesatech-ec2-rabbitmq]
        MQ[RabbitMQ 4.1.8<br/>Docker Compose<br/>:5672 · :15672]
    end

    DBC[(RDS Catálogo<br/>PostgreSQL :5432)]
    DBS[(RDS Solicitudes<br/>PostgreSQL :5432)]

    G -- "4. HTTP :8080" --> B
    B -- "5a. REST localhost" --> C
    B -- "5b. REST red privada :8081" --> S
    C -- JPA --> DBC
    S -- JPA --> DBS
    C -- "6. publica categoria.creada" --> MQ
    MQ -- "7. entrega el evento" --> S

    B -. JWKS .-> E
    G -. JWKS .-> E
```

### Flujo de negocio

1. Un **Administrador** crea una categoría desde React.
2. `ms-catalogo` la persiste en **RDS Catálogo** y publica `categoria.creada` en `catalogo.exchange`.
3. El exchange enruta el mensaje a `solicitudes.catalogo.queue` mediante la routing key `categoria.creada`.
4. `ms-solicitudes` consume el evento y guarda una **copia local** en **RDS Solicitudes**.
5. Al registrar una solicitud, `ms-solicitudes` valida la categoría **contra su copia local**. Nunca consulta la base de datos de Catálogo.

El contrato completo del evento está en [`docs/CONTRATO-EVENTO.md`](docs/CONTRATO-EVENTO.md).

---

## 2. Inventario de recursos

| Recurso | Nombre | Detalle |
|---|---|---|
| EC2 A | `mesatech-ec2-catalogo` | Ubuntu 24.04 · t3.small · BFF (8080) + ms-catalogo (8082, localhost) |
| EC2 B | `mesatech-ec2-solicitudes` | Ubuntu 26.04 · t3.small · ms-solicitudes (8081) |
| EC2 C | `mesatech-ec2-rabbitmq` | Ubuntu 24.04 · t3.medium · RabbitMQ en Docker (5672, 15672) |
| RDS 1 | `mesatech-rds-catalogo` | PostgreSQL · db.t4g.micro · base `mesatech_catalogo` · sin acceso público |
| RDS 2 | `mesatech-rds-solicitudes` | PostgreSQL · db.t4g.micro · base `mesatech_solicitudes` · sin acceso público |
| API | `mesatech-api` | HTTP API · stage `$default` con auto-deploy · 11 rutas · JWT Authorizer |

Cada microservicio tiene su **propia instancia** de base de datos, no un esquema
dentro de una instancia compartida.

### Versiones

| Componente | Versión |
|---|---|
| Java | OpenJDK 17 |
| Spring Boot | 3.3.5 |
| PostgreSQL (RDS) | 17 |
| RabbitMQ | 4.1.8 con plugin de administración |
| Docker Engine | 29.9.3 |
| Docker Compose | v5.7.0 |
| React | 18 · MSAL Browser 3.x |

> El laboratorio de la asignatura usa Spring Boot 4.1.1 con Jackson 3. Este
> proyecto continúa sobre Spring Boot 3.3.5, donde el conversor de mensajes es
> `Jackson2JsonMessageConverter` y `CorrelationData.Confirm` expone `isAck()`.
> Las clases del laboratorio no compilan tal cual en esta versión.

---

## 3. Red y acceso

| Destino | Puerto | Origen autorizado |
|---|---|---|
| EC2 A — BFF | 8080 | `0.0.0.0/0` — API Gateway no publica un rango de IP fijo |
| EC2 B — ms-solicitudes | 8081 | security group de la EC2 A |
| EC2 C — AMQP | 5672 | security groups de la EC2 A y de la EC2 B, por **red privada** |
| EC2 C — panel | 15672 | IP administrativa `/32` |
| EC2 A/B/C — SSH | 22 | rango de servicio de EC2 Instance Connect |
| RDS Catálogo | 5432 | security group de la EC2 A |
| RDS Solicitudes | 5432 | security group de la EC2 B |

Los orígenes se expresan como **referencias a security groups**, no como
direcciones IP. Es lo que hace que la separación entre servicios sea una
propiedad de la red y no una convención del código: la EC2 de Solicitudes no
puede alcanzar la base de datos de Catálogo aunque lo intente.

El único puerto abierto a Internet es el 8080 del BFF, y detrás hay dos capas
de validación JWT: el authorizer de API Gateway y el resource server del BFF.

### Acceso administrativo

La red de trabajo del equipo bloquea el puerto 22 de salida, por lo que la
administración se hace mediante **EC2 Instance Connect** desde la consola de
AWS. Por la misma razón, los artefactos `.jar` se publican en un bucket S3
privado y se descargan en cada instancia con una **URL prefirmada** temporal,
en lugar de copiarlos con `scp`. El bucket no forma parte de la arquitectura de
la solución; es solo el medio de transporte del despliegue.

---

## 4. Estructura del repositorio

```
frontend/              React + MSAL
bff/                   BFF · Spring Security Resource Server
ms-catalogo/           PUBLICADOR · RDS Catálogo
ms-solicitudes/        CONSUMIDOR · RDS Solicitudes
infra/
  rabbitmq/            compose.yaml · .env.example · README del broker
  ec2-catalogo/        unidades systemd · plantillas .env
  ec2-solicitudes/     unidades systemd · plantillas .env
  api-gateway/         OpenAPI parametrizado · generar-openapi.ps1
docs/
  CONTRATO-EVENTO.md   contrato del evento categoria.creada
  sql/                 esquema de las dos bases
  evidencias-ep2/      capturas organizadas por criterio
```

---

## 5. Credenciales

**Ningún valor real está en el repositorio.** Las plantillas con valores
ficticios son:

| Plantilla | Destino en el servidor |
|---|---|
| `infra/rabbitmq/.env.example` | `~/mesatech-rabbitmq/.env` en la EC2 C |
| `infra/ec2-catalogo/ms-catalogo.env.example` | `/etc/mesatech/ms-catalogo.env` |
| `infra/ec2-catalogo/bff.env.example` | `/etc/mesatech/bff.env` |
| `infra/ec2-solicitudes/ms-solicitudes.env.example` | `/etc/mesatech/ms-solicitudes.env` |
| `frontend/.env.example` | `frontend/.env` |

Los archivos reales en las EC2 tienen permisos `640` y dueño `root:mesatech`:
el servicio los lee porque corre como ese usuario, ningún otro usuario puede.

El `.gitignore` excluye `.env`, `*.env`, `*.pem` y `*.ppk`, con la excepción
`!*.env.example`.

---

## 6. Despliegue

### Broker (EC2 C)

Ver [`infra/rabbitmq/README-rabbitmq.md`](infra/rabbitmq/README-rabbitmq.md):
instalación de Docker desde cero, `docker compose up -d`, y creación del
virtual host, los dos usuarios de aplicación, el exchange, la cola y el binding.

### Microservicios (EC2 A y B)

```bash
# 1. Preparar la máquina
sudo bash infra/ec2-catalogo/preparar-maquina.sh      # o ec2-solicitudes

# 2. Crear /etc/mesatech/*.env a partir de las plantillas (chmod 640)
# 3. Dejar los .jar en /opt/mesatech/
# 4. Arrancar
sudo systemctl enable --now mesatech-ms-catalogo mesatech-bff
```

### API Gateway

```powershell
cd infra/api-gateway
.\generar-openapi.ps1 -BffIp <IP-PUBLICA-DEL-BFF>
# Importar mesatech-api-openapi-final.yaml en la consola de API Gateway
```

---

## 7. Pruebas

| # | Prueba | Resultado |
|---|---|---|
| P1 | Separación real: EC2 y RDS distintas, cada proceso con su conexión | OK |
| P2 | Flujo completo: crear categoría → publicar → consumir → persistir | OK |
| P3 | Consumidor detenido: el mensaje queda `Ready` en la cola, sin copia local | OK |
| P4 | Consumo diferido: al iniciar, procesa el pendiente y la cola queda vacía | OK |
| P5 | Reinicio del broker conservando volumen: sobreviven vhost, cola y mensajes | OK |
| P6 | Reinicio de aplicaciones: no se pierden datos en ninguna RDS | OK |
| P7 | Fallo de publicación: respuesta 502 controlada, el registro queda guardado | OK |
| P8 | Continuidad EP1: login, 401, 403 por rol, 409 de la regla de estados, v1 y v2 | OK |

Pruebas automatizadas: `mvn test` en los tres proyectos.

Evidencias en [`docs/evidencias-ep2/`](docs/evidencias-ep2/), indexadas por
criterio en [`docs/evidencias-ep2/INDICE.md`](docs/evidencias-ep2/INDICE.md).

---

## 8. Fuera de alcance

Por indicación de la evaluación: Amazon MQ, Kubernetes, ECS, EKS, Lambda,
infraestructura como código, CI/CD, alta disponibilidad, observabilidad
avanzada, patrón outbox, transacciones distribuidas, idempotencia completa,
dead letter queue y reintentos avanzados.

## 9. Mejoras futuras

- Publicar el frontend con HTTPS y dominio propio.
- VPC Link y subredes privadas, para no exponer el 8080 directamente a Internet.
- Dead letter queue y patrón outbox para garantizar la entrega ante fallos.
- Eventos de actualización y baja de categorías, no solo de creación.
- CI/CD que compile y despliegue los artefactos sin intervención manual.

---

**Integrantes:** Matías Fabián Tudela Bongiorno · Eduardo Lecayerot Campos Sánchez
**Sección:** 003V · **Docente:** Paulo Andrés Berríos Díaz
