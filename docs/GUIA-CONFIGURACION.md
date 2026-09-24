# Guía de configuración — MesaTech Cloud (DSY1107 · EP1)

Orden recomendado: **1. Entra ID → 2. EC2 + PostgreSQL → 3. API Gateway → 4. React → 5. Pruebas**.
Cada paso marcado con 📸 es una captura que debe ir al informe.

> Nunca pegues en el informe ni subas al repo: client secrets, contraseñas de BD, archivos `.pem` ni tokens completos.
> (Esta solución **no usa client secrets**: la SPA es un cliente público con PKCE).

---

## 1. Microsoft Entra ID

Necesitas un tenant donde puedas crear App Registrations y usuarios (por ejemplo, el de tu suscripción Azure for Students).
Anota el **Directory (tenant) ID** desde *Entra ID → Overview*. 📸

### 1.1 App registration "MesaTech API" (la API protegida)

1. *Entra ID → App registrations → New registration*
   - Name: `MesaTech API`
   - Supported account types: *Single tenant*
   - Sin Redirect URI → **Register**. 📸
2. Copia el **Application (client) ID** → será `ENTRA_API_AUDIENCE` y `REACT_APP_API_CLIENT_ID`.
3. **Manifest** → busca `requestedAccessTokenVersion` (en el editor antiguo se llama `accessTokenAcceptedVersion`) y cámbialo de `null` a **`2`** → Save. 📸
   - Con esto el Access Token trae `iss = https://login.microsoftonline.com/<tenant>/v2.0` y `aud = <client id de la API>`, que es lo que validan API Gateway y el BFF.
4. **Expose an API**
   - *Application ID URI* → **Add** → deja `api://<client-id>` → Save.
   - **Add a scope** (repetir 3 veces; *Who can consent: Admins and users*; State: Enabled): 📸

     | Scope | Display name | Uso |
     |---|---|---|
     | `Solicitudes.Gestionar` | Gestionar solicitudes | Crear/consultar/actualizar solicitudes |
     | `Catalogo.Leer` | Leer catálogo | GET /v1/catalogo |
     | `Catalogo.Administrar` | Administrar catálogo | POST/PUT/DELETE /v1/catalogo |

5. **App roles → Create app role** (repetir 3 veces; *Allowed member types: Users/Groups*): 📸

   | Display name | Value | Descripción |
   |---|---|---|
   | Cliente | `Cliente` | Crea y consulta sus solicitudes |
   | Operador | `Operador` | Atiende y cambia estados |
   | Administrador | `Administrador` | Gestiona catálogo y ve todo |

   > Los valores deben escribirse exactamente así (mayúscula inicial): el BFF los convierte en `ROLE_Cliente`, `ROLE_Operador`, `ROLE_Administrador`.

### 1.2 App registration "MesaTech SPA" (el frontend React)

1. *New registration*
   - Name: `MesaTech SPA`, *Single tenant*
   - Redirect URI: plataforma **Single-page application (SPA)** → `http://localhost:3000` → **Register**. 📸
2. Copia su **Application (client) ID** → `REACT_APP_CLIENT_ID`.
3. **Authentication**: verifica que la URI esté bajo *Single-page application* (no "Web"). Agrega también
   `http://localhost:3000` como *Front-channel logout URL* (opcional). 📸
4. **API permissions → Add a permission → My APIs → MesaTech API → Delegated** → marca los 3 scopes → Add. 📸
5. **Grant admin consent for <tenant>** (evita la pantalla de consentimiento a cada usuario). 📸

### 1.3 Usuarios de prueba y asignación de roles

1. *Entra ID → Users → New user → Create new user* — crea 3 usuarios, por ejemplo: 📸
   - `cliente.mesatech@<tu-dominio>`
   - `operador.mesatech@<tu-dominio>`
   - `admin.mesatech@<tu-dominio>`
2. *Entra ID → **Enterprise applications** → MesaTech API → Users and groups → Add user/group*:
   asigna a cada usuario su rol (Cliente / Operador / Administrador). 📸
   - Ojo: la asignación se hace sobre **MesaTech API** (la API), porque el claim `roles` viaja en el Access Token de la API.
   - Si un usuario no tiene rol asignado, el BFF lo trata como **Cliente** (`mesatech.security.rol-por-defecto`).
