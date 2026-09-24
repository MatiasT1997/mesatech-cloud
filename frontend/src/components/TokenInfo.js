import { useState } from "react";
import { useMsal } from "@azure/msal-react";
import { llamarApi } from "../api";

const CLAIMS_CLAVE = ["aud", "iss", "scp", "roles", "oid", "name", "preferred_username", "tid", "ver", "iat", "exp"];

/**
 * Evidencia de JWT/claims y botones para las pruebas minimas de seguridad:
 * sin token, token invalido/expirado, token valido.
 */
export default function TokenInfo({ token, claims }) {
  const { instance } = useMsal();
  const [resultado, setResultado] = useState(null);

  const cuenta = instance.getActiveAccount();
  const exp = claims?.exp ? new Date(claims.exp * 1000) : null;

  const probar = async (nombre, tokenAUsar, ruta = "/v1/solicitudes/mias") => {
    const inicio = Date.now();
    try {
      const data = await llamarApi(tokenAUsar, "GET", ruta);
      setResultado({ nombre, status: 200, data, ms: Date.now() - inicio });
    } catch (e) {
      // Un error de red sin status suele ser CORS o API Gateway caido
      setResultado({ nombre, status: e.status ?? "sin respuesta (¿CORS/red?)", data: e.body ?? e.message, ms: Date.now() - inicio });
    }
  };

  // Token alterado: se modifica la firma, por lo que la validacion debe fallar
  const tokenAlterado = token ? token.slice(0, -6) + "abcdef" : null;
  // Token con formato valido pero expirado/emitido por otro tenant (ejemplo fijo)
  const tokenExpirado =
    "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9." +
    btoa(JSON.stringify({ aud: claims?.aud, iss: claims?.iss, exp: 1600000000, scp: "Solicitudes.Gestionar" }))
      .replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_") +
    ".firmaInvalida";

  return (
    <div className="grid">
      <section className="card">
        <h3>Sesión</h3>
        <p><strong>Nombre:</strong> {cuenta?.name}</p>
        <p><strong>Usuario:</strong> {cuenta?.username}</p>
        <p><strong>Tenant:</strong> {cuenta?.tenantId}</p>
        <p><strong>Token expira:</strong> {exp?.toLocaleString("es-CL")}</p>

        <h3>Claims relevantes del Access Token</h3>
        <table>
          <tbody>
            {CLAIMS_CLAVE.filter((c) => claims?.[c] !== undefined).map((c) => (
              <tr key={c}>
                <th>{c}</th>
                <td>{Array.isArray(claims[c]) ? claims[c].join(", ") : String(claims[c])}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <details>
          <summary>Todos los claims</summary>
          <pre>{JSON.stringify(claims, null, 2)}</pre>
        </details>
        <details>
          <summary>Access Token (Bearer)</summary>
          <pre className="token">{token}</pre>
        </details>
      </section>

      <section className="card">
        <h3>Pruebas de seguridad</h3>
        <div className="botonera">
          <button className="btn" onClick={() => probar("JWT válido", token)}>1. Con token válido</button>
          <button className="btn" onClick={() => probar("Claims vistos por el BFF", token, "/v1/me")}>2. GET /v1/me</button>
          <button className="btn peligro" onClick={() => probar("Sin token", null)}>3. Sin token</button>
          <button className="btn peligro" onClick={() => probar("Token alterado (firma inválida)", tokenAlterado)}>4. Token alterado</button>
          <button className="btn peligro" onClick={() => probar("Token expirado", tokenExpirado)}>5. Token expirado</button>
        </div>
        {resultado && (
          <div className={`alerta ${resultado.status === 200 ? "ok" : "error"}`}>
            <strong>{resultado.nombre}</strong> → HTTP {resultado.status} ({resultado.ms} ms)
            <pre>{JSON.stringify(resultado.data, null, 2)}</pre>
          </div>
        )}
        <p className="muted">
          Las pruebas 3, 4 y 5 deben ser rechazadas con 401 por el JWT Authorizer de API Gateway
          (respuesta <code>{'{"message":"Unauthorized"}'}</code>) antes de llegar al BFF.
        </p>
      </section>
    </div>
  );
}
