import { useCallback, useEffect, useState } from "react";
import { useMsal } from "@azure/msal-react";
import { api } from "../api";
import { Alerta, fecha } from "./comunes";

/**
 * EP3: lo que las reglas de negocio escribieron en los dos RDS despues de
 * consumir sus eventos de Kafka.
 *
 * Cada fila muestra el topico, la particion, el offset y la key con los que
 * llego el mensaje, y la decision que tomo la regla. Esas coordenadas son las
 * mismas que se ven en Kafka UI: sirven para enlazar lo que muestra el broker
 * con lo que quedo guardado en la base de datos del servicio propietario.
 */
export default function Seguimiento() {
  const { instance } = useMsal();
  const [datos, setDatos] = useState(null);
  const [error, setError] = useState(null);
  const [auto, setAuto] = useState(true);

  const cargar = useCallback(() => {
    api(instance, "GET", "/v1/seguimiento?limite=25")
      .then((d) => { setDatos(d); setError(null); })
      .catch(setError);
  }, [instance]);

  useEffect(() => { cargar(); }, [cargar]);
  useEffect(() => {
    if (!auto) return undefined;
    const id = setInterval(cargar, 4000);
    return () => clearInterval(id);
  }, [auto, cargar]);

  const solicitudes = datos?.solicitudes ?? [];
  const prioridades = datos?.prioridades ?? [];

  return (
    <div className="grid">
      <section className="card ancho">
        <div className="fila">
          <h3>Seguimiento por eventos de Kafka</h3>
          <div className="selector">
            <label className="check">
              <input type="checkbox" checked={auto} onChange={(e) => setAuto(e.target.checked)} />
              Actualizar solo
            </label>
            <button className="btn secundario" onClick={cargar}>Actualizar</button>
          </div>
        </div>
        <Alerta error={error} />
        <p className="muted">
          Cada fila es el resultado de una regla aplicada a un evento consumido. El
          topico, la particion, el offset y la key son los mismos que muestra Kafka UI.
        </p>

        <Consumo titulo="ms-solicitudes" estado={datos?.consumoSolicitudes} />
        <Consumo titulo="ms-catalogo" estado={datos?.consumoCatalogo} />
      </section>

      <section className="card ancho">
        <h4>Solicitudes · reglas 1 y 2 · RDS Solicitudes</h4>
        <table>
          <thead>
            <tr>
              <th>Procesado</th><th>Solicitud</th><th>Evento</th><th>Decisión</th>
              <th>Detalle</th><th>Tópico</th><th>Part.</th><th>Offset</th><th>Key</th><th>eventId</th>
            </tr>
          </thead>
          <tbody>
            {solicitudes.map((s) => (
              <tr key={s.eventId}>
                <td>{fecha(s.procesadoEn)}</td>
                <td>#{s.solicitudId}</td>
                <td className="muted">{s.tipoEvento}</td>
                <td><Decision valor={s.decision} /></td>
                <td className="muted">
                  {s.estadoAnterior ? `${s.estadoAnterior} → ${s.estadoNuevo}` : s.detalle}
                </td>
                <td className="muted">{s.topico}</td>
                <td><strong>{s.particion}</strong></td>
                <td>{s.offsetKafka}</td>
                <td>{s.mensajeKey}</td>
                <td className="muted mono">{corto(s.eventId)}</td>
              </tr>
            ))}
            {solicitudes.length === 0 && (
              <tr><td colSpan={10}>Todavía no hay eventos procesados.</td></tr>
            )}
          </tbody>
        </table>
      </section>

      <section className="card ancho">
        <h4>Prioridades · regla 3 · RDS Catálogo</h4>
        <table>
          <thead>
            <tr>
              <th>Procesado</th><th>Prioridad</th><th>Cambio</th><th>Decisión</th>
              <th>Tópico</th><th>Part.</th><th>Offset</th><th>Key</th><th>eventId</th>
            </tr>
          </thead>
          <tbody>
            {prioridades.map((p) => (
              <tr key={p.eventId}>
                <td>{fecha(p.procesadoEn)}</td>
                <td>#{p.prioridadId}</td>
                <td className="muted">{p.nombreAnterior} → {p.nombreNuevo}</td>
                <td><Decision valor={p.decision} /></td>
                <td className="muted">{p.topico}</td>
                <td><strong>{p.particion}</strong></td>
                <td>{p.offsetKafka}</td>
                <td>{p.mensajeKey}</td>
                <td className="muted mono">{corto(p.eventId)}</td>
              </tr>
            ))}
            {prioridades.length === 0 && (
              <tr><td colSpan={9}>Todavía no hay renombres de prioridad.</td></tr>
            )}
          </tbody>
        </table>
      </section>
    </div>
  );
}

/** Estado de los listeners: sirve para mostrar el incidente de consumer lag. */
function Consumo({ titulo, estado }) {
  if (!Array.isArray(estado) || estado.length === 0) return null;
  return (
    <p className="muted">
      <strong>{titulo}:</strong>{" "}
      {estado.map((c) => (
        <span key={c.listener} className={c.pausado ? "chip pendiente" : "chip ok"}>
          {c.listener} {c.pausado ? "pausado" : "consumiendo"}
        </span>
      ))}
    </p>
  );
}

const PREFERENTES = ["ATENCION_PREFERENTE", "SALIO_DE_ATENCION", "REQUIERE_REVISION"];

function Decision({ valor }) {
  const clase = PREFERENTES.includes(valor) ? "chip pendiente" : "chip ok";
  return <span className={clase}>{valor?.replaceAll("_", " ")}</span>;
}

const corto = (id) => (id ? `${id.slice(0, 8)}…` : "");
