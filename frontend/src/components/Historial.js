import { useEffect, useState } from "react";
import { useMsal } from "@azure/msal-react";
import { api } from "../api";
import { Alerta, Estado, fecha } from "./comunes";

export default function Historial({ id, onCerrar }) {
  const { instance } = useMsal();
  const [items, setItems] = useState([]);
  const [error, setError] = useState(null);

  useEffect(() => {
    api(instance, "GET", `/v1/solicitudes/${id}/historial`).then(setItems).catch(setError);
  }, [instance, id]);

  return (
    <section className="card ancho">
      <div className="fila">
        <h3>Historial de la solicitud #{id}</h3>
        <button className="btn secundario" onClick={onCerrar}>Cerrar</button>
      </div>
      <Alerta error={error} />
      <ul className="historial">
        {items.map((h) => (
          <li key={h.id}>
            <span className="muted">{fecha(h.fecha)}</span>{" "}
            {h.estadoAnterior && <><Estado valor={h.estadoAnterior} /> → </>}
            <Estado valor={h.estadoNuevo} /> — <strong>{h.usuarioNombre}</strong>
            {h.comentario && <div className="comentario">{h.comentario}</div>}
          </li>
        ))}
      </ul>
    </section>
  );
}
