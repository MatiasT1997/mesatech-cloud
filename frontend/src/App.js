import { useEffect, useState } from "react";
import {
  AuthenticatedTemplate,
  UnauthenticatedTemplate,
  useMsal,
} from "@azure/msal-react";
import { loginRequest } from "./authConfig";
import { decodificarJwt, obtenerAccessToken } from "./api";
import Encabezado from "./components/Encabezado";
import MisSolicitudes from "./components/MisSolicitudes";
import Bandeja from "./components/Bandeja";
import Catalogo from "./components/Catalogo";
import Seguimiento from "./components/Seguimiento";
import TokenInfo from "./components/TokenInfo";

export default function App() {
  return (
    <div className="app">
      <Encabezado />
      <main>
        <UnauthenticatedTemplate>
          <PantallaLogin />
        </UnauthenticatedTemplate>
        <AuthenticatedTemplate>
          <Principal />
        </AuthenticatedTemplate>
      </main>
    </div>
  );
}

function PantallaLogin() {
  const { instance } = useMsal();
  return (
    <section className="card centro">
      <h2>Bienvenido a MesaTech Cloud</h2>
      <p>No has iniciado sesión. Ingresa con tu cuenta de Microsoft Entra ID para crear y seguir tus solicitudes de soporte.</p>
      <button className="btn" onClick={() => instance.loginRedirect(loginRequest)}>
        Iniciar sesión con Microsoft
      </button>
    </section>
  );
}

function Principal() {
  const { instance } = useMsal();
  const [claims, setClaims] = useState(null);
  const [token, setToken] = useState(null);
  const [error, setError] = useState(null);
  const [tab, setTab] = useState("mias");

  useEffect(() => {
    obtenerAccessToken(instance)
      .then((t) => {
        setToken(t);
        setClaims(decodificarJwt(t));
      })
      .catch((e) => setError(e.message));
  }, [instance]);

  if (error) return <div className="alerta error">No se pudo obtener el Access Token: {error}</div>;
  if (!claims) return <p>Obteniendo Access Token…</p>;

  // Si el usuario no tiene app role asignado, el backend lo trata como Cliente
  const roles = claims.roles?.length ? claims.roles : ["Cliente"];
  const esGestor = roles.includes("Operador") || roles.includes("Administrador");
  const esAdmin = roles.includes("Administrador");

  const tabs = [
    { id: "mias", texto: "Mis solicitudes", visible: true },
    { id: "bandeja", texto: "Bandeja de atención", visible: esGestor },
    { id: "catalogo", texto: esAdmin ? "Catálogo (admin)" : "Catálogo", visible: true },
    { id: "seguimiento", texto: "Seguimiento (Kafka)", visible: esGestor },
    { id: "token", texto: "Token y pruebas", visible: true },
  ];

  return (
    <>
      <div className="roles">
        Rol(es): {roles.map((r) => <span key={r} className="chip">{r}</span>)}
      </div>
      <nav className="tabs">
        {tabs.filter((t) => t.visible).map((t) => (
          <button key={t.id} className={tab === t.id ? "tab activa" : "tab"} onClick={() => setTab(t.id)}>
            {t.texto}
          </button>
        ))}
      </nav>
      {tab === "mias" && <MisSolicitudes />}
      {tab === "bandeja" && esGestor && <Bandeja esAdmin={esAdmin} />}
      {tab === "catalogo" && <Catalogo esAdmin={esAdmin} />}
      {tab === "seguimiento" && esGestor && <Seguimiento />}
      {tab === "token" && <TokenInfo token={token} claims={claims} />}
    </>
  );
}