3. Entra una vez con cada usuario (ventana incógnito) para cambiar la contraseña temporal.

### Resumen de valores

| Variable | Dónde se usa | Valor |
|---|---|---|
| `ENTRA_TENANT_ID` / `REACT_APP_TENANT_ID` | BFF, React | Directory (tenant) ID |
| `ENTRA_API_AUDIENCE` / `REACT_APP_API_CLIENT_ID` | BFF, React, API Gateway | Client ID de *MesaTech API* |
| `REACT_APP_CLIENT_ID` | React | Client ID de *MesaTech SPA* |
| Issuer | API Gateway, BFF | `https://login.microsoftonline.com/<tenant-id>/v2.0` |

---

## 2. Amazon EC2 + PostgreSQL

### 2.1 Crear la instancia

*EC2 → Launch instance*: 📸
- AMI: **Amazon Linux 2023**
- Tipo: **t3.small** o superior (3 JVM + PostgreSQL no caben cómodos en 1 GB; con t2/t3.micro agrega swap).
- Key pair: el de tu laboratorio (`vockey` / `labsuser.pem`).
- **Security Group** `mesatech-sg`: 📸

  | Tipo | Puerto | Origen | Motivo |
  |---|---|---|---|
  | SSH | 22 | My IP | Administración |
  | Custom TCP | 8080 | 0.0.0.0/0 | BFF, invocado por API Gateway (HTTP API no tiene IP fija y VPC Link está fuera de alcance; el BFF igual valida el JWT) |

  **No** abras 8081, 8082 ni 5432: los microservicios y PostgreSQL solo escuchan en `127.0.0.1`.

Anota la **IP pública** (idealmente asigna una Elastic IP para que no cambie al reiniciar el lab).

### 2.2 Compilar y subir (desde tu PC Windows)

Requisitos: JDK 17, Maven, OpenSSH.

```powershell
cd <carpeta>\mesatech-cloud
.\infra\deploy.ps1 -Ec2Host <IP_PUBLICA> -KeyFile C:\ruta\labsuser.pem -Setup
```

### 2.3 Preparar la instancia (primera vez)

```bash
ssh -i labsuser.pem ec2-user@<IP_PUBLICA>
export DB_PASS_SOLICITUDES='<clave-segura-1>'
export DB_PASS_CATALOGO='<clave-segura-2>'
export ENTRA_TENANT_ID='<tenant-id>'
export ENTRA_API_AUDIENCE='<client-id-MesaTech-API>'
sudo -E bash ~/ec2/setup-ec2.sh
sudo mv ~/*.jar /opt/mesatech/
sudo bash ~/ec2/restart.sh
```

`setup-ec2.sh` instala Java 17 y PostgreSQL 15, crea **una base de datos y un usuario por microservicio**
(`mesatech_solicitudes`, `mesatech_catalogo`), deja las variables en `/etc/mesatech/*.env` (permisos 640, fuera del repo)
y registra 3 servicios systemd. 📸 salida de `restart.sh` (health = UP y puertos).

Evidencias útiles: 📸
```bash
systemctl status mesatech-bff mesatech-ms-solicitudes mesatech-ms-catalogo
ss -ltnp | grep -E '8080|8081|8082|5432'
sudo -u postgres psql -c '\l' | grep mesatech
sudo -u postgres psql -d mesatech_solicitudes -c 'select id, titulo, estado from solicitudes;'
curl -i http://localhost:8080/v1/solicitudes/mias      # 401 desde el BFF (segunda validación)
```

Para actualizar después de cambios: `.\infra\deploy.ps1 -Ec2Host <IP> -KeyFile <pem>`.

### 2.4 Justificación de persistencia (para el informe)

Se eligió **PostgreSQL 15 instalado en la misma EC2**:
- El laboratorio limita servicios y presupuesto; RDS agrega costo y tiempo de aprovisionamiento, y la evaluación permite ambas opciones.
- PostgreSQL es relacional, adecuado para solicitudes con estados e historial (integridad y transacciones).
- Se aplica *database per service*: cada microservicio tiene su propia base y usuario; el BFF no tiene driver ni credenciales de BD.
- El puerto 5432 no se expone a Internet (solo `127.0.0.1`, autenticación `scram-sha-256`).
- Desventaja asumida: backups y alta disponibilidad quedan a cargo del equipo (fuera de alcance del MVP).

