import { useCallback, useEffect, useState } from "react";
import { useMsal } from "@azure/msal-react";
import { api } from "../api";
import { Alerta } from "./comunes";

/**
 * Todos pueden ver el catalogo. Los controles de edicion solo se muestran al
 * Administrador, pero la proteccion real esta en el BFF: un no-admin recibe 403.
 * Para demostrarlo, "Probar sin permiso" intenta crear aunque no sea admin.
 */
export default function Catalogo({ esAdmin }) {
  const { instance } = useMsal();
  const [catalogo, setCatalogo] = useState({ categorias: [], prioridades: [] });
  // EP2: copia local que vive en RDS Solicitudes y que llego por RabbitMQ.
  const [disponibles, setDisponibles] = useState([]);
  const [cat, setCat] = useState({ nombre: "", descripcion: "" });
  const [pri, setPri] = useState({ nombre: "", nivel: 3, slaHoras: 24 });
  // EP3: nombre que el administrador esta escribiendo para cada prioridad.
  const [renombres, setRenombres] = useState({});
  const [error, setError] = useState(null);
  const [ok, setOk] = useState(null);

  const cargar = useCallback(() => {
    // Original: RDS Catalogo, a traves del microservicio propietario.
    api(instance, "GET", "/v1/catalogo").then(setCatalogo).catch(setError);
    // Copia: RDS Solicitudes. Llega por la cola, con un pequeno retraso.
    api(instance, "GET", "/v1/categorias-disponibles")
      .then((d) => setDisponibles(Array.isArray(d) ? d : []))
      .catch(() => setDisponibles([]));
  }, [instance]);

  /** Una categoria esta sincronizada cuando su evento ya fue consumido. */
  const sincronizada = (id) => disponibles.some((d) => d.categoriaId === id);
  useEffect(() => { cargar(); }, [cargar]);

  const ejecutar = async (metodo, ruta, body, mensaje) => {
    setError(null);
    setOk(null);
    try {
      await api(instance, metodo, ruta, body);
      setOk(mensaje);
      cargar();
      return true;
    } catch (e) {
      setError(e);
      return false;
    }
  };

  const crearCategoria = async (e) => {
    e.preventDefault();
    if (await ejecutar("POST", "/v1/catalogo/categorias", cat, "Categoría creada")) {
      setCat({ nombre: "", descripcion: "" });
    }
  };

  const crearPrioridad = async (e) => {
    e.preventDefault();
    const body = { ...pri, nivel: Number(pri.nivel), slaHoras: Number(pri.slaHoras) };
    if (await ejecutar("POST", "/v1/catalogo/prioridades", body, "Prioridad creada")) {
      setPri({ nombre: "", nivel: 3, slaHoras: 24 });
    }
  };

  /**
   * EP3 - regla 3. Al guardar un nombre distinto, ms-catalogo publica el evento
   * prioridad.renombrada y su consumidor decide si el cambio es solo de formato
   * o si necesita revision. El resultado aparece en la pestana Seguimiento.
   */
  const renombrarPrioridad = async (p) => {
    const nombre = renombres[p.id];
    if (nombre === undefined || nombre === p.nombre) {
      setError(null);
      setOk("El nombre no cambió: no se publica evento.");
      return;
    }
    const hecho = await ejecutar("PUT", `/v1/catalogo/prioridades/${p.id}`,
      { ...p, nombre }, `Prioridad #${p.id} renombrada. Revisa la pestaña Seguimiento.`);
    if (hecho) setRenombres({ ...renombres, [p.id]: undefined });
  };

  const toggleCategoria = (c) =>
    ejecutar("PUT", `/v1/catalogo/categorias/${c.id}`, { ...c, activa: !c.activa },
      `Categoría ${c.activa ? "desactivada" : "activada"}`);

  return (
    <div className="grid">
      <section className="card ancho">
        <div className="fila">
          <h3>Catálogo</h3>
          <button className="btn chico" onClick={cargar}>Actualizar</button>
          {!esAdmin && (
            <button className="btn chico peligro"
              onClick={() => ejecutar("POST", "/v1/catalogo/categorias",
                { nombre: "Prueba sin permiso" }, "¡No debería llegar aquí!")}>
              Probar crear sin permiso (espera 403)
            </button>
          )}
        </div>
        <Alerta error={error} ok={ok} />

        <h4>Categorías</h4>
        <p className="muted">
          La columna <strong>En Solicitudes</strong> indica si la copia local ya llegó por
          la cola de RabbitMQ. Hasta que aparezca sincronizada, la categoría no se puede
          usar para registrar una solicitud.
        </p>
        <table>
          <thead><tr><th>#</th><th>Nombre</th><th>Descripción</th><th>Activa</th><th>En Solicitudes</th>{esAdmin && <th>Acciones</th>}</tr></thead>
          <tbody>
            {catalogo.categorias.map((c) => (
              <tr key={c.id}>
                <td>{c.id}</td><td>{c.nombre}</td><td>{c.descripcion}</td><td>{c.activa ? "Sí" : "No"}</td>
                <td>
                  {sincronizada(c.id)
                    ? <span className="chip ok">Sincronizada</span>
                    : <span className="chip pendiente">Pendiente del evento</span>}
                </td>
                {esAdmin && (
                  <td>
                    <button className="btn chico" onClick={() => toggleCategoria(c)}>
                      {c.activa ? "Desactivar" : "Activar"}
                    </button>
                    <button className="btn chico peligro"
                      onClick={() => ejecutar("DELETE", `/v1/catalogo/categorias/${c.id}`, undefined, "Categoría eliminada")}>
                      Eliminar
                    </button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>

        <h4>Prioridades</h4>
        <p className="muted">
          EP3: al guardar un nombre distinto, Catálogo publica el evento de renombre en
          Kafka. Un cambio que solo altera mayúsculas o espacios se marca como corrección
          de formato; cualquier otro queda para revisión. El resultado se ve en la
          pestaña <strong>Seguimiento</strong>.
        </p>
        <table>
          <thead><tr><th>#</th><th>Nombre</th><th>Nivel</th><th>SLA (h)</th>{esAdmin && <th>Acciones</th>}</tr></thead>
          <tbody>
            {catalogo.prioridades.map((p) => (
              <tr key={p.id}>
                <td>{p.id}</td><td>{p.nombre}</td><td>{p.nivel}</td><td>{p.slaHoras}</td>
                {esAdmin && (
                  <td className="acciones">
                    <input value={renombres[p.id] ?? p.nombre}
                      title="Cambia el nombre y guarda: publica el evento de renombre"
                      onChange={(e) => setRenombres({ ...renombres, [p.id]: e.target.value })} />
                    <div>
                      <button className="btn chico" onClick={() => renombrarPrioridad(p)}>
                        Guardar nombre
                      </button>
                      <button className="btn chico peligro"
                        onClick={() => ejecutar("DELETE", `/v1/catalogo/prioridades/${p.id}`, undefined, "Prioridad eliminada")}>
                        Eliminar
                      </button>
                    </div>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      {esAdmin && (
        <section className="card">
          <h3>Nueva categoría</h3>
          <form onSubmit={crearCategoria} className="formulario">
            <label>Nombre<input required value={cat.nombre}
              onChange={(e) => setCat({ ...cat, nombre: e.target.value })} /></label>
            <label>Descripción<input value={cat.descripcion}
              onChange={(e) => setCat({ ...cat, descripcion: e.target.value })} /></label>
            <button className="btn" type="submit">Crear categoría</button>
          </form>

          <h3>Nueva prioridad</h3>
          <form onSubmit={crearPrioridad} className="formulario">
            <label>Nombre<input required value={pri.nombre}
              onChange={(e) => setPri({ ...pri, nombre: e.target.value })} /></label>
            <label>Nivel (1 = más urgente)<input type="number" min={1} max={10} required value={pri.nivel}
              onChange={(e) => setPri({ ...pri, nivel: e.target.value })} /></label>
            <label>SLA en horas<input type="number" min={1} value={pri.slaHoras}
              onChange={(e) => setPri({ ...pri, slaHoras: e.target.value })} /></label>
            <button className="btn" type="submit">Crear prioridad</button>
          </form>
        </section>
      )}
    </div>
  );
}
