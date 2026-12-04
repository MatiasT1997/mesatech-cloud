# Contrato de eventos Kafka · MesaTech Cloud EP3

Este documento fija la topología, las keys, los contratos JSON y las reglas de
negocio. Es la referencia para el informe y para la defensa individual.

## 1. Topología

Cuatro tópicos, **tres particiones cada uno**, factor de replicación 1 (broker
único). Los tres primeros son de negocio; el cuarto recibe los eventos
rechazados por validación.

| Tópico | Productor | Consumidor (grupo) | Key | RDS donde se escribe |
|---|---|---|---|---|
| `mesatech.solicitudes.creadas` | ms-solicitudes | `ms-solicitudes-creadas` | `solicitudId` | RDS Solicitudes |
| `mesatech.solicitudes.estado` | ms-solicitudes | `ms-solicitudes-estado` | `solicitudId` | RDS Solicitudes |
| `mesatech.catalogo.prioridad` | ms-catalogo | `ms-catalogo-prioridad` | `prioridadId` | RDS Catálogo |
| `mesatech.eventos.rechazados` | ambos (DLT) | — | la del evento original | — |

Cada evento lo origina la **operación de negocio real** en el servicio
propietario del dato: crear una solicitud, cambiarle el estado, renombrar una
prioridad. No hay endpoints que publiquen eventos sintéticos.

### Por qué esa key

La key es el identificador de la entidad afectada. Kafka asigna partición por
`hash(key) % nº particiones`, de modo que:

- Todos los eventos de la **misma solicitud** caen en la **misma partición**.
- Dentro de una partición, Kafka garantiza orden. Por lo tanto dos cambios de
  estado sucesivos de la misma solicitud se consumen en el orden en que
  ocurrieron, con offsets crecientes.
- Entidades distintas se reparten entre las tres particiones, lo que permite
  consumir en paralelo.

Sin key, Kafka reparte por round robin y se pierde el orden por entidad: una
solicitud podría pasar a RESUELTA antes de registrarse su paso a EN_PROCESO.
Ese es el motivo de la elección, y es lo que hay que poder decir en la defensa.

## 2. Contratos JSON

Campos comunes a los tres eventos (sobre de trazabilidad):

| Campo | Tipo | Validación | Para qué |
|---|---|---|---|
| `eventId` | UUID | obligatorio, formato UUID | Identifica el evento. Es la llave de búsqueda en el log |
| `tipoEvento` | string | obligatorio, valor fijo del tópico | Identifica el hecho de negocio |
| `ocurridoEn` | ISO-8601 UTC | obligatorio, no futuro | Momento de la operación |
| `origen` | string | obligatorio | Servicio que lo emitió |

### 2.1 `solicitud.creada`

| Campo | Tipo | Validación |
|---|---|---|
| `solicitudId` | number | obligatorio, positivo |
| `titulo` | string | obligatorio, ≤ 120 |
| `categoriaId` | number | obligatorio, positivo |
| `prioridadId` | number | obligatorio, positivo |
| `prioridadNombre` | string | obligatorio, ≤ 40 |
| `prioridadNivel` | number | obligatorio, **entre 1 y 10** |
| `solicitanteId` | string | obligatorio, ≤ 64 |

`prioridadNivel` viaja en el evento porque la regla se aplica en el consumidor y
este no puede consultar el RDS de Catálogo: el dato tiene que venir en el
contrato. Es la misma frontera que ya se defendió en la EP2.

### 2.2 `solicitud.estado-cambiado`

| Campo | Tipo | Validación |
|---|---|---|
| `solicitudId` | number | obligatorio, positivo |
| `estadoAnterior` | string | **dominio**: CREADA, ASIGNADA, EN_PROCESO, RESUELTA, CERRADA, CANCELADA |
| `estadoNuevo` | string | obligatorio, mismo dominio |
| `comentario` | string | opcional, ≤ 1000 |
| `usuarioId` | string | obligatorio, ≤ 64 |

Los estados viajan como texto con `@Pattern`, no como enum. Así un valor fuera
del dominio falla en **validación** y se puede mostrar el campo y el motivo; si
fuera un enum, Jackson reventaría antes, en deserialización, y el rechazo sería
menos explicable.

### 2.3 `prioridad.renombrada`

| Campo | Tipo | Validación |
|---|---|---|
| `prioridadId` | number | obligatorio, positivo |
| `nombreAnterior` | string | obligatorio, ≤ 40 |
| `nombreNuevo` | string | **obligatorio no vacío**, ≤ 40 |
| `nivel` | number | obligatorio, entre 1 y 10 |
| `usuarioId` | string | obligatorio, ≤ 64 |

## 3. Las tres reglas de negocio

Cada regla vive en un `@Service` del consumidor y persiste su resultado en el
RDS propietario. Cada una tiene exactamente dos resultados posibles, y los dos
se prueban con datos identificables.

### Regla 1 — Atención preferente (ms-solicitudes)

```
prioridadNivel <= 2   ->  ATENCION_PREFERENTE
prioridadNivel >= 3   ->  ATENCION_NORMAL
```

El catálogo sembrado es Critica (1), Alta (2), Media (3), Baja (4). El corte en
2 traduce "prioridad alta" del enunciado a los dos niveles que la mesa trata de
forma preferente.

### Regla 2 — Salida de atención (ms-solicitudes)

```
estadoNuevo en {RESUELTA, CERRADA}  ->  SALIO_DE_ATENCION
cualquier otro estado válido        ->  CONTINUA_EN_SEGUIMIENTO
```

La fila guarda `estadoAnterior` y `estadoNuevo`, de modo que la transición es
identificable sin consultar otra tabla.

### Regla 3 — Corrección de formato (ms-catalogo)

```
normalizar(nombreAnterior) == normalizar(nombreNuevo)  ->  CORRECCION_FORMATO
distinto                                               ->  REQUIERE_REVISION
```

donde `normalizar` pasa a minúsculas, recorta los extremos y colapsa los
espacios internos. "Alta" → "  ALTA " es corrección de formato; "Alta" →
"Urgente" requiere revisión del catálogo.

## 4. Validación y rechazo

El listener recibe el **DTO tipado** y lo valida con `@Valid` antes de llamar a
la regla. El resultado:

- **Evento válido** → se aplica la regla y se escribe la fila en el RDS.
- **Evento que infringe el contrato** → no hay escritura de negocio. Se registra
  en el log el `campo` y el `motivo`, y el evento se reenvía a
  `mesatech.eventos.rechazados` conservando su key.
- **Fallo transitorio** (base de datos caída) → reintento acotado con retroceso,
  dos reintentos; si persiste, al mismo tópico de rechazos con motivo distinto.

La distinción importa: un dato inválido no mejora por reintentarlo, y un fallo
transitorio no debería descartar el evento. Reintentar un payload inválido es
el error clásico que genera un bucle infinito.

## 5. Log operativo

Archivo `operacion.jsonl`, una línea JSON por registro:

```json
{"ts":"2026-12-04T18:22:11.482Z","nivel":"INFO","servicio":"ms-solicitudes",
 "grupo":"ms-solicitudes-creadas","topico":"mesatech.solicitudes.creadas",
 "particion":1,"offset":42,"key":"17","eventId":"a3f...","resultado":"PERSISTIDO",
 "detalle":"ATENCION_PREFERENTE"}
```

Se registra: el envío confirmado o fallido del productor, el éxito después de
guardar, y el rechazo con campo y motivo. No se escriben tokens, contraseñas ni
datos personales. La búsqueda por `eventId` permite reconstruir un caso
completo:

```
grep '"eventId":"a3f..."' operacion.jsonl
```