---

## 3. AWS API Gateway (HTTP API)

### 3.1 Crear la API

*API Gateway → Create API → **HTTP API** → Build*: 📸
- Integrations: **HTTP** → Method `ANY` → URL `http://<IP_PUBLICA>:8080`
- API name: `mesatech-api`
- Configure routes: puedes saltarlo (se crean abajo).
- Stage: `$default` con *Auto-deploy* activado → Create.

Copia la **Invoke URL** (`https://xxxx.execute-api.us-east-1.amazonaws.com`) → `REACT_APP_API_BASE_URL`.

### 3.2 Rutas

*Develop → Routes → Create* (una por fila): 📸

| Método | Ruta | Propósito | Scope (opcional en el authorizer) |
|---|---|---|---|
| GET | `/v1/me` | Claims vistos por el BFF | — |
| POST | `/v1/solicitudes` | Crear solicitud | `Solicitudes.Gestionar` |
| GET | `/v1/solicitudes` | Todas (Operador/Admin) | `Solicitudes.Gestionar` |
| GET | `/v1/solicitudes/mias` | Mis solicitudes (v1) | `Solicitudes.Gestionar` |
| GET | `/v1/solicitudes/{id}` | Detalle | `Solicitudes.Gestionar` |
| GET | `/v1/solicitudes/{id}/historial` | Trazabilidad | `Solicitudes.Gestionar` |
| PATCH | `/v1/solicitudes/{id}/estado` | Cambiar estado | `Solicitudes.Gestionar` |
| GET | `/v1/catalogo` | Consultar catálogo | `Catalogo.Leer` |
| POST | `/v1/catalogo/{tipo}` | Crear categoría/prioridad | `Catalogo.Administrar` |
| PUT | `/v1/catalogo/{tipo}/{id}` | Editar | `Catalogo.Administrar` |
| DELETE | `/v1/catalogo/{tipo}/{id}` | Eliminar | `Catalogo.Administrar` |
| GET | `/v2/solicitudes/mias` | Mis solicitudes (v2) | `Solicitudes.Gestionar` |

> No crees rutas `ANY` ni `OPTIONS`: así API Gateway responde el preflight CORS sin pedir token.

### 3.3 Integración hacia el BFF

*Develop → Integrations → Manage integrations*: 📸
1. Selecciona la integración HTTP `http://<IP>:8080` → **Edit** → *Parameter mapping* → **Add**:
   - Mapping type: *All incoming requests*
   - Parameter to modify: **path** → Modification type: **Overwrite** → Value: **`$request.path`**
   (así `/v1/solicitudes/5/estado` llega igual al BFF).
2. *Develop → Integrations → Attach integrations to routes*: adjunta esa integración a **todas** las rutas. 📸

Alternativa sin parameter mapping: una integración por ruta con la URL completa, por ejemplo `http://<IP>:8080/v1/solicitudes/{id}/estado`.

### 3.4 JWT Authorizer (Entra ID)

*Develop → Authorization → Manage authorizers → Create*: 📸
- Type: **JWT**
- Name: `entra-id`
- Identity source: `$request.header.Authorization`
- Issuer URL: `https://login.microsoftonline.com/<TENANT_ID>/v2.0`
- Audience: `<CLIENT_ID de MesaTech API>`

*Attach authorizers to routes*: adjunta `entra-id` a **todas** las rutas. 📸
Opcional (defensa extra): en cada ruta agrega el *Authorization scope* de la tabla 3.2; API Gateway lo compara con el claim `scp`.

### 3.5 CORS

*Develop → CORS → Configure*: 📸
- Access-Control-Allow-Origin: `http://localhost:3000`
- Access-Control-Allow-Headers: `authorization, content-type`
- Access-Control-Allow-Methods: `GET, POST, PUT, PATCH, DELETE, OPTIONS`
- Access-Control-Max-Age: `300`
- Allow credentials: No

(El BFF tiene CORS deshabilitado a propósito: API Gateway es el único punto que lo resuelve.)

### 3.6 Versionamiento v1 / v2

