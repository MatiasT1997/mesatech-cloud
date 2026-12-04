# MesaTech Cloud — DSY1107 Desarrollo Cloud Native I

Mesa de ayuda con autenticación corporativa, microservicios desacoplados y
seguimiento operativo por eventos.

**Matías Fabián Tudela Bongiorno · Eduardo Lecayerot Campos Sánchez** — Sección 003V
Docente: Paulo Andrés Berríos Díaz

| Entrega | Qué agregó |
|---|---|
| EP1 | React + MSAL, Entra ID, API Gateway con JWT Authorizer, BFF y dos microservicios en una EC2 |
| EP2 | Separación en EC2 distintas, un RDS por microservicio, RabbitMQ como broker de categorías |
| **EP3** | **Apache Kafka: tres tópicos de negocio con tres particiones, DTOs validados, reglas de negocio persistidas y log operativo** |

---

## 1. Arquitectura

Seis instancias EC2, dos RDS PostgreSQL independientes y dos brokers.

```
                      Navegador
                   React + MSAL  ── login PKCE ──►  Microsoft Entra ID
                          │
                          │ Bearer
                          ▼
                 AWS API Gateway (HTTP API)
                 JWT Authorizer · rutas v1 y v2
                          │ 8080
                          ▼
                    ┌───────────┐
                    │ EC2 BFF   │  valida el token, autoriza, orquesta
                    └─────┬─────┘  no tiene base de datos
              8082 ┌──────┴──────┐ 8081
                   ▼             ▼
         ┌──────────────┐  ┌──────────────────┐
         │ ms-catalogo  │  │ ms-solicitudes   │
         └──┬────────┬──┘  └───┬───────────┬──┘
            │ 5432   │ 9092    │ 9092      │ 5432
            ▼        │         │           ▼
     RDS Catálogo    │         │    RDS Solicitudes
                     ▼         ▼
                   ┌──────────────┐        ┌───────────────┐
                   │ EC2 Kafka    │        │ EC2 RabbitMQ  │
                   │ 3 tópicos ×  │        │ categorías    │
                   │ 3 particiones│        │ (EP2)         │
                   └──────────────┘        └───────────────┘
```

Los dos brokers conviven a propósito: RabbitMQ sigue replicando el catálogo de
categorías como en la EP2, y Kafka transporta el seguimiento operativo de la EP3.

### Flujo de una creación de solicitud

1. El cliente autentica en React con Authorization Code y PKCE.
2. API Gateway valida el token antes de reenviar nada.
3. El BFF vuelve a validar contra el JWKS de Entra ID y comprueba scope y rol.
4. `ms-solicitudes` valida la categoría contra su **copia local** —nunca consulta
   el RDS de catálogo— y persiste la solicitud.
5. Tras confirmar la transacción, publica `solicitud.creada` en Kafka.
6. Su propio consumidor aplica la regla de atención preferente y escribe el
   resultado en RDS Solicitudes.

---

## 2. Mensajería Kafka (EP3)

Cuatro tópicos, **tres particiones cada uno**, factor de replicación 1.

| Tópico | Productor | Grupo consumidor | Key | Escribe en |
|---|---|---|---|---|
| `mesatech.solicitudes.creadas` | ms-solicitudes | `ms-solicitudes-creadas` | `solicitudId` | RDS Solicitudes |
| `mesatech.solicitudes.estado` | ms-solicitudes | `ms-solicitudes-estado` | `solicitudId` | RDS Solicitudes |
| `mesatech.catalogo.prioridad` | ms-catalogo | `ms-catalogo-prioridad` | `prioridadId` | RDS Catálogo |
| `mesatech.eventos.rechazados` | ambos (rechazos) | — | la del evento original | — |

**Por qué esa key.** Kafka asigna partición por `hash(key)`. Con el id de la
entidad como key, todos los eventos de la misma solicitud caen en la misma
partición y conservan el orden, que es lo que permite ver dos cambios de estado
sucesivos con offsets crecientes. Sin key el reparto sería round robin y una
solicitud podría registrarse como resuelta antes de registrarse como en proceso.

### Las tres reglas de negocio

| Regla | Dónde vive | Resultado A | Resultado B |
|---|---|---|---|
| Atención preferente | ms-solicitudes | `prioridadNivel ≤ 2` → `ATENCION_PREFERENTE` | `ATENCION_NORMAL` |
| Salida de atención | ms-solicitudes | `RESUELTA` o `CERRADA` → `SALIO_DE_ATENCION` | `CONTINUA_EN_SEGUIMIENTO` |
| Corrección de formato | ms-catalogo | solo mayúsculas o espacios → `CORRECCION_FORMATO` | `REQUIERE_REVISION` |

