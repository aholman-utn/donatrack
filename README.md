# TP ANUAL [link](https://suriweb.com.ar/archivos/general/DDS-TP-Anual-2026-CursoK3002-Entrega1.pdf)
GRUPO 8: 
- Emilio Alberto Maidana 209.063-6
- Matías Santana 178.361-0
- Ignacio durandez 208.966-0
- Eduardo Gaidano 213.723-9
- Lautaro Corfield 175.519-5
- Anabella Muñoz Holman 215.594-1
- German Fabrizio Gomez 203.684-8
- Lucas Pangaro 164.142-6


# Donatrack

Sistema de gestión de donaciones desarrollado con Spring Boot.

---

## ⚙️ Requisitos Previos

- **Java JDK 21** (Amazon Corretto 21 o similar)
- **Maven 3.9+** (incluido via Maven Wrapper en el proyecto)

---

## 🛠️ Configuración del entorno

### 1. Verificar que tenés un JDK 21 instalado

```bash
# Verificar si javac está disponible
javac -version
```

Si `javac` no se encuentra, necesitás configurar `JAVA_HOME` apuntando a un JDK 21. En este proyecto usamos Corretto 21:

```bash
export JAVA_HOME=~/.jdks/corretto-21.0.9
export PATH=$JAVA_HOME/bin:$PATH
```

> **Tip:** Agregá esas líneas a tu `~/.bashrc` o `~/.zshrc` para que sea permanente.

### 2. Verificar la configuración

```bash
java -version   # Debería mostrar openjdk 21.x.x
javac -version  # Debería mostrar javac 21.x.x
```

---

## � Compilar el proyecto

El proyecto incluye un Maven Wrapper (`mvnw`), así que no necesitás instalar Maven globalmente.

```bash
# Compilar sin ejecutar tests
./mvnw clean compile

# Compilar e instalar en el repositorio local (sin tests)
./mvnw clean install -DskipTests
```

---

## 🧪 Ejecutar los tests

El proyecto usa **JUnit 5** con `maven-surefire-junit5-tree-reporter` para una salida en formato de árbol legible.

### Correr todos los tests

```bash
./mvnw test
```

### Correr una clase de test específica

```bash
./mvnw test -Dtest=DonacionTest
```

### Correr un método de test específico

```bash
./mvnw test -Dtest=DonacionTest#testSegmentarDonacion
```

---
# Para ejecutar los servicios
./mvnw spring-boot:run -pl servicio-donaciones                                  
./mvnw spring-boot:run -pl servicio-incentivos                                  
./mvnw spring-boot:run -pl servicio-notificaciones                                  
./mvnw spring-boot:run -pl servicio-logistica
./mvnw spring-boot:run -pl api-gateway
./mvnw spring-boot:run -pl servicio-iam


## Capas
### 🛂 Controller.
**Responsabilidades:**
- Recibir peticiones HTTP y devolver respuestas HTTP.
- Validar y transformar los datos de entrada (DTO → dominio).
- Delegar la lógica al Service.

**Lo que NO hace:**
- No contiene lógica de negocio.
- No accede directamente al repositorio.

Las rutas están centralizadas en DonanteRoutes para tenerlas en un solo lugar

---

## 📁 Estructura del proyecto

```
src/
├── main/
│   ├── java/com/tp/donatrack/
│   │   ├── DonatrackApplication.java        # Clase principal
│   │   ├── controllers/                     # Controladores REST
│   │   ├── domain/                          # Modelo de dominio
│   │   │   ├── bien/                        # Bienes (duraderos, perecederos)
│   │   │   ├── contacto/                    # Medios de contacto
│   │   │   ├── donacion/                    # Donaciones y segmentación
│   │   │   ├── donante/                     # Donantes
│   │   │   ├── entidad/                     # Entidades beneficiarias
│   │   │   ├── necesidad/                   # Necesidades
│   │   │   ├── notificacion/                # Notificaciones
│   │   │   ├── persona/                     # Personas (humana, jurídica)
│   │   │   └── ubicacion/                   # Ubicaciones
│   │   ├── repositories/                    # Repositorios
│   │   └── services/                        # Servicios de negocio
│   └── resources/
│       └── application.yaml                 # Configuración de la aplicación
└── test/
    └── java/com/tp/donatrack/               # Tests unitarios
```

