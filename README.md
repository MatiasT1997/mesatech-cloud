# MesaTech Cloud — DSY1107 Desarrollo Cloud Native I · EP1

Plataforma para gestionar solicitudes de soporte tecnológico.
React + MSAL → Microsoft Entra ID → AWS API Gateway (HTTP API) → BFF Spring Security en EC2 → 2 microservicios Spring Boot → PostgreSQL en EC2.

## Arquitectura implementada

```mermaid
flowchart LR
    U[Usuario<br/>navegador] --> R[React SPA + MSAL<br/>localhost:3000]
    R -- "1. loginRedirect (PKCE)" --> E[Microsoft Entra ID<br/>MesaTech SPA / MesaTech API]
    E -- "2. ID token + Access Token<br/>(aud=API, scp, roles)" --> R
    R -- "3. HTTPS + Authorization: Bearer" --> G[AWS API Gateway<br/>HTTP API · CORS · JWT Authorizer<br/>/v1 y /v2]
    G -- "4. HTTP :8080" --> B

    subgraph EC2 [Amazon EC2 · Amazon Linux 2023]
        B[BFF :8080<br/>Spring Security<br/>OAuth2 Resource Server]
        S[ms-solicitudes :8081<br/>127.0.0.1]
        C[ms-catalogo :8082<br/>127.0.0.1]
        DB[(PostgreSQL 15 :5432<br/>mesatech_solicitudes<br/>mesatech_catalogo)]
        B -- "5. REST + X-User-*" --> S
        B -- "5. REST" --> C
        S -- JPA --> DB
        C -- JPA --> DB
    end

    B -. "JWKS (firma)" .-> E
    G -. "JWKS (firma)" .-> E
```

| Componente | Servicio | Responsabilidad |
|---|---|---|
| `frontend/` | Local (CRA) | Login/logout con Entra ID, Access Token, claims, consumo exclusivo vía API Gateway |
| Identidad | Entra ID | App *MesaTech SPA* (cliente público) y *MesaTech API* (scopes + app roles) |
| API Manager | API Gateway HTTP API | Rutas v1/v2, CORS, JWT Authorizer, integración HTTP al BFF |
| `bff/` | EC2 :8080 | 2ª validación JWT (firma, issuer, audience, exp), autorización por scope + rol, orquestación. **Sin acceso a BD** |
| `ms-solicitudes/` | EC2 :8081 (localhost) | Solicitudes, reglas de estado, historial |
| `ms-catalogo/` | EC2 :8082 (localhost) | Categorías y prioridades |
| Persistencia | PostgreSQL en EC2 | Una BD y un usuario por microservicio |

## Seguridad en dos capas

1. **API Gateway (JWT Authorizer)** rechaza con 401 cualquier petición sin token, con firma inválida, expirado, de otro issuer o con otra audience — antes de llegar a EC2.
2. **BFF (Spring Security Resource Server)** vuelve a validar firma (JWKS de Entra ID), `iss`, `aud`, `exp/nbf` y autoriza:

| Operación | Scope requerido | Rol requerido |
|---|---|---|
| Crear / ver propias / detalle propio / historial propio | `Solicitudes.Gestionar` | Cliente, Operador o Administrador |
| Ver todas / cambiar estado | `Solicitudes.Gestionar` | Operador o Administrador |
| Ver catálogo | `Catalogo.Leer` | cualquiera |
| Crear/editar/eliminar catálogo | `Catalogo.Administrar` | Administrador |

Un Cliente que pide `/v1/solicitudes/{id}` de otra persona recibe 403.

## Flujo de estados

`CREADA → ASIGNADA → EN_PROCESO → RESUELTA → CERRADA` · `CANCELADA` desde cualquier estado no final ·
`RESUELTA → EN_PROCESO` (reapertura). **Solo se puede pasar a RESUELTA desde EN_PROCESO** (409 en otro caso).
Al pasar a ASIGNADA, el operador que ejecuta la acción queda como responsable. Cada cambio queda en el historial con su comentario.

## API

| Método | Ruta | Rol |
|---|---|---|
| POST | `/v1/solicitudes` | Cliente/Operador/Admin |
| GET | `/v1/solicitudes/mias` | Cliente/Operador/Admin |
| GET | `/v2/solicitudes/mias` | Cliente/Operador/Admin (contrato extendido) |
| GET | `/v1/solicitudes?estado=&asignadasAMi=` | Operador/Admin |
| GET | `/v1/solicitudes/{id}` · `/v1/solicitudes/{id}/historial` | Dueño u Operador/Admin |
| PATCH | `/v1/solicitudes/{id}/estado` `{estado, comentario}` | Operador/Admin |
| GET | `/v1/catalogo` | Todos |
| POST · PUT · DELETE | `/v1/catalogo/{categorias\|prioridades}[/{id}]` | Administrador |
| GET | `/v1/me` | Autenticado (claims vistos por el BFF) |

Diferencias v1/v2 y justificación: ver [docs/GUIA-CONFIGURACION.md §3.6](docs/GUIA-CONFIGURACION.md).

## Estructura

```
mesatech-cloud/
├── frontend/            React (CRA) + @azure/msal-browser + @azure/msal-react
├── bff/                 Spring Boot 3.3 · Security · OAuth2 Resource Server
├── ms-solicitudes/      Spring Boot 3.3 · JPA · PostgreSQL
├── ms-catalogo/         Spring Boot 3.3 · JPA · PostgreSQL
├── infra/
│   ├── deploy.ps1       Compila y sube los .jar a EC2 (Windows)
│   ├── ec2/             setup-ec2.sh, init-db.sql, restart.sh, servicios systemd
│   └── pruebas/         pruebas-api.ps1 (pruebas mínimas contra API Gateway)
└── docs/GUIA-CONFIGURACION.md   Paso a paso Entra ID, EC2, API Gateway, pruebas
```

## Inicio rápido

1. Configurar Entra ID (guía §1).
2. Crear EC2 y desplegar: `.\infra\deploy.ps1 -Ec2Host <IP> -KeyFile <pem> -Setup` y seguir las instrucciones (guía §2).
3. Crear el HTTP API en API Gateway (guía §3).
4. Frontend: `cd frontend && copy .env.example .env && npm install && npm start`.
5. Pruebas: pestaña *Token y pruebas* y `infra/pruebas/pruebas-api.ps1` (guía §5).

Requisitos locales: JDK 17, Maven 3.9+, Node 18+.

## Secretos

No hay secretos en el repositorio: la SPA es cliente público (PKCE), los IDs de Entra van en `.env` (ignorado por git)
y las credenciales de BD viven solo en `/etc/mesatech/*.env` dentro de la EC2 (permisos 640).
