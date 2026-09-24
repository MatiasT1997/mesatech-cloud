import { InteractionRequiredAuthError } from "@azure/msal-browser";
import { API_BASE_URL, tokenRequest } from "./authConfig";

/** Obtiene el Access Token (silencioso; si expira la sesion, redirige al login). */
export async function obtenerAccessToken(instance) {
  const account = instance.getActiveAccount() || instance.getAllAccounts()[0];
  if (!account) throw new Error("No hay sesion activa");
  try {
    const res = await instance.acquireTokenSilent({ ...tokenRequest, account });
    return res.accessToken;
  } catch (e) {
    if (e instanceof InteractionRequiredAuthError) {
      await instance.acquireTokenRedirect({ ...tokenRequest, account });
    }
    throw e;
  }
}

/** Decodifica el payload del JWT (solo para mostrar claims; la validacion la hace el backend). */
export function decodificarJwt(token) {
  try {
    const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const json = decodeURIComponent(
      atob(payload)
        .split("")
        .map((c) => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2))
        .join("")
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.mensaje || body?.message || `Error HTTP ${status}`);
    this.status = status;
    this.body = body;
  }
}

/**
 * Todas las llamadas de negocio van a AWS API Gateway con
 * Authorization: Bearer <access_token>.
 * Si token === null se envia sin Authorization (para demostrar el rechazo).
 */
export async function llamarApi(token, metodo, ruta, body) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${API_BASE_URL}${ruta}`, {
    method: metodo,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  const texto = await res.text();
  let data = null;
  try {
    data = texto ? JSON.parse(texto) : null;
  } catch {
    data = { mensaje: texto };
  }
  if (!res.ok) throw new ApiError(res.status, data);
  return data;
}

/** Hook-friendly helper: obtiene token y llama a la API. */
export async function api(instance, metodo, ruta, body) {
  const token = await obtenerAccessToken(instance);
  return llamarApi(token, metodo, ruta, body);
}