El contrato completo de los eventos está en
[`docs/CONTRATO-EVENTOS-KAFKA.md`](docs/CONTRATO-EVENTOS-KAFKA.md).

### Validación y rechazo

El listener recibe el **DTO tipado** y lo valida con `@Valid` **antes** de
aplicar la regla. Un evento que infringe el contrato no produce escritura de
negocio: se registra el campo y el motivo en el log y el mensaje se reenvía a
`mesatech.eventos.rechazados` conservando su key.

Dos clases de fallo tratadas distinto, a propósito:

- **Dato inválido** — no se reintenta nunca. Reintentar un payload inválido no
  lo mejora, solo genera un bucle.
- **Fallo transitorio** — reintento acotado: dos intentos separados por dos
  segundos.

Los seis archivos JSON de prueba están en [`docs/eventos/`](docs/eventos/), con
un válido y un inválido por tópico. Cada inválido viola **un tipo distinto** de
restricción: rango de negocio, dominio del campo y obligatoriedad.

---

## 3. Inventario de recursos

| Rol | Instancia | Tipo | Escucha |
|---|---|---|---|
| Frontend | `mesatech-ec2-react` | t3.small | 443 |
| BFF | `mesatech-ec2-bff` | t3.small | 8080 |
| Catálogo | `mesatech-ec2-catalogo` | t3.small | 8082 |
| Solicitudes | `mesatech-ec2-solicitudes` | t3.small | 8081 |
| RabbitMQ | `mesatech-ec2-rabbitmq` | t3.small | 5672 · 15672 |
| Kafka | `mesatech-ec2-kafka` | t3.medium | 9092 · 8080 |

| Base de datos | Propietario | Usuario |
|---|---|---|
| `mesatech_catalogo` | ms-catalogo | `catalogo_admin` |
| `mesatech_solicitudes` | ms-solicitudes | `solicitudes_adm` |

Ambas PostgreSQL en `db.t4g.micro`, 20 GiB gp2, **sin acceso público**.

### Versiones

Ubuntu 24.04 LTS · Java 17 · Spring Boot 3.3.5 · Spring Kafka
Confluent Platform 7.9.0 (Kafka + ZooKeeper) · Kafka UI 0.7.2
RabbitMQ 4.1.8 · Docker 29.10.1 · Docker Compose v5.8.1 · React 18 con MSAL

> El material de la asignatura usa Spring Boot 4 con `spring-boot-starter-kafka`.
> Este proyecto está en Spring Boot 3.3.5, donde esa dependencia se llama
> `spring-kafka`. No son intercambiables.

---

## 4. Red y acceso

Los orígenes autorizados son **referencias a security groups**, no direcciones IP.
Eso convierte la separación entre servicios en una propiedad verificable de la red.

| Destino | Puerto | Origen autorizado | Por qué |
|---|---|---|---|
| React | 443 | `0.0.0.0/0` | Frontend público |
| BFF | 8080 | `0.0.0.0/0` | API Gateway no publica un rango de IP fijo |
| ms-catalogo | 8082 | SG del BFF | API interna, solo la consume el BFF |
| ms-solicitudes | 8081 | SG del BFF | API interna, solo la consume el BFF |
| Kafka | 9092 | SG de catálogo y solicitudes | Solo los microservicios producen y consumen |
| Kafka UI | 8080 | IP administrativa `/32` | Administración, no tráfico de aplicación |
| RabbitMQ AMQP | 5672 | SG de catálogo y solicitudes | Tráfico de mensajería por red privada |
| Panel RabbitMQ | 15672 | IP administrativa `/32` | Administración |
| Cada RDS | 5432 | SG de su microservicio | Solo su propietario |

El `advertised listener` externo de Kafka es la **IP privada** de su instancia:
el cliente se reconecta a la dirección que el broker anuncia, no a la que marcó.

---

## 5. Credenciales

Ningún valor real está en el repositorio. En las instancias viven en
`/etc/mesatech/*.env` con permisos `640` y dueño `root:mesatech`. El `.gitignore`
excluye `.env`, `*.env`, `.pem` y `.ppk`, con excepción explícita de los
`.env.example`.

---

## 6. Despliegue reproducible

### Infraestructura

```bash
# En AWS CloudShell, tras rellenar MI_IP
bash infra/aws/crear-infra-ep3.sh
```

Crea los ocho security groups con sus reglas y las seis instancias. Es
idempotente. Las dos RDS se crean aparte.

