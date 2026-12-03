# Colecciones Postman — DonaTrack (REST y gRPC)

Este directorio contiene los artefactos de prueba para `servicio-donaciones` (`:8080`) y `servicio-incentivos` (HTTP `:8081` / gRPC `:9081`).

---

## 1. Archivos incluidos

* `DonaTrack_REST.postman_collection.json`: Colección **Postman v2.1** con los endpoints REST vigentes.
* `DonaTrack_Local.postman_environment.json`: Entorno local con URLs, `service_token` y variables de prueba.
* **Contrato gRPC:** `../commons/src/main/proto/incentivos_donaciones.proto` *(Postman no exporta requests gRPC en formato Collection v2.1; se importan directamente desde el `.proto` en una colección multiprotocolo)*.

---

## 2. Cómo importar en Postman

### A. Colección REST y Entorno
1. En Postman: **Import** → seleccionar `DonaTrack_REST.postman_collection.json` y `DonaTrack_Local.postman_environment.json`.
2. Seleccionar el entorno **DonaTrack - Local** arriba a la derecha.

### B. Contrato gRPC (`ServicioIncentivos`)
1. En Postman: **New** → **gRPC** (o **Import** → seleccionar `commons/src/main/proto/incentivos_donaciones.proto`).
2. En **Server URL**, ingresar `{{incentivos_grpc_url}}` (en local: `grpc://localhost:9081`, **sin TLS** / plaintext `h2c`).
3. En la pestaña **Service definition**, verificar que aparezcan los 3 métodos de `com.tp.donatrack.grpc.ServicioIncentivos`:
   * `EvaluarEventoDonacion`
   * `ActualizarDatosDonante`
   * `SincronizarMetricasDonante`
4. Guardar los 3 requests en una colección multiprotocolo de Postman.

---

## 3. Autenticación gRPC (`service_token`)

`GrpcJwtServerInterceptor` valida un JWT HS256 firmado con `jwt.secret` y exige el scope **`DONACIONES_INCENTIVOS`**.
En cada request gRPC, configurar en la pestaña **Metadata**:

| Key | Value |
| :--- | :--- |
| `authorization` | `Bearer {{service_token}}` |

> **Importante:** Nunca versionar tokens reales ni `jwt.secret` en el repositorio. Cargar `service_token` únicamente en la sesión local del entorno.

---

## 4. Mensajes de ejemplo gRPC

> ⚠️ **Advertencia:** `EvaluarEventoDonacion`, `ActualizarDatosDonante` y `SincronizarMetricasDonante` **modifican estado** en la base de datos de Incentivos. Usar siempre `donante_prueba_id` (`99999`) y eventos descartables.

### 4.1 `EvaluarEventoDonacion` — `DONACION_REGISTRADA`
Evalúa `MisionRacha`, `MisionCompletitud` y `MisionHabilDonador`:
```json
{
  "event_id": "{{evento_id_prueba}}",
  "tipo_evento": "DONACION_REGISTRADA",
  "donante_id": 99999,
  "donacion_id": 1001,
  "fecha_evento": "2026-12-02",
  "nombre_donante": "Donante Prueba",
  "indicadores": {
    "cantidad_bienes_total": 5,
    "cantidad_categorias_unicas": 2,
    "meses_consecutivos_racha": 1,
    "cantidad_donaciones_entregadas": 0
  }
}
```

### 4.2 `EvaluarEventoDonacion` — `ENTREGA_CONFIRMADA`
Evalúa `MisionDonacionesExitosas`:
```json
{
  "event_id": "entrega-conf-99999-1",
  "tipo_evento": "ENTREGA_CONFIRMADA",
  "donante_id": 99999,
  "donacion_segmentada_id": 5001,
  "fecha_evento": "2026-12-02",
  "nombre_donante": "Donante Prueba",
  "indicadores": {
    "cantidad_bienes_total": 5,
    "cantidad_categorias_unicas": 2,
    "meses_consecutivos_racha": 1,
    "cantidad_donaciones_entregadas": 1
  }
}
```

### 4.3 `ActualizarDatosDonante`
```json
{
  "donante_id": 99999,
  "nombre_donante": "Donante Prueba",
  "contacto": {
    "medio": "EMAIL",
    "destinatario": "prueba@donatrack.com",
    "id_persona": 99999
  }
}
```

### 4.4 `SincronizarMetricasDonante`
```json
{
  "donante_id": 99999,
  "total_donaciones_registradas": 3,
  "total_donaciones_exitosas": 1,
  "entidades_ayudadas_count": 1,
  "entidades_ayudadas_ids": [10],
  "donaciones_mes_actual": 1,
  "mes_periodo_actual": 12,
  "anio_periodo_actual": 2026,
  "comparaciones_mensuales": [
    { "anio": 2026, "mes": 12, "cantidad_donaciones": 1 }
  ]
}
```

---

## 5. Prueba de Idempotencia

1. Enviar `EvaluarEventoDonacion` con `event_id: "test-idemp-001"`.
2. Repetir **exactamente el mismo mensaje** con `event_id: "test-idemp-001"`.
3. **Resultado esperado:** Devuelve exactamente la misma `EvaluacionMisionResponse` sin incrementar progreso, sin duplicar `MisionCompletada`, sin reenviar RabbitMQ ni n8n.
4. Cambiar `event_id` a `"test-idemp-002"` para verificar una nueva evaluación.

---

## 6. Entornos (Local vs. Render) y Alcance de la Prueba

* **Local:** Postman se conecta directamente a `grpc://localhost:9081` (sin TLS).
* **Render:** El puerto gRPC (`9081`) es interno en la red privada entre servicios; **no debe configurarse como endpoint HTTP público** ni usarse `onrender.com:9081`.
* **Prueba directa vs. Integración:** Probar `ServicioIncentivos` desde Postman valida el servidor gRPC y sus interceptores. Para validar el cliente `IncentivosGrpcClient` de `servicio-donaciones`, ejecutar el flujo real de entrega desde `servicio-donaciones` (`POST /donaciones/entregar`).

---

## 7. ServicioDonaciones (gRPC Bidireccional — Puerto `9080`)

`servicio-donaciones` expone el servidor gRPC `com.tp.donatrack.grpc.ServicioDonaciones` en `grpc://localhost:9080` (sin TLS).

* **Scope requerido en JWT:** `INCENTIVOS_DONACIONES`
* **Método:** `ActualizarPerfilGamificacionDonante`
* **Ejemplo de mensaje:**
```json
{
  "donante_id": 99999,
  "mision_actual_id": 2,
  "progreso": 0.0,
  "nivel": "COLABORADOR"
}
```
