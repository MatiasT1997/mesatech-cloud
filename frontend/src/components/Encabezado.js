import { useIsAuthenticated, useMsal } from "@azure/msal-react";
import { loginRequest } from "../authConfig";

export default function Encabezado() {
  const { instance, accounts } = useMsal();
  const autenticado = useIsAuthenticated();
  const cuenta = instance.getActiveAccount() || accounts[0];

  return (
    <header className="encabezado">
      <div className="marca">
        <strong>MesaTech Cloud</strong>
        <span>Solicitudes de soporte</span>
      </div>
      {autenticado && cuenta ? (
        <div className="sesion">
          <div className="usuario">
            <strong>{cuenta.name}</strong>
            <span>{cuenta.username}</span>
          </div>
          <button
            className="btn secundario"
            onClick={() => instance.logoutRedirect({ account: cuenta })}
          >
            Cerrar sesión
          </button>
        </div>
      ) : (
        <div className="sesion">
          <span className="estado-sesion">Sin sesión</span>
          <button className="btn" onClick={() => instance.loginRedirect(loginRequest)}>
            Iniciar sesión
          </button>
        </div>
      )}
    </header>
  );
}
