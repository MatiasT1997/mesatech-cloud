# Contrato del evento — `categoria.creada`

Documento de referencia del único evento que circula entre los microservicios
de MesaTech Cloud en la EP2.

---

## 1. Identificación

| | |
|---|---|
| **Nombre del evento** | `categoria.creada` |
| **Produce** | `ms-catalogo` (EC2 A) — usuario AMQP `catalogo_publicador` |
| **Consume** | `ms-solicitudes` (EC2 B) — usuario AMQP `solicitudes_consumidor` |
| **Virtual host** | `mesatech` |
| **Exchange** | `catalogo.exchange` · tipo `direct` · durable |
| **Routing key** | `categoria.creada` |
| **Cola** | `solicitudes.catalogo.queue` · classic · durable |
| **Formato** | JSON, `content_type: application/json`, UTF-8 |
| **Entrega** | `delivery_mode: 2` (persistente) |

Un exchange de tipo `direct` exige coincidencia **exacta** entre la routing key
del mensaje y la del binding. Es la opción correcta aquí porque hay un único
tipo de evento y un único destino; un `topic` añadiría flexibilidad que este
caso no necesita.

## 2. Estructura del mensaje

| Campo | Tipo | Obligatorio | Descripción |
|---|---|---|---|
| `eventId` | string (UUID v4) | sí | Identificador único de **este** evento. Permite trazar la petición HTTP, el mensaje y la fila escrita por el consumidor |
| `tipoEvento` | string | sí | Nombre del hecho de negocio en pasado: `categoria.creada` |
| `fechaEvento` | string (ISO-8601 UTC) | sí | Instante en que el publicador emitió el evento |
| `categoriaId` | number | sí | **Id original** de la categoría en RDS Catálogo |
| `nombre` | string | sí | Nombre de la categoría |
| `descripcion` | string | no | Descripción, para que la copia local sea utilizable |
| `activa` | boolean | no | Si la categoría está habilitada |

### Ejemplo real

```json
{
  "eventId": "30d0d2e7-7424-4e4a-a0f3-6f7c2730b466",
  "tipoEvento": "categoria.creada",
  "fechaEvento": "2026-11-05T00:20:31.838516Z",
  "categoriaId": 5,
  "nombre": "Telefonia IP",
  "descripcion": "Anexos, softphone y centrales",
  "activa": true
}
```

## 3. Sobre `categoriaId`

Es el campo que sostiene la relación entre los dos servicios. En
`ms-solicitudes` se usa como **clave primaria** de la tabla
`categorias_catalogo`, no como columna secundaria junto a un id autogenerado.

Dos consecuencias:

- La referencia al registro de origen nunca se pierde.
- Una reentrega del mismo evento actualiza la fila en lugar de duplicarla.
  Esto **no** es una garantía de procesamiento exactamente una vez; solo evita
  el duplicado en el caso simple de reentrega del mismo mensaje.

## 4. Garantías y límites

**Lo que el publicador garantiza.** Espera la confirmación del broker antes de
responder. Distingue dos señales distintas:

- `confirm` — RabbitMQ aceptó el mensaje y lo persistió.
- `returned` — el exchange no encontró cola para la routing key (`mandatory`).

Si no llega confirmación en 10 segundos, el publicador lanza una excepción.

**Lo que el publicador NO garantiza.** Que el consumidor haya procesado el
evento. Son sistemas distintos: la confirmación del broker no dice nada sobre
lo que ocurra después.

**Lo que el consumidor garantiza.** El modo de confirmación es `auto` en Spring
AMQP, lo que significa que el `ack` se envía **solo si el método del listener
termina sin excepción**, es decir, después de que la copia quedó escrita en RDS
Solicitudes. Si el guardado falla, la excepción se propaga y el mensaje vuelve
a la cola.

**Operaciones no atómicas.** Escribir en RDS Catálogo y publicar en RabbitMQ
son dos operaciones separadas y la transacción de base de datos no cubre al
broker. Si la primera funciona y la segunda no, la categoría **queda guardada**
y no existe copia local. La API responde `502 Bad Gateway` diciéndolo de forma
explícita, en lugar de simular una reversión que no ocurrió.

## 5. Fuera de alcance

Por indicación de la evaluación, no se implementan patrón outbox,
transacciones distribuidas, idempotencia completa, dead letter queue ni
políticas avanzadas de reintento. Se documenta su ausencia de forma consciente.