---

## 🎨 Bocetos de Interfaz de Usuario

Los bocetos de las pantallas del sistema se encuentran en la carpeta `bocetos/`. Son archivos HTML estáticos que se abren directamente en el navegador sin necesidad de levantar ningún servidor.

### Cómo acceder

```bash
# Abrir la landing page (índice de todos los bocetos)
xdg-open bocetos/index.html
```

O simplemente hacé doble clic en `bocetos/index.html` desde el explorador de archivos.

### Pantallas disponibles

| Rol     | Pantalla                | Archivo                            |
|---------|-------------------------|------------------------------------|
| Público | Landing Page            | `bocetos/index.html`               |
| Público | Inicio de Sesión        | `bocetos/login.html`               |
| Público | Registro                | `bocetos/registro.html`            |
| Donante | Dashboard               | `bocetos/donante-dashboard.html`   |
| Donante | Mis Donaciones          | `bocetos/donante-donaciones.html`  |
| Donante | Entidades Beneficiarias | `bocetos/donante-entidades.html`   |
| Entidad | Dashboard               | `bocetos/entidad-dashboard.html`   |
| Entidad | Gestión de Necesidades  | `bocetos/entidad-necesidades.html` |
| Entidad | Donaciones Asignadas    | `bocetos/entidad-donaciones.html`  |
| Admin   | Dashboard               | `bocetos/admin-dashboard.html`     |
| Admin   | Gestión de Donantes     | `bocetos/admin-donantes.html`      |
| Admin   | Registro de Donaciones  | `bocetos/admin-donaciones.html`    |
| Admin   | Importación CSV         | `bocetos/admin-importar.html`      |

---

## 🔧 Tecnologías

- **Java 21**
- **Spring Boot 3.4.5**
- **Lombok** (generación de getters/setters/constructores)
- **JUnit 5** (testing)
- **Maven** (gestión de dependencias y build)
- **Springdoc OpenAPI** (documentación de API REST con Swagger UI)

## API disponible

### Importar donantes por CSV

```http
POST /donantes/importar
Content-Type: multipart/form-data
```

Parametro:

| Campo | Tipo | Descripcion |
| --- | --- | --- |
| `file` | CSV | Archivo con donantes a importar |

Ejemplo:

```powershell
curl.exe -X POST http://localhost:8080/donantes/importar `
  -F "file=@C:\ruta\a\donantes.csv"