### Brokers

```bash
# EC2 RabbitMQ
cd infra/rabbitmq && cp env.example .env && nano .env
docker compose up -d

# EC2 Kafka
cd infra/kafka && cp env.example .env   # KAFKA_IP_PRIVADA = IP privada de esta EC2
docker compose up -d
./crear-topicos.sh                      # cuatro tópicos, tres particiones cada uno
```

### Microservicios

En cada EC2, compilando en la propia máquina:

```bash
sudo apt-get install -y openjdk-17-jdk maven git
git clone https://github.com/MatiasT1997/mesatech-cloud.git
cd mesatech-cloud/<modulo> && mvn -DskipTests package

sudo useradd -r -s /usr/sbin/nologin mesatech
sudo mkdir -p /opt/mesatech /etc/mesatech /var/log/mesatech
sudo cp target/*.jar /opt/mesatech/
# crear /etc/mesatech/<servicio>.env desde la plantilla, chmod 640
sudo systemctl enable --now mesatech-<servicio>
```

### API Gateway

```powershell
cd infra\api-gateway
.\generar-openapi.ps1 -BffIp <IP pública del BFF>
# Importar mesatech-api-openapi-final.yaml, sobrescribiendo
```

---

## 7. Operación

### Medir el consumer lag

```bash
cd infra/kafka
./medir-lag.sh "antes-del-lote"
./medir-lag.sh "con-eventos-pendientes"
./medir-lag.sh "despues-de-la-recuperacion"
```

El lag por partición es `LOG-END-OFFSET` menos `CURRENT-OFFSET`; el total del
grupo es la suma de sus tres particiones.

### Reproducir el incidente

```bash
# Pausar el consumo sin detener la aplicación: la API sigue aceptando solicitudes
curl -X POST http://localhost:8081/internal/operacion/consumo/creadas/pausar
curl -X POST "http://localhost:8081/internal/operacion/lote?n=300&categoriaId=1"
curl -X POST http://localhost:8081/internal/operacion/consumo/creadas/reanudar
```

### Reconstruir un caso desde el log

```bash
grep '"eventId":"<uuid>"' /var/log/mesatech/operacion.jsonl
curl http://localhost:8081/internal/operacion/eventos/<uuid>
```

El archivo `operacion.jsonl` registra por cada evento: fecha UTC, nivel,
servicio, grupo, tópico, partición, offset, key, eventId y resultado. No
contiene tokens, contraseñas ni datos personales.

---

## 8. Estructura del repositorio

```
frontend/          React 18 con MSAL
bff/               Spring Boot: valida el JWT, autoriza y orquesta
ms-catalogo/       Categorías y prioridades · publica en RabbitMQ y Kafka
ms-solicitudes/    Solicitudes, estados e historial · produce y consume en Kafka
infra/
  aws/             Script de creación de la infraestructura
  kafka/           compose.yaml, crear-topicos.sh, medir-lag.sh
  rabbitmq/        compose.yaml y plantilla de variables
  api-gateway/     OpenAPI parametrizado y generador
  ec2-*/           Unidades systemd y plantillas .env por máquina
docs/
  CONTRATO-EVENTOS-KAFKA.md
  eventos/         Seis JSON: válido e inválido por tópico
  sql/             Esquemas de ambas bases
  evidencias-ep2/  Capturas de la entrega anterior
entregables/       Informes y presentaciones
```

---

## 9. Fuera de alcance

Por indicación de la evaluación: Amazon MQ, MSK, Kubernetes, ECS, EKS, Lambda,
infraestructura como código, CI/CD, alta disponibilidad y observabilidad
avanzada. Tampoco se implementan patrón outbox, transacciones distribuidas,
idempotencia completa ni dead letter queue con política de reintentos.

Lo que sí hay son **mitigaciones documentadas**: el `eventId` es único en las
tablas de seguimiento, de modo que una reentrega actualiza en lugar de duplicar.
Es una mitigación, no una garantía de procesamiento exactamente una vez.

## 10. Mejoras futuras

- **Patrón outbox**, para que la escritura y la publicación dejen de poder divergir
- **Dead letter queue** con límite de reintentos y reproceso manual
- Eventos de actualización y baja, no solo de creación
- Replicar el catálogo de prioridades por evento, como ya se hace con las categorías
- **VPC Link** con subredes privadas, para no exponer el 8080 a Internet
- Frontend con HTTPS y dominio propio, con certificado válido
- Clúster Kafka de varios brokers con replicación mayor que 1
- CI/CD que compile y despliegue sin intervención manual
