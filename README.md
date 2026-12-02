# UniRide · Carpool universitario

**UniRide** conecta a estudiantes de UADE que van en auto a la facultad con compañeros que hacen el mismo trayecto. El conductor publica un viaje a o desde una sede, los pasajeros lo encuentran filtrando por sede, sentido, fecha y turno, piden un asiento y el conductor acepta o rechaza. La app funciona sin conexión: lo que se hace offline se guarda y se manda solo cuando vuelve la red.

| | |
| --- | --- |
| **Problema** | Muchos estudiantes hacen el mismo trayecto, a la misma sede y en el mismo turno, cada uno por su cuenta. Hoy, coordinar un viaje compartido depende de grupos de mensajería sin estructura: la información se pierde, no hay forma de saber si quedan lugares y se comparten datos personales con desconocidos. |
| **Usuario** | Estudiante de UADE, como conductor con auto propio o como pasajero. Usa la app en movimiento y en ratos cortos, muchas veces en subsuelos o aulas sin señal. |
| **Solución** | Una app móvil, solo para cuentas `@uade.edu.ar`, para publicar, buscar y reservar viajes a las sedes, con confirmación del conductor y aviso inmediato por push. |
| **Valor** | Menos gasto y menos tiempo de viaje para el estudiante. Confianza, porque todos pertenecen a la misma comunidad verificada. La patente y el teléfono solo se comparten cuando la reserva está confirmada (RNF07). |

