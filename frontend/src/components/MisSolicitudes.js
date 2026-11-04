import { useCallback, useEffect, useState } from "react";
import { useMsal } from "@azure/msal-react";
import { api } from "../api";
import { Alerta, Estado, fecha } from "./comunes";
import Historial from "./Historial";

export default function MisSolicitudes() {
  const { instance } = useMsal();
  const [catalogo, setCatalogo] = useState({ categorias: [], prioridades: [] });
  // EP2: categorias disponibles = copia local en RDS Solicitudes, recibida por la cola.
  const [disponibles, setDisponibles] = useState([]);
  const [version, setVersion] = useState("v1");
  const [datos, setDatos] = useState(null);
  const [form, setForm] = useState({ titulo: "", descripcion: "", categoriaId: "", prioridadId: "" });
  const [error, setError] = useState(null);
  const [ok, setOk] = useState(null);
  const [verHistorial, setVerHistorial] = useState(null);

  const cargar = useCallback(async () => {
    setError(null);
    try {
      setDatos(await api(instance, "GET", `/${version}/solicitudes/mias`));
    } catch (e) {
      setError(e);
    }
  }, [instance, version]);

  useEffect(() => {
    // Las prioridades se siguen leyendo del catalogo original.
    api(instance, "GET", "/v1/catalogo").then(setCatalogo).catch(setError);
    // Las categorias, en cambio, salen de la copia local: son las unicas que
    // el microservicio de Solicitudes acepta al registrar una solicitud.
    api(instance, "GET", "/v1/categorias-disponibles")
      .then((d) => setDisponibles(Array.isArray(d) ? d : []))
      .catch(setError);
  }, [instance]);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const crear = async (e) => {
    e.preventDefault();
    setError(null);
    setOk(null);
    try {
      const nueva = await api(instance, "POST", "/v1/solicitudes", {
        ...form,
        categoriaId: Number(form.categoriaId),
        prioridadId: Number(form.prioridadId),
      });
      setOk(`Solicitud #${nueva.id} creada`);
      setForm({ titulo: "", descripcion: "", categoriaId: "", prioridadId: "" });
      cargar();
    } catch (err) {
      setError(err);
    }
  };

  const nombre = (lista, id) => lista.find((x) => x.id === id)?.nombre ?? id;

  // v1 devuelve un arreglo; v2 devuelve { version, resumen, solicitudes }
  const lista = version === "v1" ? datos || [] : datos?.solicitudes || [];

  return (
    <div className="grid">
      <section className="card">
        <h3>Nueva solicitud</h3>
        <form onSubmit={crear} className="formulario">
          <label>Título
            <input required maxLength={120} value={form.titulo}
              onChange={(e) => setForm({ ...form, titulo: e.target.value })} />
          </label>
          <label>Descripción
            <textarea required maxLength={2000} rows={4} value={form.descripcion}
              onChange={(e) => setForm({ ...form, descripcion: e.target.value })} />
          </label>
          <label>Categoría
            <select required value={form.categoriaId}
              onChange={(e) => setForm({ ...form, categoriaId: e.target.value })}>
              <option value="">Seleccione…</option>
              {disponibles.filter((c) => c.activa !== false).map((c) => (
                <option key={c.categoriaId} value={c.categoriaId}>{c.nombre}</option>
              ))}
            </select>
            <small className="muted">
              {disponibles.length} categoría(s) disponibles en este servicio. Una categoría
              recién creada aparece aquí cuando su evento se consume desde la cola.
            </small>
          </label>
          <label>Prioridad
            <select required value={form.prioridadId}
              onChange={(e) => setForm({ ...form, prioridadId: e.target.value })}>
              <option value="">Seleccione…</option>
              {catalogo.prioridades.map((p) => (
                <option key={p.id} value={p.id}>{p.nombre}</option>
              ))}
            </select>
          </label>
          <button className="btn" type="submit">Crear solicitud</button>
        </form>
        <Alerta ok={ok} />
      </section>

      <section className="card ancho">
        <div className="fila">
          <h3>Mis solicitudes</h3>
          <div className="selector">
            Versión API:
            {["v1", "v2"].map((v) => (
              <button key={v} className={version === v ? "tab activa" : "tab"}
                onClick={() => { setDatos(null); setVersion(v); }}>{v}</button>
            ))}
            <button className="btn secundario" onClick={cargar}>Actualizar</button>
          </div>
        </div>
        <Alerta error={error} />

        {version === "v2" && datos?.resumen && (
          <div className="resumen">
            Total: <strong>{datos.resumen.total}</strong>
            {Object.entries(datos.resumen.porEstado).map(([k, v]) => (
              <span key={k} className="chip">{k}: {v}</span>
            ))}
          </div>
        )}

        <table>
          <thead>
            <tr><th>#</th><th>Título</th><th>Categoría</th><th>Prioridad</th><th>Estado</th><th>Creada</th><th></th></tr>
          </thead>
          <tbody>
            {lista.map((s) => (
              <tr key={s.id}>
                <td>{s.id}</td>
                <td>{s.titulo}</td>
                <td>{version === "v1" ? nombre(catalogo.categorias, s.categoriaId) : s.categoria?.nombre}</td>
                <td>
                  {version === "v1"
                    ? nombre(catalogo.prioridades, s.prioridadId)
                    : `${s.prioridad?.nombre}${s.prioridad?.slaHoras ? ` (SLA ${s.prioridad.slaHoras} h)` : ""}`}
                </td>
                <td><Estado valor={s.estado} /></td>
                <td>{fecha(s.fechaCreacion)}</td>
                <td><button className="link" onClick={() => setVerHistorial(s.id)}>Historial</button></td>
              </tr>
            ))}
            {lista.length === 0 && <tr><td colSpan={7}>Sin solicitudes.</td></tr>}
          </tbody>
        </table>

        <details>
          <summary>Respuesta JSON ({version})</summary>
          <pre>{JSON.stringify(datos, null, 2)}</pre>
        </details>
      </section>

      {verHistorial && <Historial id={verHistorial} onCerrar={() => setVerHistorial(null)} />}
    </div>
  );
}
