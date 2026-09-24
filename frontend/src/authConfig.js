import { LogLevel } from "@azure/msal-browser";

const apiId = process.env.REACT_APP_API_CLIENT_ID;

/** Configuracion de MSAL: Client ID, Authority (tenant) y Redirect URI de la SPA. */
export const msalConfig = {
  auth: {
    clientId: process.env.REACT_APP_CLIENT_ID,
    authority: `https://login.microsoftonline.com/${process.env.REACT_APP_TENANT_ID}`,
    redirectUri: process.env.REACT_APP_REDIRECT_URI || window.location.origin,
    postLogoutRedirectUri: process.env.REACT_APP_REDIRECT_URI || window.location.origin,
  },
  cache: {
    cacheLocation: "sessionStorage",
    storeAuthStateInCookie: false,
  },
  system: {
    loggerOptions: {
      logLevel: LogLevel.Warning,
      loggerCallback: (level, message, containsPii) => {
        if (!containsPii && level <= LogLevel.Warning) console.warn(message);
      },
    },
  },
};

/** Scopes expuestos por la app "MesaTech API" en Entra ID. */
export const apiScopes = {
  solicitudes: `api://${apiId}/Solicitudes.Gestionar`,
  catalogoLeer: `api://${apiId}/Catalogo.Leer`,
  catalogoAdmin: `api://${apiId}/Catalogo.Administrar`,
};

/**
 * Se piden todos los scopes de la API en el login para obtener un unico
 * Access Token (audience = MesaTech API) que sirve para todas las rutas.
 */
export const loginRequest = {
  scopes: ["openid", "profile", "email", ...Object.values(apiScopes)],
};

export const tokenRequest = {
  scopes: Object.values(apiScopes),
};

export const API_BASE_URL = (process.env.REACT_APP_API_BASE_URL || "").replace(/\/$/, "");
