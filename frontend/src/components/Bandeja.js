import { useCallback, useEffect, useState } from "react";
import { useMsal } from "@azure/msal-react";
import { api } from "../api";
import { Alerta, ESTADOS, Estado, SIGUIENTES, fecha } from "./comunes";
import Historial from "./Historial";

/** Vista de Operador / Administrador: todas las solicitudes y cambio de estado. */
export default function Bandeja({ esAdmin }) {
  const { instance } = useMsal();
  const [filtro, setFiltro] = useState("");
  const [asignadasAMi, setAsignadasAMi] = useState(false);
  const [lista, setLista] = useState([]);
  const [catalogo, setCatalogo] = useState({ categorias: [], prioridades: [] });
  const [comentarios, setComentarios] = useState({});
  const [error, setError] = useState(null);
  const [ok, setOk] = useState(null);
  const [verHistorial, setVerHistorial] = useState(null);

  const cargar = useCallback(async () => {
    setError(null);
    const params = new URLSearchParams();
    if (filtro) params.set("estado", filtro);
    if (asignadasAMi) params.set("asignadasAMi", "true");
    try {
      setLista(await api(instance, "GET", `/v1/solicitudes?${params}`));
    } catch (e) {
      setError(e);
    }
  }, [instance, filtro, asignadasAMi]);

  useEffect(() => { cargar(); }, [cargar]);
  useEffect(() => {
    api(instance, "GET", "/v1/catalogo").then(setCatalogo).catch(() => {});
  }, [instance]);

  const cambiar = async (id, estado) => {
    setError(null);
    setOk(null);
    try {
      await api(instance, "PATCH", `/v1/solicitudes/${id}/estado`, {
        estado,
        comentario: comentarios[id] || "",
      });
      setOk(`Solicitud #${id} → ${estado}`);
      setComentarios({ ...comentarios, [id]: "" });
      cargar();
    } catch (e) {
      setError(e);
    }
  };

  const nombre = (l, id) => l.find((x) => x.id === id)?.nombre ?? id;

  return (
    <section className="card ancho">
      <div className="fila">
        <h3>Bandeja de atención {esAdmin ? "(vista global)" : ""}</h3>
        <div className="selector">
          <select value={filtro} onChange={(e) => setFiltro(e.target.value)}>
            <option value="">Todos los estados</option>
            {ESTADOS.map((e) => <option key={e} value={e}>{e}</option>)}
          </select>
          <label className="check">
            <input type="checkbox" checked={asignadasAMi} disabled={!!filtro}
              onChange={(e) => setAsignadasAMi(e.target.checked)} />
            Asignadas a mí
          </label>
          <button className="btn secundario" onClick={cargar}>Actualizar</button>
        </div>
      </div>
      <Alerta error={error} ok={ok} />

      <table>
        <thead>
          <tr><th>#</th><th>Título</th><th>Solicitante</th><th>Categoría</th><th>Prioridad</th><th>Estado</th><th>Operador</th><th>Acción</th></tr>
        </thead>
        <tbody>
          {lista.map((s) => (
            <tr key={s.id}>
              <td>{s.id}</td>
              <td>
                <strong>{s.titulo}</strong>
                <div className="muted">{s.descripcion}</div>
                <div className="muted">{fecha(s.fechaCreacion)}</div>
              </td>
              <td>{s.solicitanteNombre}<div className="muted">{s.solicitanteEmail}</div></td>
              <td>{nombre(catalogo.categorias, s.categoriaId)}</td>
              <td>{nombre(catalogo.prioridades, s.prioridadId)}</td>
              <td><Estado valor={s.estado} /></td>
              <td>{s.operadorNombre || "—"}</td>
              <td className="acciones">
                <input placeholder="Atención realizada / comentario"
                  value={comentarios[s.id] || ""}
                  onChange={(e) => setComentarios({ ...comentarios, [s.id]: e.target.value })} />
                <div>
                  {SIGUIENTES[s.estado].map((e) => (
                    <button key={e} className="btn chico" onClick={() => cambiar(s.id, e)}>{e}</button>
                  ))}
                  {/* Boton para demostrar la regla de negocio: resolver sin estar EN_PROCESO */}
                  {s.estado !== "EN_PROCESO" && !SIGUIENTES[s.estado].includes("RESUELTA") && (
                    <button className="btn chico peligro" title="Prueba de regla inválida"
                      onClick={() => cambiar(s.id, "RESUELTA")}>RESUELTA (inválido)</button>
                  )}
                  <button className="link" onClick={() => setVerHistorial(s.id)}>Historial</button>
                </div>
              </td>
            </tr>
          ))}
          {lista.length === 0 && <tr><td colSpan={8}>Sin solicitudes.</td></tr>}
        </tbody>
      </table>
      {verHistorial && <Historial id={verHistorial} onCerrar={() => setVerHistorial(null)} />}
    </section>
  );
}