| | `GET /v1/solicitudes/mias` | `GET /v2/solicitudes/mias` |
|---|---|---|
| Forma | Arreglo JSON | Objeto `{ version, resumen, solicitudes }` |
| Categoría/prioridad | Solo `categoriaId`, `prioridadId` | Objetos `categoria` y `prioridad` (nombre, nivel, SLA) |
| Resumen | — | `total` y conteo `porEstado` |
| Quién compone | ms-solicitudes | El BFF combina ms-solicitudes + ms-catalogo |

**Por qué se mantiene v1:** pasar de arreglo a objeto rompe a los consumidores existentes. v1 sigue publicada
sin cambios para que puedan migrar gradualmente; en la app se puede alternar entre ambas con el selector *Versión API*.

---

## 4. Frontend React

```powershell
cd mesatech-cloud\frontend
copy .env.example .env      # y completa los 4 valores
npm install
npm start                   # http://localhost:3000
```

Pestañas:
- **Mis solicitudes**: crear, listar (selector v1/v2), ver historial.
- **Bandeja de atención** (solo Operador/Administrador): todas las solicitudes, filtros, cambio de estado con comentario y botón *RESUELTA (inválido)* para demostrar la regla.
- **Catálogo**: lectura para todos; creación/edición/eliminación solo Administrador. Los no-admin tienen un botón que intenta crear y recibe 403.
- **Token y pruebas**: nombre, usuario, claims (`aud`, `iss`, `scp`, `roles`, `oid`, `exp`…), el Access Token y botones para las pruebas de seguridad.

---

## 5. Pruebas mínimas obligatorias

| Prueba | Cómo demostrarla | Resultado esperado |
|---|---|---|
| Acceso sin autenticación | Abrir la app sin sesión | Solo se ve la pantalla de login; no hay datos |
| Solicitud sin token | *Token y pruebas → 3. Sin token*, o script | 401 `{"message":"Unauthorized"}` (API Gateway) |
| JWT inválido/expirado | Botones 4 y 5, o script | 401 en API Gateway |
| JWT válido y permisos | Botón 1 / crear solicitud | 200/201 |
| Acción no permitida | Cliente → "Probar crear sin permiso" | 403 desde el BFF |
| CORS | App funcionando + pestaña *Network* (preflight OPTIONS 204 con `access-control-allow-origin`) | El navegador permite la llamada |
| Regla de estado inválida | Bandeja → *RESUELTA (inválido)* en una solicitud CREADA/ASIGNADA | 409 "solo puede pasar a RESUELTA si está EN_PROCESO" |
| v1 y v2 | Selector de versión en *Mis solicitudes* | Ambas responden con su contrato |
| Persistencia | Reiniciar servicios (`restart.sh`) y volver a consultar; o `psql` | Los datos siguen ahí |

Script automático (tras copiar los tokens de cada usuario desde la pestaña *Token y pruebas*):

```powershell
$env:TOKEN_CLIENTE="eyJ..."; $env:TOKEN_OPERADOR="eyJ..."; $env:TOKEN_ADMIN="eyJ..."
.\infra\pruebas\pruebas-api.ps1 -ApiUrl https://xxxx.execute-api.us-east-1.amazonaws.com
```

Pruebas unitarias (sin nube): `mvn test` en cada proyecto Java
(reglas de estado, catálogo y autorización del BFF con tokens simulados).

---

## 6. Problemas comunes

| Síntoma | Causa probable |
|---|---|
| 401 en API Gateway con token válido | Issuer o audience mal escritos; `requestedAccessTokenVersion` no quedó en 2 (el `iss` sería `sts.windows.net`) |
| `AADSTS50011` redirect URI | La URI no está registrada como **SPA** o no coincide exactamente con `http://localhost:3000` |
| `AADSTS65001` consentimiento | Falta *Grant admin consent* en la SPA |
| El token no trae `roles` | El rol se asignó en otra app; debe ser en *Enterprise applications → MesaTech API* |
| Error CORS en el navegador | Origen distinto (ej. `127.0.0.1` vs `localhost`) o falta `authorization` en Allow-Headers |
| 503 "Microservicio no disponible" | ms-solicitudes o ms-catalogo caído: `journalctl -u mesatech-ms-solicitudes -n 50` |
| 500/timeout en API Gateway | Security Group sin 8080, BFF caído o IP pública cambió al reiniciar el lab (actualiza la integración) |
| Se cayó todo tras reiniciar el Learner Lab | La IP cambia: actualiza la URL de integración (o usa Elastic IP) |