```

### Formato esperado del CSV

El importador saltea la primera linea como cabecera y procesa las filas siguientes:

```csv
tipoPersona,tipoDoc,documento,nombre,email,telefono
HUMANA,DNI,12345678,Juan Perez,juan@example.com,111
JURIDICA,CUIT,30-12345678-9,ONG Donar,contacto@ong.org,222
```

Columnas:

| Columna | Uso actual |
| --- | --- |
| `tipoPersona` | `HUMANA` crea una `PersonaHumana`; otro valor crea una `PersonaJuridica`. |
| `tipoDoc` | Se lee desde el CSV, pero actualmente no se persiste. |
| `documento` | Para persona humana se limpian caracteres no numericos y se guarda como numero de documento. |
| `nombre` | Nombre completo o razon social. |
| `email` | Medio de contacto y clave usada para buscar donantes existentes. |
| `telefono` | Medio de contacto telefonico. |

Al crear un donante nuevo desde CSV, el servicio genera una password temporal y envia una notificacion de bienvenida usando el `NotificacionService`.

Nota: en esta branch el servicio ya busca si existe un donante por email; la rama de actualizacion del donante existente esta indicada en el codigo como pendiente.

## Modelo de dominio

### Donantes y personas

- `domain/donante/Donante`: entidad que vincula el registro de donante con una `Persona`.
- `domain/persona/Persona`: clase base abstracta con notificaciones, direccion y medios de contacto.
- `PersonaHumana`: representa personas fisicas.
- `PersonaJuridica`: representa organizaciones con tipo, razon social y rubro.
- `TipoPersona`: enum para distinguir tipos de persona.
- `TipoOrganizacion`: enum para clasificar organizaciones como gubernamental, ONG, empresa o institucion.

### Bienes

- `Bien`: clase abstracta con nombre, descripcion, foto y subcategoria.
- `BienDuradero`: segmenta por `EstadoBien`.
- `BienPerecedero`: segmenta por fecha de vencimiento.
- `ClaveAgrupacion`: record que agrupa por subcategoria y criterio de segmentacion.
- `Categoria`, `SubCategoria` y `Unidad`: clasifican los bienes.

### Donaciones

- `Donacion`: recibe una lista de bienes y genera automaticamente sus `DonacionSegmentada`.
- `DonacionSegmentada`: agrupa bienes compatibles y puede adjudicarse a una entidad beneficiaria.
- `EstadoDonacion`: indica si la donacion general esta pendiente o adjudicada.
- `EstadoDonacionSegmentada`: indica el estado de cada segmento.

La segmentacion actual agrupa bienes por:

```text
subcategoria + criterio propio del bien
```

Ejemplos:

- Bien duradero: subcategoria + estado.
- Bien perecedero: subcategoria + fecha de vencimiento.

### Entidades beneficiarias y necesidades

- `EntidadBeneficiaria`: recibe donaciones segmentadas y administra necesidades.
- `NecesidadMaterial`: base para necesidades.
- `NecesidadRecurrente`: necesidad con periodo.
- `NecesidadExtraordinaria`: necesidad con causa puntual.
- `EstadoNecesidad`: estado de satisfaccion de la necesidad.

### Notificaciones

- `Notificacion`: mensaje con asunto, cuerpo, fecha y tipo.
- `TipoNotificacion`: clasifica la notificacion.
- `iNotificador`: interfaz strategy para enviar notificaciones.
- `NotificadorEmail`, `NotificadorTelefono`, `NotificadorWhatsApp`: implementaciones concretas.
- `TipoNotificador`: enum para seleccionar el canal.
- `NotificacionService`: resuelve el notificador por tipo y envia la notificacion.

## API Gateway

### Estrategia de Ruteo y Fallback (Render vs Local)

El servicio de Logística cuenta con un entorno principal en la nube y una instancia local de respaldo. El Gateway utiliza **Resilience4j** para implementar un patrón de **Circuit Breaker** que decide dinámicamente hacia dónde enviar el tráfico, garantizando que el servicio no se interrumpa:

1. **Intento Principal (Nube):** Por defecto, toda petición hacia `/api/logistica/**` es enrutada a la instancia alojada en la nube ([https://servicio-logistica-latest.onrender.com](https://servicio-logistica-latest.onrender.com)).
2. **Detección de Fallos:** Si la instancia en Render se cae, agota el tiempo de espera (timeout de 35s), o es suspendida (devolviendo un error `403` o `500+`), el Circuit Breaker detecta la anomalía y "abre" el circuito para proteger el sistema.
3. **Preservación de la Ruta:** En el momento exacto en que la petición falla, un filtro global personalizado (`OriginalPathFilter`) captura la URL original solicitada por el cliente y la resguarda inyectándola en el header `X-Original-Path`.
4. **Desvío Automático (Localhost):** La petición es desviada internamente hacia el `FallbackController`. Este controlador lee el header original y redirige el tráfico de manera transparente hacia la instancia local de Logística (`http://localhost:8083`), manteniendo intactos los parámetros, cabeceras y el cuerpo de la petición.

> **Alta Disponibilidad:** Gracias a este mecanismo de *failover*, si el proveedor en la nube sufre una interrupción o suspende la cuenta, el Gateway conmuta automáticamente el tráfico al entorno local, haciendo que la caída sea completamente imperceptible para el usuario final.
## Estructura del proyecto

```text
src/main/java/com/tp/donatrack
|-- DonatrackApplication.java
|-- ImportacionResponseDTO.java
|-- controllers
|   `-- DonanteController.java
|-- repositories
|   `-- DonanteRepository.java
|-- services
|   |-- DonanteService.java
|   |-- DonacionService.java
|   |-- NotificacionService.java
|   `-- PersonaService.java
`-- domain
    |-- bien
    |-- donacion
    |-- donante
    |-- entidad
    |-- necesidad
    |-- notificacion
    |-- notificador
    |-- persona
    `-- ubicacion
```

## Configuracion

Archivo principal:

```text
src/main/resources/application.yaml
```

Configuracion actual:

- Nombre de aplicacion: `donatrack`
- Maximo tamano de archivo multipart: `10MB`
- Maximo tamano de request multipart: `10MB`

### Base de datos (desarrollo local)

Los servicios con persistencia JPA (`servicio-donaciones` y `servicio-notificaciones`) se conectan a una base MySQL local. La configuración está en el `application.properties` de cada servicio (host `localhost:3306`).

Para levantar un MySQL local con Docker:

```bash
docker compose -f herramientas/docker-compose.yml up mysql -d
```

> La base de datos de producción todavía no está definida. Cuando se elija un proveedor, la conexión se externalizará por configuración.

---

## 📡 API REST - Swagger UI

El proyecto expone su documentación de API automáticamente mediante Swagger UI.

### Levantar el servicio

```bash
export JAVA_HOME=~/.jdks/corretto-21.0.9
export PATH=$JAVA_HOME/bin:$PATH
./mvnw spring-boot:run -pl servicio-donaciones
```

### Acceder a Swagger

Una vez levantado el servicio, abrí en el navegador:

| Recurso | URL |
|---------|-----|
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |

### Puertos por servicio

| Servicio                | Puerto |
|-------------------------|--------|
| servicio-donaciones     | 8080   |
| servicio-incentivos     | 8081   |
| servicio-notificaciones | 8082   |
| servicio-logistica      | 8083   |
| api-gateway             | 8084   |
| servicio-iam            | 8085   |

---

## ☁️ Servicios desplegados (Render)

| Servicio    | URL desplegada | Swagger |
|-------------|----------------|---------|
| Donaciones  | https://donaciones-lfmk.onrender.com | https://donaciones-lfmk.onrender.com/swagger-ui/index.html |
| Logística   | https://servicio-logistica-latest.onrender.com | [Ver Swagger](https://servicio-logistica-latest.onrender.com/swagger-ui/index.html) |
### Landing / App web

La interfaz web (landing y bocetos) se sirve desde el servicio de donaciones:

| Recurso | URL |
|---------|-----|
| Landing (raíz, redirige) | https://donaciones-lfmk.onrender.com/ |
| Landing (directo) | https://donaciones-lfmk.onrender.com/app/index.html |

> Nota: en el plan gratuito de Render el servicio se duerme tras 15 min sin tráfico. La primera request tras dormir puede tardar ~30 segundos (cold start).

---

## 📧 Configuración de Email (Resend)

El servicio de notificaciones envía emails reales usando [Resend](https://resend.com).

### Configurar para desarrollo local

1. Crear una cuenta gratuita en https://resend.com (100 emails/día gratis)
2. Obtener tu API key desde el dashboard de Resend
3. Configurar la variable de entorno antes de levantar el servicio:

```bash
export RESEND_API_KEY=tu_api_key_aca
```

4. Si no configurás la variable, el servicio usa un provider simulado que imprime en consola.

### Nota
La API key del equipo está en el archivo `SECRETS.md` (no se sube al repo). Pedila al grupo.

### Probar envío de email paso a paso

1. Levantar RabbitMQ:
```bash
docker compose -f herramientas/docker-compose.yml up rabbitmq -d
```

2. Exportar la API key (en la misma terminal donde vas a levantar el servicio):
```bash
export RESEND_API_KEY=tu_api_key_aca
```

3. Levantar el servicio de notificaciones:
```bash
./mvnw spring-boot:run -pl servicio-notificaciones
```

4. Enviar un mensaje de prueba a la cola. Entrar al panel de RabbitMQ en http://localhost:15672 (user: `guest`, pass: `guest`), ir a **Queues → notificaciones.queue → Publish message** y pegar:
```json
{
  "medio": "EMAIL",
  "destinatario": "tu-email@gmail.com",
  "mensaje": "Prueba de notificación por email desde DonaTrack",
  "asunto": "Test DonaTrack",
  "idPersona": 1
}
```

5. Verificar que llegó el email a tu casilla (revisar spam). En los logs del servicio deberías ver: `Email enviado exitosamente a ...`

**Nota sobre el sender de prueba:** con la cuenta gratuita de Resend y el sender `onboarding@resend.dev`, solo se pueden enviar emails a la dirección con la que se registró la cuenta. Para enviar a otros destinatarios, se necesita verificar un dominio propio.

**Límites del plan gratuito de Resend:** 100 emails/día, 3.000 emails/mes. La API key no vence.

---

## 🐇 Ver mensajes en la cola (RabbitMQ / CloudAMQP)

Los servicios se comunican de forma asíncrona a través de RabbitMQ (en la nube, vía CloudAMQP). Estas son las colas del sistema:

| Cola | Productor | Consumidor |
|------|-----------|------------|
| `notificaciones.queue` | donaciones / incentivos | notificaciones |
| `logistica.planificar.queue` | donaciones (cron de lotes) | logística |
| `donaciones.logistica.eventos.queue` | logística (eventos de ruta/entrega) | donaciones |

### Cómo inspeccionar un mensaje manualmente

> **Importante:** el servicio **consumidor** de la cola debe estar **apagado**. Si está corriendo, consume el mensaje al instante (Consumers = 1) y la cola queda vacía, por lo que no vas a poder verlo. Con el consumidor apagado, el mensaje queda retenido (Messages Ready = 1) y se puede leer.

1. Entrar al **RabbitMQ Manager** de CloudAMQP: desde el panel de la instancia (`cloudamqp.com` → instancia → **RabbitMQ Manager**).
2. Ir a **Queues** y confirmar que la cola a probar tiene **Consumers = 0** (es decir, el servicio consumidor está apagado).
3. Abrir la cola, por ejemplo `donaciones.logistica.eventos.queue`.
4. En **Publish message**, completar:
   - **Delivery mode:** `Persistent`
   - **Properties:** `{ "content_type": "application/json" }` *(o dejarlo vacío)*
   - **Payload encoding:** `String`
   - **Payload:**
     ```json
     {"tipoEvento":"INICIO_RUTA","donacionSegmentadaId":1,"entidadBeneficiariaId":10,"timestamp":"2026-10-05T12:00:00","detalles":"Prueba manual"}
     ```
   - Clic en **Publish message**.
5. Volver a **Queues**: la cola debería mostrar **Messages Ready = 1**.
6. Abrir la cola → sección **Get messages**:
   - **Mode:** `Reject and Requeue` *(lee el mensaje sin eliminarlo de la cola)*
   - **Encoding:** `Auto string/base64`
   - **Messages:** `1`
   - Clic en **Get message(s)** → se muestra el payload JSON publicado.

> **Nota:** el campo **Properties** espera JSON (`{ "content_type": "application/json" }`). Escribirlo como texto plano (`content_type = application/json`) produce el error *"input must be json"*.

### Probar el flujo desde el código (productor real)

Esta prueba levanta `servicio-donaciones` y hace que **publique un mensaje real** en `logistica.planificar.queue` (lo mismo que haría el cron en producción), en vez de publicarlo a mano. Sirve para verificar de punta a punta que el servicio se conecta a la base, encuentra las donaciones y las encola.

El cron real corre a las 8:00 AM. Para no esperar, el script lo dispara **apenas arranca el servicio** mediante la propiedad `donatrack.cron.donaciones-listas.ejecutar-al-iniciar=true` (por defecto está en `false`, así que en producción no cambia nada).

#### 1. Configurar credenciales locales (una sola vez)

Las credenciales no se versionan. Creá el archivo **`herramientas/.env.local`** (está en `.gitignore`) con tus valores:

```dotenv
# Base de datos (TiDB Cloud / MySQL)
DB_URL="jdbc:mysql://<HOST>:4000/donatrack?sslMode=VERIFY_IDENTITY"
DB_USER="<USUARIO>.root"
DB_PASSWORD="<TU_PASSWORD>"
DB_DDL_AUTO=update
```

> Los valores de `HOST`, `USUARIO` y `PASSWORD` son los mismos que usás para conectarte a la base desde Workbench/DBeaver (pestaña *Connect* del cluster en TiDB Cloud). La conexión a CloudAMQP (RabbitMQ) ya viene configurada por defecto en `application.properties`.

#### 2. Cargar datos de prueba

El productor solo encola si hay al menos una donación segmentada en estado `LISTA_PARA_ENTREGAR` con una entidad beneficiaria que tenga dirección válida. El script SQL `herramientas/seed-prueba-cola.sql` deja esa fila lista (IDs fijos 9001).

Con el **servicio apagado**, ejecutá el contenido de `herramientas/seed-prueba-cola.sql` en tu cliente de base (Workbench/DBeaver) conectado a `donatrack`. Si las tablas todavía no existen, levantá el servicio una vez (paso 3) para que Hibernate las cree y después corré el seed.

#### 3. Dejar apagado el consumidor

Para que el mensaje **quede retenido** y se pueda ver, el consumidor (`servicio-logistica`) debe estar apagado: en el RabbitMQ Manager, la cola `logistica.planificar.queue` debe tener **Consumers = 0**. Si hay una instancia desplegada (Render) o de un compañero conectada al mismo CloudAMQP, va a consumir el mensaje al instante.

#### 4. Levantar el productor

```bash
./herramientas/rabbit-producer-test.sh up     # compila commons, levanta donaciones y dispara el envío al arrancar
./herramientas/rabbit-producer-test.sh logs    # seguir el log en vivo (Ctrl+C para salir)
```

En el log vas a ver:

```
Started DonatrackApplication ...
Ejecución inmediata al iniciar habilitada (...ejecutar-al-iniciar=true).
Iniciando procesamiento de cron para donaciones listas para entregar...
Se enviaron exitosamente 1 donaciones.
```

El script además deja el cron acelerado a **cada minuto** como respaldo, así que seguirá publicando un mensaje por minuto mientras el servicio esté arriba.

#### 5. Ver el mensaje en CloudAMQP

En el RabbitMQ Manager, abrí `logistica.planificar.queue`:
- Si nadie la consume, **Messages Ready** crece (1 por minuto) y podés leer el payload con **Get messages** (Mode `Reject and Requeue`).
- Si **Consumers ≥ 1**, el mensaje se consume al instante: igual podés confirmar el flujo mirando el gráfico **Message rates** (picos de *Publish*).

#### 6. Apagar el productor al terminar

```bash
./herramientas/rabbit-producer-test.sh down
```

> **Limpieza de datos:** el final de `herramientas/seed-prueba-cola.sql` tiene los `DELETE` para borrar las filas de prueba (IDs 9001) cuando termines.

#### Problemas comunes

| Síntoma en el log | Causa | Solución |
|-------------------|-------|----------|
| `Access denied for user ... (using password: YES)` | Usuario/contraseña incorrectos en `.env.local` | Copiar el usuario y contraseña exactos desde la pestaña *Connect* de TiDB (los mismos del Workbench). |
| `Access denied ... (using password: NO)` | No se cargó `DB_PASSWORD` | Verificar que `herramientas/.env.local` exista y tenga la variable. |
| `No se encontraron donaciones listas para entregar` | No hay datos de prueba | Correr `herramientas/seed-prueba-cola.sql`. |
| `Se descartaron N donaciones ... por no tener dirección` | La entidad no tiene dirección válida | Revisar que el seed haya insertado la dirección (`calle1` no vacío). |
| `symbol: method getNombre() ... class Nivel` | Artefacto `commons` viejo en `~/.m2` | El script ya reinstala `commons`; si falla, correr `./mvnw -pl commons -am install -DskipTests`. |

---

## 🐳 Docker Compose

Para levantar todos los servicios de la aplicación de forma local usando Docker, podés usar el `docker-compose.yml` de la raíz.

Para que funcione correctamente, es obligatorio tener el archivo `.env` configurado con las variables necesarias (podés usar `.env.example` como base).

### Pasos para levantar el entorno:

1. **Configurar el archivo `.env`**: Asegurate de completar las variables en el archivo `.env` en la raíz del proyecto.
2. **Levantar los servicios**: Ejecutá el siguiente comando desde la raíz:

```bash
docker compose up -d
```

Esto construirá las imágenes de los servicios y los levantará en la red correspondiente, cargando las variables del `.env` automáticamente.

## 💻 Frontend
El frontend de DonaTrack (interfaz de usuario y panel de administración) está desarrollado como una Single Page Application (SPA).

Podés acceder al código fuente en el siguiente repositorio:
🔗 **[react-donatrack](https://github.com/lautaro-corfield/react-donatrack)**