**Diseño (Figma):** [UniRide · TPO](https://www.figma.com/design/6a7NQ9E6bhcbygbsSJhRGe/UniRide-%C2%B7-TPO). Incluye:
- el mockup con todas las pantallas y sus estados;
- la guía visual de alta fidelidad (paleta, tipografía y componentes);
- el flujo de pantallas;
- los diagramas de arquitectura, topología y Offline First.

Los códigos de pantalla que aparecen en este README (A2, B3, C4…) son los del Figma.

Trabajo Práctico Obligatorio de **Desarrollo de Aplicaciones I**, Universidad Argentina de la Empresa (UADE).

---

## Equipo

| Integrante | Legajo | Responsable de capa | Requisito funcional |
| --- | --- | --- | --- |
| Sassone, Maria Estefanía | 1145414 | Arquitectura de la app, Room, Offline First y sincronización | RF02 · Publicación de viaje |
| Herrera, Alvaro Manuel | 1164449 | Red de la app (Retrofit, contrato de la API, errores de red) | RF01 · Autenticación institucional y perfil |
| Benitez, Nicolás Agustín | 1137895 | UI (tema, componentes, estados de pantalla) | RF03 · Explorar y filtrar viajes |
| Forcherio, Gustavo Ariel | 1200714 | Backend, navegación, ViewModels y dominio | RF04 · Reserva y confirmación de vacante |

**Docentes:** Peña, Alejandro Francisco · Narducci, Adrian Alberto

Cada integrante es dueño de un requisito funcional de punta a punta (endpoints, dominio, datos, ViewModel y pantallas) y además revisa todo lo que toque su capa. El reparto completo está en [`docs/DIVISION_TRABAJO.md`](docs/DIVISION_TRABAJO.md).

---

## Repositorio

Es un monorepo con la app y el backend:

```text
.
├── mobile/               App Android (Kotlin, Jetpack Compose)
├── backend/              API REST (Spring Boot 3.5, Java 21)
├── docs/
│   ├── API.md            Contrato de la API (fuente de verdad)
│   ├── CONVENCIONES.md   Reglas de arquitectura, nombres, errores, tests y Git
│   └── DIVISION_TRABAJO.md
├── docker-compose.yml    PostgreSQL + Mailpit + backend
└── .env.example          Variables del backend (se copia a .env, que no se commitea)
```

---

## Probar sin compilar

El [release v1.0](https://github.com/Estefani-a/desaApp1-TPI/releases/tag/v1.0) trae dos APK de debug (Android 11 o superior). Son dos porque la dirección del backend queda fija al compilar la app:

| APK | Qué hace | Qué necesita |
| --- | --- | --- |
| `uniride-v1.0-demo-sin-backend.apk` | Usa el backend falso en memoria: se recorre toda la app al instante. Los datos viven solo en ese dispositivo y se pierden al cerrarla. | Nada. Cuentas del [backend falso](#2-app). |
| `uniride-v1.0-backend-real.apk` | Usa la API real (Spring Boot + PostgreSQL), igual que en el video. | El [backend con Docker](#1-backend) en la misma PC y un **emulador**, que llega a ella por `10.0.2.2`. Cuentas del perfil `demo`. |

Para instalarla, arrastrar el archivo sobre el emulador o, con el dispositivo conectado:

```bash
adb install uniride-v1.0-demo-sin-backend.apk
```

Para un teléfono real con el backend de Docker hay que compilar la app con otra dirección: ver [Teléfono real por USB](#2-app).

---

## Cómo levantarlo

### Requisitos

- **Docker Desktop** (o Docker Engine con Compose v2) para el backend, la base y el correo.
- **Android Studio** reciente, con el SDK de Android 37. Gradle usa el JDK que trae Android Studio.
- Un **emulador o teléfono con Android 11 (API 30) o superior**. Para recibir notificaciones push, el dispositivo necesita Google Play: en el emulador, una imagen *Google Play*; en GrapheneOS, *Sandboxed Google Play* en el mismo perfil que la app.
- **JDK 21** solo si se corre el backend fuera de Docker, desde IntelliJ (ver [`backend/README.md`](backend/README.md)).

### 1. Backend

Solo hace falta Docker. Desde la raíz del repo:

```bash
cp .env.example .env      # completar DB_PASSWORD y JWT_SECRET
docker compose up --build
```

| Qué | Dónde |
| --- | --- |
| API | `http://localhost:8080/api/v1` (desde el emulador: `http://10.0.2.2:8080/api/v1`) |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Estado | `http://localhost:8080/actuator/health` |
| Correos (Mailpit) | `http://localhost:8025`: ahí llegan los enlaces de activación y de recuperación de contraseña |

Con el perfil `demo`, que `docker compose` activa por defecto, se cargan tres usuarios ya activados con la contraseña `UniRide2026`:

| Correo | Modo | Vehículo |
| --- | --- | --- |
| `conductora.demo@uade.edu.ar` | Conductor y pasajero | Gol Trend gris, `AB123CD` |
| `pasajero.demo@uade.edu.ar` | Pasajero | — |
| `conductor2.demo@uade.edu.ar` | Conductor | Cronos blanco, `AE456FG` |

`docker compose down` apaga todo y `docker compose down -v` además borra la base y vuelve a los datos de prueba. Para programar el backend desde IntelliJ y correr sus tests, ver [`backend/README.md`](backend/README.md).

### 2. App

1. Abrir la carpeta `mobile/` (no la raíz) en Android Studio.
2. Correr la configuración `app` en el emulador o en el teléfono.

**Backend falso o real.** Por defecto, la versión debug usa un **backend falso en memoria**, así se puede recorrer la app sin levantar nada. Sus cuentas son distintas de las del backend real; todas usan la contraseña `Secreta123`:

| Correo (backend falso) | Modo |
| --- | --- |
| `lfernandez@uade.edu.ar` | Conductora y pasajera |
| `mgomez@uade.edu.ar` | Pasajero |
| `sperez@uade.edu.ar` | Conductora |

Para usar el backend real de Docker, crear `mobile/local.properties` con:

```properties
useFakeBackend=false
# Emulador: 10.0.2.2 es la máquina donde corre Docker (es el valor por defecto).
apiBaseUrl=http://10.0.2.2:8080/api/v1/
```

y volver a correr la app. Las cuentas son las del perfil `demo` de la tabla anterior.

**Teléfono real por USB.** La versión debug solo permite HTTP sin cifrar hacia `10.0.2.2`, `localhost` y `127.0.0.1` (`network_security_config`), así que la IP de la máquina en el Wi-Fi no sirve. En su lugar, con la depuración USB activada:

```bash
adb reverse tcp:8080 tcp:8080   # la API
adb reverse tcp:8025 tcp:8025   # Mailpit, para abrir los enlaces de los correos desde el teléfono
```

con `apiBaseUrl=http://127.0.0.1:8080/api/v1/` en `local.properties` y `APP_LINK_BASE_URL=http://127.0.0.1:8080` en el `.env`. `adb reverse` se pierde al desconectar el cable o reiniciar adb: hay que volver a correrlo. El tráfico pasa por el cable, así que el modo avión del teléfono no corta la conexión con el backend: para probar sin conexión, usar el emulador.

### 3. Notificaciones push (opcional)

Sin credenciales todo funciona igual: el backend registra en el log las push que habría enviado y el estado nuevo se ve al abrir o actualizar la pantalla. Para recibirlas de verdad hacen falta dos archivos del proyecto de Firebase (consola de Firebase → *Configuración del proyecto*), que **no se suben al repositorio**:

1. **App:** *General → Agregar app → Android*, con el paquete `com.example.uniride`. Guardar el `google-services.json` en `mobile/app/` y volver a compilar. Gradle aplica el plugin de Google Services solo si el archivo existe.
2. **Backend:** *Cuentas de servicio → Generar nueva clave privada*. Guardar el JSON como `secrets/firebase-admin.json` en la raíz del repo (la carpeta está en `.gitignore`) y poner en el `.env`:

   ```properties
   FIREBASE_CREDENTIALS_PATH=/run/secrets/uniride/firebase-admin.json
   ```

   Después, `docker compose up -d`. En el log del backend tiene que aparecer *Firebase Admin SDK inicializado*.

El dispositivo necesita Google Play (ver Requisitos) y aceptar el permiso de notificaciones, que la app pide al solicitar un asiento o al publicar un viaje.

### 4. Probarlo

Con el backend real y dos dispositivos (por ejemplo, el emulador y un teléfono), el recorrido completo es:

1. **Publicar:** entrar como `conductora.demo@uade.edu.ar`, pasar a modo *Conductor* con el selector de arriba y tocar *Publicar otro viaje*. Completar sentido, sede, barrio, fecha, hora, lugares y aporte; revisar y publicar.
2. **Buscar y pedir lugar:** en el otro dispositivo, entrar como `pasajero.demo@uade.edu.ar`, elegir el sentido y filtrar por sede o turno. Si el viaje nuevo no aparece, deslizar hacia abajo para actualizar. Abrir el detalle (la patente está oculta) y tocar *Solicitar asiento*.
3. **Aceptar:** la conductora recibe la push, o ve la solicitud al abrir el viaje desde su inicio. En el panel, *Aceptar*.
4. **Viaje confirmado:** el pasajero actualiza su inicio y ve la tarjeta *Confirmado*, con la patente y los botones para llamar y escribir por WhatsApp.
5. **Finalizar:** la conductora toca *Finalizar viaje*. Los dos lo ven en *Mis viajes → Historial*.

**Sin conexión (en el emulador).** Activar el modo avión: el inicio sigue mostrando el último catálogo con el aviso de sin conexión, y un viaje publicado o una solicitud enviada quedan como *pendiente*. Al desactivarlo, WorkManager los envía solo.

**Cuenta nueva.** Registrarse con cualquier correo `@uade.edu.ar` (inventado). El correo de activación llega a Mailpit: abrirlo **desde el navegador del emulador** en `http://10.0.2.2:8025` y tocar el enlace, que abre la app y activa la cuenta. El enlace solo redirige a `uniride://activate`, así que abierto en la PC no hace nada: la activación la hace la app al recibirlo.

### Tests

| Qué | Comando |
| --- | --- |
| App: build, lint y tests unitarios | `./gradlew assembleDebug lintDebug testDebugUnitTest` (desde `mobile/`) |
| App: tests instrumentados (con un emulador abierto) | `./gradlew connectedDebugAndroidTest` (desde `mobile/`) |
| Backend | `./mvnw verify` (desde `backend/`; en Windows, `mvnw.cmd verify`) |

GitHub Actions corre los tests unitarios y el lint de la app y `mvn verify` del backend en cada PR a `develop` o `main`.

---

## Tecnologías

| Tecnología | Para qué se usa |
| --- | --- |
| **Kotlin + Jetpack Compose (Material 3)** | UI declarativa. El tema sigue la guía de alta fidelidad del Figma, con Plus Jakarta Sans incluida en el APK. |
| **Navigation Compose** | Rutas tipadas (`@Serializable`) que solo llevan ids. Un subgrafo por área. |
| **ViewModel + StateFlow + Coroutines/Flow** | Estado de cada pantalla y observación reactiva de Room. El I/O corre en un `DispatchersProvider` inyectado, nunca en el hilo principal (RNF04). |
| **Hilt** | Inyección de dependencias. Permite cambiar el backend real por el falso y testear sin Android. |
| **Room** | Fuente única de verdad de la app (RNF02): perfil, catálogo de viajes, reservas y escrituras pendientes. |
| **Retrofit + OkHttp + Moshi** | Cliente de la API REST. Todos los pedidos pasan por `safeApiCall`, que traduce los errores a `DataError`. |
| **WorkManager** | Envía las escrituras hechas sin conexión cuando vuelve la red, con backoff (Offline First), y reintenta la subida del token de push. |
| **DataStore** | Preferencias: últimos filtros, modo elegido, avisos descartados y si ya se pidió el permiso de notificaciones. |
| **Keystore + Tink** | Cifra el JWT de la sesión. El token no se guarda en ningún otro lado. |
| **Firebase Cloud Messaging** | Push de nueva solicitud, aceptación y rechazo, con el permiso pedido en contexto (RNF08). |
| **Spring Boot 3.5 + Java 21 + PostgreSQL 16** | Backend: API REST, reglas de negocio, transacciones con bloqueo para las vacantes, JWT, correo y envío de push con Firebase Admin. |
| **Docker Compose + Mailpit** | Levantan con un solo comando la base, el backend y un servidor de correo de prueba. |
| **JUnit, Turbine, Compose UI Test, MockMvc** | Tests unitarios de dominio y ViewModels, tests de Room y de navegación en el dispositivo, y tests del backend. |
| **GitHub Actions** | CI en cada PR: build, Lint y tests de la app, y `mvn verify` del backend. |

**Capacidades del dispositivo que usa la app:**
- notificaciones push con el permiso pedido en contexto;
- enlaces profundos (`uniride://`) para activar la cuenta y restablecer la contraseña desde el correo;
- llamar o abrir WhatsApp con el contacto del viaje confirmado, y abrir la app de correo;
- trabajo en segundo plano con WorkManager;
- almacenamiento cifrado con el Keystore.

---

## Arquitectura

### App

**MVVM + Clean Architecture**, en un solo módulo `app` separado en capas. Las dependencias van siempre hacia el dominio:

```text
UI (Compose) → ViewModel → UseCase → Repository (interfaz) → RepositoryImpl → Room / API
```

```text
mobile/app/src/main/java/com/example/uniride/
├── core/            AppResult y DataError: los repositorios devuelven errores, no lanzan excepciones
├── domain/          Kotlin puro, sin Android
│   ├── model/       Trip, Reservation, User, Campus y los enums del glosario
│   ├── repository/  Interfaces de los repositorios
│   ├── usecase/     Un caso de uso por acción o consulta
│   └── validation/  Reglas que la app comparte con el servidor (por ejemplo, SeatRequestRule)
├── data/
│   ├── local/       Room: entities, DAOs y la base
│   ├── remote/      Retrofit: DTOs, APIs y los fakes en memoria del backend
│   ├── datastore/   Preferencias y token cifrado (Keystore + Tink)
│   ├── sync/        SyncWorker y SyncScheduler (WorkManager)
│   ├── mapper/      Entity ↔ dominio ↔ DTO
│   └── repository/  Implementaciones
├── di/              Módulos de Hilt
└── presentation/    Una carpeta por área (auth, feed, passenger, detail, mytrip, mytrips,
                     driver, publish, reservations, profile, push), más common
                     (componentes compartidos), navigation y theme
```

- **Offline First.** Room es la única fuente de verdad: las pantallas observan un `Flow` de Room y nunca la respuesta de la API. La API solo actualiza Room.
- **Escrituras sin conexión.** Publicar un viaje, pedir un asiento, aceptar, rechazar o cancelar sigue siempre los mismos pasos:
  1. El id es un UUID generado en el teléfono.
  2. Se guarda en Room como pendiente.
  3. WorkManager lo manda con un `PUT` idempotente cuando hay red.

  Si el servidor lo rechaza (por ejemplo, ya no quedan asientos), la pantalla muestra el motivo.
- **Pantallas.** Cada pantalla tiene un `XxxUiState` expuesto como `StateFlow`, una entrada única `onAction(XxxAction)` y efectos de una vez (navegar, mostrar un mensaje) por `Channel`. `XxxRoute` obtiene el ViewModel; `XxxScreen` no tiene estado y tiene `@Preview`. Todas resuelven cargando, contenido, vacío, error y sin conexión.
- **Navegación.** Navigation Compose con rutas tipadas (`@Serializable`) que solo llevan ids, con un subgrafo por área.
  - La barra inferior es la del Figma, **Inicio · Mis viajes · Perfil**, y el selector **Pasajero | Conductor** está arriba. El contenido de Inicio y de Mis viajes cambia según el modo.
  - `AppViewModel` decide dónde arranca la app: el splash mientras resuelve la sesión, el login si no hay sesión y, si la hay, el modo elegido o el habitual del perfil.
- **Reglas en el dominio.** Las reglas de negocio viven en casos de uso y modelos del dominio, no en los ViewModels:
  - `TripDraftRule`: valida la publicación.
  - `SeatRequestRule`: decide cuándo se puede pedir un asiento.
  - `PassengerTripStage`: calcula la etapa del viaje del pasajero, la misma en Inicio, Mi viaje y Mis viajes.
  - `Trip.visibleTo`: aplica RNF07.
  - `Trip.isUpcomingAt`: define hasta cuándo un viaje es "próximo".
- **Sesión.** El JWT vive solo en `SessionTokenStore`, cifrado con Keystore + Tink. Un 401 en cualquier pedido, también desde el `SyncWorker`, cierra la sesión y borra los datos locales.
- **Catálogo sin conexión (regla 11.2).** El feed guarda en Room el último catálogo consultado.
  - Un refresco completo reemplaza el catálogo, pero conserva los viajes sin sincronizar, los que tienen una reserva del usuario (en cualquier estado) y los que maneja el usuario.
  - Así, Mi viaje, Mis viajes y los avisos de viaje cancelado o rechazado funcionan sin conexión.

### Backend

Spring Boot 3.5 con Java 21, PostgreSQL 16 y paquetes por capa:

```text
controller → service → repository → model (entidades JPA)
```

- El Controller solo valida y delega. Las reglas de negocio y las transacciones están en el Service, y las entidades validan sus propias transiciones (`Trip.takeSeat()`, `Reservation.accept()`…).
- Nunca se devuelve una entidad: siempre un `record` DTO.
- Los errores salen todos con el formato `{ code, message }` desde `GlobalExceptionHandler`, con los códigos de [`docs/API.md`](docs/API.md) §2.
- Seguridad con Spring Security y JWT (HS256, id del usuario en `sub`).
- Las tablas las crea Hibernate desde las entidades. Los datos iniciales están en `data.sql` y los usuarios de prueba en `data-demo.sql`.

Las reglas completas de las dos partes están en [`docs/CONVENCIONES.md`](docs/CONVENCIONES.md).

---

## Requisitos funcionales

### RF01 · Autenticación institucional y perfil (Manu)

- **Registro y validaciones.** Pantallas **A3 y A4 Registro** en dos pasos (datos de acceso y perfil): solo acepta correos `@uade.edu.ar`, exige contraseña de al menos 8 caracteres con letra y número (hasta 72 bytes UTF-8, tope de BCrypt) con checklist en vivo, teléfono válido y, si el modo elegido es Conductor, datos completos del vehículo con patente normalizada. Las mismas reglas se validan en la app y en el servidor.
- **Activación por correo y deep link.** Al registrarse la cuenta queda `PENDIENTE` y pasa a **A5 Verificá tu correo** (con cuenta regresiva para reenviar el enlace). El backend envía el correo post-commit (`AFTER_COMMIT`) con un enlace de un solo uso válido por 24 horas (`/api/v1/links/activate?token=...`) que redirige a `uniride://activate?token=...` (**A6 Cuenta activada**), activa la cuenta e inicia sesión automáticamente.
- **Login y recuperación de contraseña.** **A1 Splash** decide el inicio según haya sesión; sin sesión abre **A2 Login**, que valida dominio y distingue credenciales incorrectas de cuenta todavía sin activar (ofreciendo reenviar la activación directo hacia A5). **A7/A8 Recuperar contraseña** responde de forma idéntica exista o no el correo y envía un enlace de un solo uso válido por 1 hora (`/api/v1/links/reset-password?token=...` → `uniride://reset-password?token=...`, **A9 Nueva contraseña**).
- **Sesión segura.** El JWT (HS256) se guarda solo en `SessionTokenStore` (Keystore + Tink) y el arranque es automático si hay sesión. Ante un `401` en cualquier pedido o al cerrar sesión, se limpia el token, Room (`clearAllTables`), las preferencias de sesión y las notificaciones pendientes, y el shell vuelve a Login. Al iniciar sesión o activar otra cuenta también se limpia cualquier estado local previo.
- **Perfil y modo sin conexión.** **D1 Perfil** lee el usuario guardado en Room (funciona offline con banner de sin conexión), refresca en segundo plano, deriva la edición de datos personales, modo habitual y vehículo a **D2 Editar perfil** y permite cerrar sesión desde **D3** previa confirmación (incluyendo baja best-effort del token FCM en `DELETE /users/me/device-token`).

### RF02 · Publicación de viaje y sincronización (Estefanía)

- **Inicio del conductor.**
  - Sin viajes muestra **C1**, que invita a publicar y muestra el vehículo.
  - Con viajes muestra **C4**: el próximo viaje con su panel de solicitudes, y debajo el resto de los viajes publicados.
  - Si el perfil no tiene vehículo, el botón lleva a cargarlo.
- **Publicar (C2 → C3).**
  - **C2** pide sentido, sede y punto de encuentro, barrio de destino y referencia, fecha y hora de salida, llegada estimada (opcional), lugares (de 1 a 4, con un stepper) y aporte por asiento.
  - **C2a** marca los errores por campo y lleva al primero: salida en el pasado, llegada anterior a la salida o más de 4 h después (puede cruzar la medianoche), lugares fuera de rango y aporte negativo.
  - **C3** muestra cómo lo van a ver los pasajeros antes de confirmar. "Editar datos" vuelve al formulario con lo cargado.
  - Si se cierra con datos cargados, pide confirmación.
  - El servidor valida las mismas reglas (`PUT /trips/{id}`).
- **Sin conexión.**
  - El viaje se guarda en Room con un UUID generado en el teléfono y queda como "Pendiente de sincronizar" en el inicio y en Mis viajes, sin bloquear la interfaz.
  - `SyncWorker` lo publica cuando vuelve la red. Si el servidor lo rechaza, la pantalla muestra el motivo.
- **Finalizar y cancelar** (requieren conexión).
  - **Finalizar (C7):** desde el panel, con confirmación, cuando el viaje está completo o ya salió.
  - **Cancelar:** desde el menú ⋮ de la tarjeta, mientras el viaje no salió. El servidor cancela las reservas y el pasajero ve "El conductor canceló el viaje" en su inicio.
- **Publicar otro viaje.** Si ya hay viajes publicados, el botón aparece en el inicio y en Mis viajes.

### RF03 · Explorar y filtrar viajes (Nicolás)

- **Inicio del pasajero (B1).**
  - Saludo según la hora y título según el sentido ("¿Volvés a casa?" / "¿Vas a la sede?").
  - El segmentado Vuelta / Ida siempre tiene una opción elegida.
  - Filtros con los chips de Sede, Turno y Fecha. El botón de filtros abre **B2**, una hoja inferior con "Ver N viajes".
- **Lista.**
  - Se actualiza sola al cambiar un filtro, y los últimos filtros quedan guardados en DataStore.
  - Cada tarjeta muestra el horario, el recorrido, el precio, el conductor verificado y los lugares libres.
  - No aparecen los viajes propios ni el que el pasajero ya reservó, y los viajes que ya salieron desaparecen solos.
  - Se actualiza deslizando hacia abajo y muestra "Actualizado HH:mm".
- **Estados.**
  - **B1a**, cargando: con esqueletos.
  - **B1b**, sin resultados: con un mensaje y "Restablecer filtros".
  - **B1c**, sin conexión: con el último catálogo guardado y el banner.
  - **B1d**, primer inicio sin datos ni red: con "Volver a intentar".

### RF04 · Reserva y confirmación de vacante (Gustavo)

- **Detalle del viaje (B3).**
  - Muestra la tarjeta del recorrido, el conductor verificado, el vehículo con la patente oculta, los lugares, el aporte y una barra con el precio y "Solicitar asiento".
  - Si no se puede pedir, explica por qué: sin vacantes, viaje propio, ya salió o ya tiene una reserva.
  - Solicitar pide confirmación (**B3a**) y vuelve al inicio con la tarjeta de la solicitud.
  - Sin conexión, la solicitud queda "Pendiente de envío" (**B3b**). Si el viaje se llenó, aparece **B3c**.
- **Inicio del pasajero.** Arriba del feed aparece la tarjeta del viaje activo, con un stepper (Solicitado → Confirmado → En viaje → Finalizado):
  - **B4**, pendiente: con Cancelar y Ver viaje.
  - **B5**, confirmado: con la patente y botones para llamar y abrir WhatsApp.
  - **B7**, rechazado o viaje cancelado por el conductor: con "Buscar otros viajes". Ese descarte se recuerda.
- **Mi viaje (B6).**
  - Muestra el estado, el recorrido, el vehículo, el contacto (solo con la reserva aceptada) y el aporte.
  - Se puede leer sin conexión (**B6a**).
  - Cancelar pide confirmación (**B8**).
- **Mis viajes (B10 / C9).** Tiene las pestañas Próximos e Historial, con el estado de cada viaje. Para el conductor, cada fila avisa si hay solicitudes pendientes.
- **Panel del conductor (C4).**
  - Muestra las solicitudes pendientes con Aceptar y Rechazar. Rechazar pide confirmación (**C5a**).
  - El perfil del solicitante se abre en una hoja inferior (**C5**).
  - Lista los pasajeros confirmados con su contacto.
  - Avisa cuando el viaje está completo (**C6**) y muestra el banner sin conexión (**C4a**).
- **Datos de contacto.** La patente y los teléfonos solo se muestran entre el conductor y los pasajeros con reserva aceptada (RNF07). El backend no los manda a nadie más, y la app los vuelve a filtrar en el dominio.
- **Vacantes.** Aceptar una solicitud descuenta la vacante en la misma transacción y con bloqueo, así dos aceptaciones simultáneas no dejan el viaje con plazas negativas. Sin vacantes, el servidor responde `409 NO_SEATS_AVAILABLE`.
- **Sin conexión.** Pedir, aceptar, rechazar y cancelar funcionan offline y se mandan al volver la red. Si el servidor rechaza el cambio (por ejemplo, porque el viaje se llenó mientras tanto), la pantalla dice por qué y vuelve al estado real.
- **Notificaciones push (FCM).**
  - El backend envía mensajes data-only, post-commit, ante una nueva solicitud, una aceptación y un rechazo, con el Firebase Admin SDK. Sin credenciales, registra los envíos en modo log.
  - La app sincroniza el token con reintento vía WorkManager.
  - Pide el permiso `POST_NOTIFICATIONS` una sola vez y en contexto: al solicitar un asiento o al publicar un viaje (RNF08). Si se rechaza, lo avisa y la app sigue funcionando.
  - Al recibir una push refresca Room. Al tocarla, abre el panel del conductor o Mi viaje.

### Requisitos alcanzados

Criterios de aceptación de la preentrega:

| Requisito | Criterio de aceptación | Estado |
| --- | --- | --- |
| RF01 | Valida en el cliente el dominio `@uade.edu.ar` y la política de contraseña antes de enviar | ✅ |
| RF01 | La cuenta queda pendiente y no puede iniciar sesión hasta validar el enlace del correo | ✅ |
| RF01 | Con la sesión iniciada, la app abre sin volver a pedir credenciales (token cifrado y perfil en Room) | ✅ |
| RF01 | Recuperar la contraseña sin revelar si el correo está registrado | ✅ |
| RF02 | El viaje se guarda en Room y se envía al servidor. Sin conexión queda pendiente de sincronizar, visible y sin bloquear la interfaz | ✅ |
| RF03 | La lista se actualiza sola al cambiar un filtro. Si no hay resultados, muestra un estado vacío con mensaje y sugerencia | ✅ |
| RF04 | Al aceptar se descuenta la vacante en el modelo y en la interfaz | ✅ Con conexión es inmediato. Sin conexión, el descuento se ve al sincronizar (ver Limitaciones) |
| RF04 | El viaje confirmado y el contacto se pueden consultar sin conexión | ✅ |
| RF04 | El conductor recibe una push con la solicitud y al tocarla se abre su panel | ✅ Requiere las credenciales de Firebase (ver Limitaciones) |
| RF04 | El pasajero recibe una push con el resultado y al tocarla se abre su viaje | ✅ Requiere las credenciales de Firebase |
| RF04 | Las push solo llegan si el usuario dio el permiso | ✅ |

Requisitos no funcionales:

| Requisito | Cómo se cumple |
| --- | --- |
| RNF01 · Usabilidad | Material 3 con la guía del Figma. Las acciones principales van abajo, al alcance del pulgar. Objetivos táctiles de 48 dp, `contentDescription` en lo accionable y contraste de 4,5:1 o más, verificado por `ThemeContrastTest`. |
| RNF02 · Persistencia | Room guarda el perfil, el catálogo, las reservas y los viajes, y los datos sobreviven a reinicios y cierres forzados. |
| RNF03 · Offline First | Toda la lectura sale de Room. Los banners de sin conexión no son intrusivos, las escrituras pendientes se envían con `SyncWorker` y los errores vuelven como `AppResult`, sin excepciones no controladas. |
| RNF04 · Rendimiento | Las listas usan `LazyColumn` y el I/O corre en coroutines sobre un dispatcher inyectado. |
| RNF05 · Seguridad y validación | Dominio `@uade.edu.ar`, validación de campos en la app y en el servidor, null safety y JWT cifrado. |
| RNF06 · Mantenibilidad | MVVM + Clean Architecture por capas, con tests unitarios de dominio, ViewModels y backend. |
| RNF07 · Privacidad | La patente y el teléfono solo con la reserva aceptada. En los listados, nombre e inicial del apellido. |
| RNF08 · Permisos en contexto | `POST_NOTIFICATIONS` se pide la primera vez que se solicita un asiento o se publica un viaje, con una explicación previa. Si se rechaza, la app sigue funcionando y el estado se ve en la tarjeta del inicio. |

---

## Decisiones

- **Reparto por funcionalidad y no solo por capa.** En la preentrega cada uno tenía una capa. Para que nadie dependa de que los otros tres terminen y para que todos conozcan todas las capas en la defensa, cada uno hace un RF completo y su rol de la preentrega queda como revisor de esa capa.
- **Cambio de roles (punto 4.15).** La preentrega no le asignaba el backend a nadie. Gustavo armó la base (Docker, seguridad, errores) y cada integrante hizo los endpoints de su RF.
- **Spring Boot y no Gin.** El equipo ya usa Spring Boot 3.5 con JWT en Desarrollo de Aplicaciones II, el SDK de Firebase Admin para Java es el oficial más completo y Spring resuelve correo, validación y seguridad.
- **Ids generados en el teléfono y `PUT` idempotente.** Un viaje o una reserva creados sin conexión tienen id desde el primer momento, y reintentar el envío nunca crea un duplicado.
- **El dominio de la app repite las reglas del servidor** (`SeatRequestRule`) para avisar antes de mandar algo que va a ser rechazado. La decisión final siempre es del servidor.
- **Backend falso en debug.** Las pantallas se pudieron hacer en paralelo con los endpoints, sin esperar a que el backend de cada RF estuviera mergeado.
- **Navegación y pantallas según el Figma.** La primera versión de las pantallas no seguía el diseño. Se rehicieron todas con la estructura del mockup y la guía de alta fidelidad:
  - el login con encabezado;
  - el registro en dos pasos;
  - el feed como inicio del pasajero;
  - Mis viajes como pestaña;
  - el selector de modo arriba.

  Se quitaron la bienvenida y "Solicitud enviada", porque no estaban en el diseño.
- **Una sola regla para el estado del viaje del pasajero** (`PassengerTripStage`). El inicio, Mi viaje y Mis viajes la usan, así la misma reserva no se muestra distinta según la pantalla. Si la reserva fue rechazada, se muestra el rechazo. Si no, se muestra la cancelación del viaje por parte del conductor, porque el servidor cancela las reservas en cascada.
- **Un viaje es "próximo" hasta 6 h después de la salida.** Así se puede finalizar después de viajar, y un viaje nocturno no desaparece a la medianoche.
- **Textos en género neutro** ("Conductor", "quien maneja"), porque el modelo no tiene género.
- **Finalizar, cancelar un viaje y editar el perfil requieren conexión.** El contrato los define como operaciones en línea. Sin red se avisa y no se pierde nada.

---

## Limitaciones conocidas

- **Calificación mutua y bandeja de notificaciones** (alcances 7 y 8 de la preentrega): no se implementan. La calificación que se muestra viene de los datos de prueba. Por eso, si se rechaza el permiso, el aviso llega a la tarjeta del inicio y no a una bandeja (RNF08).
- **Credenciales de Firebase para push reales.** El envío y la recepción con FCM están implementados de punta a punta, pero las credenciales (`FIREBASE_CREDENTIALS_PATH` en el backend y `mobile/app/google-services.json` en la app) no se suben al repositorio por seguridad. Sin ellas, el backend registra los envíos en modo log, la app compila y funciona con normalidad y el estado actualizado se ve al abrir o refrescar la pantalla. Cómo activarlas: [Notificaciones push](#3-notificaciones-push-opcional). Además, un dispositivo sin Google Play (por ejemplo, GrapheneOS sin *Sandboxed Google Play*) no recibe push.
- **Viajes que nadie finaliza.** No hay cierre automático: un viaje queda abierto hasta que el conductor toca *Finalizar viaje*. Seis horas después de la salida deja de mostrarse como próximo y pasa al historial, pero para el pasajero sigue diciendo *En viaje*.
- **Filtro por zona y ubicación:** no se implementan. El feed filtra por sede, sentido, turno y fecha. El barrio de destino se escribe a mano y no se usa la ubicación del teléfono.
- **Editar un viaje publicado:** no existe en el contrato. El conductor puede cancelarlo y publicar otro.
- **Aceptar sin conexión:** la reserva queda aceptada al instante en el teléfono, pero el contador de lugares se actualiza recién al sincronizar, porque lo calcula el servidor con bloqueo.
- **Datos del conductor:** la carrera y la cantidad de viajes no están en el contrato, así que el detalle no los muestra.
- **Lista de carreras:** el selector del registro y del perfil usa una lista fija en `strings.xml`.
- **Perfil sin conexión:** se puede leer, pero guardar cambios requiere conexión.
- **Paquete `com.example.uniride`:** alcanza para el TP, pero Google Play no lo acepta.

---

## Forma de trabajo

- Ramas `feat/`, `fix/`, `refactor/`, `test/`, `docs/` y `chore/` desde `develop`, con Pull Request y revisión. `main` recibe solo las entregas.
- Commits en [Conventional Commits](https://www.conventionalcommits.org/).
- Un PR toca `mobile/` o `backend/`. Si cambia el contrato, `docs/API.md` se actualiza en el mismo PR.
- El checklist de revisión está en [`docs/CONVENCIONES.md`](docs/CONVENCIONES.md) §12 y en la plantilla de PR.
