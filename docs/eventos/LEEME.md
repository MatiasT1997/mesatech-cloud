# Archivos JSON del contrato · EP3

Dos archivos por tópico: uno válido y otro **JSON bien formado** que infringe el
contrato. Cada inválido viola **un tipo distinto** de restricción, a propósito:

| Archivo | Tópico | Campo | Restricción que infringe |
|---|---|---|---|
| `02-solicitud-creada-INVALIDO.json` | `mesatech.solicitudes.creadas` | `prioridadNivel` | **rango de negocio**: `@Max(10)` y vale 99 |
| `04-solicitud-estado-INVALIDO.json` | `mesatech.solicitudes.estado` | `estadoNuevo` | **dominio del campo**: `ARCHIVADA` no es un estado válido |
| `06-prioridad-renombrada-INVALIDO.json` | `mesatech.catalogo.prioridad` | `nombreNuevo` | **obligatoriedad**: `@NotBlank` y viene en blanco |

Los tres son JSON sintácticamente correcto: el fallo ocurre en la **validación
del DTO**, no en la deserialización. Por eso el log puede nombrar el campo y el
motivo.

Cada par válido/inválido comparte la misma **key** (`101`, `101` y `2`), de modo
que caen en la misma partición. Eso permite demostrar lo que pide la evaluación:
el inválido se rechaza sin efecto de negocio y **el siguiente válido con la misma
key sí se procesa**.

## Cómo enviarlos

Desde la EC2 del broker, enviando primero el inválido y después el válido:

```bash
# Tópico de creación
docker exec -i kafka kafka-console-producer \
  --bootstrap-server localhost:29092 \
  --topic mesatech.solicitudes.creadas \
  --property "parse.key=true" --property "key.separator=|" \
  <<< "101|$(cat 02-solicitud-creada-INVALIDO.json | tr -d '\n')"

docker exec -i kafka kafka-console-producer \
  --bootstrap-server localhost:29092 \
  --topic mesatech.solicitudes.creadas \
  --property "parse.key=true" --property "key.separator=|" \
  <<< "101|$(cat 01-solicitud-creada-VALIDO.json | tr -d '\n')"
```

Lo mismo para los otros dos tópicos cambiando el nombre y la key.

## Qué debe observarse

1. En `operacion.jsonl`, una línea con `"resultado":"RECHAZADO"` que nombra el
   `campo` y el `motivo`.
2. En `mesatech.eventos.rechazados`, el mensaje rechazado con su key original.
3. En el RDS propietario, **ninguna fila** para el `eventId` del inválido.
4. Inmediatamente después, la fila del evento válido con la misma key.
