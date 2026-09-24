export const ESTADOS = ["CREADA", "ASIGNADA", "EN_PROCESO", "RESUELTA", "CERRADA", "CANCELADA"];

/** Transiciones que ofrece la UI (el backend igual valida la regla). */
export const SIGUIENTES = {
  CREADA: ["ASIGNADA", "CANCELADA"],
  ASIGNADA: ["EN_PROCESO", "CANCELADA"],
  EN_PROCESO: ["RESUELTA", "CANCELADA"],
  RESUELTA: ["CERRADA", "EN_PROCESO"],
  CERRADA: [],
  CANCELADA: [],
};

export function Estado({ valor }) {
  return <span className={`estado estado-${valor}`}>{valor?.replace("_", " ")}</span>;
}

export function Alerta({ error, ok }) {
  if (error) {
    return (
      <div className="alerta error">
        {error.status ? <strong>HTTP {error.status}: </strong> : null}
        {error.message}
      </div>
    );
  }
  if (ok) return <div className="alerta ok">{ok}</div>;
  return null;
}

export function fecha(iso) {
  return iso ? new Date(iso).toLocaleString("es-CL") : "";
}
