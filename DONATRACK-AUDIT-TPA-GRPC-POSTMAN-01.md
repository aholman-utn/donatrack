# AUDITORÍA INTEGRAL: `DONATRACK-AUDIT-TPA-GRPC-POSTMAN-01`
**Modalidad:** AUDIT — READ ONLY | **Alcance:** Entregas 2, 3 y 7 del TPA 2026 (`servicio-donaciones` ↔ `servicio-incentivos`)

---

## 1. Dictamen Ejecutivo

* **Exposición REST (Entregas 2 y 3):** **CUMPLE.** `servicio-donaciones` y `servicio-incentivos` exponen todas las APIs REST requeridas para frontend y API Gateway.
* **Postman y Swagger (Entrega 3):** **CUMPLE PARCIALMENTE.** `postman/DonaTrack_REST.postman_collection.json` contiene 23 endpoints vigentes de Donaciones e Incentivos y `postman/README.md` documenta gRPC; faltan en la colección los demás microservicios (`servicio-logistica`, `servicio-notificaciones`, `servicio-iam`).
* **Migración gRPC (Entrega 7):** **CUMPLE PARCIALMENTE.** El canal gRPC unidireccional `Donaciones → Incentivos` (`:9081`) está operativo para `EvaluarEventoDonacion` (`ENTREGA_CONFIRMADA`) con seguridad JWT e idempotencia, pero `ActualizarDatosDonante`, `SincronizarMetricasDonante` y `DONACION_REGISTRADA` aún no tienen invocadores en `servicio-donaciones`.
* **Dependencia Circular:** **ELIMINADA.** `servicio-incentivos` no posee ningún cliente HTTP ni gRPC hacia `servicio-donaciones` (`DonacionesRestClient.java` eliminado).
* **Observabilidad, Monitoreo y Rate Limiting (Entrega 7):** **NO CUMPLE.** No existen dependencias ni configuraciones de Spring Boot Actuator, Micrometer/Prometheus, health checks ni Rate Limiting en `api-gateway` ni en los microservicios.

---

## 2. Inventario REST y gRPC Vigente (Resumen)

| Servicio | Protocolo | Método | Endpoint / RPC | Consumidor | Estado |
|---|---|---|---|---|---|
| `servicio-donaciones` | REST | CRUD / POST | `/donaciones/**`, `/donantes/**`, `/entidades/**`, `/api/necesidades/**`, `/trazabilidad/**`, `/matchmaking/**`, `/api/comprobantes/**` | Frontend / Gateway | **CUMPLE** |
| `servicio-incentivos` | REST | GET | `/incentivos/misiones`, `/incentivos/ranking`, `/incentivos/ranking/mensual`, `/incentivos/ranking/mensual/periodos`, `/incentivos/donantes/{id}/metricas`, `/incentivos/donantes/{id}/insignias` | Frontend / Gateway | **CUMPLE** |
| `servicio-incentivos` | REST | POST | `/incentivos/entrega` | Compatibilidad REST | **MANTENIDO** |
| `servicio-incentivos` | gRPC | RPC | `EvaluarEventoDonacion` | `HttpDonacionEventPublisher` → `IncentivosGrpcClient` | **CUMPLE (Activo)** |
| `servicio-incentivos` | gRPC | RPC | `ActualizarDatosDonante`, `SincronizarMetricasDonante` | `IncentivosGrpcClient` (sin caller en Donaciones) | **PARCIAL (Declarado)** |

---

## 3. Trazabilidad de los 8 Endpoints Históricos

| Integración Histórica (`Incentivos → Donaciones`) | Resolución Actual | Evidencia | Estado |
|---|---|---|---|
| `POST /incentivos/entrega` | Reemplazado en flujo interno por gRPC `EvaluarEventoDonacion` | `HttpDonacionEventPublisher.java:54-70` | **MIGRADO** |
| `GET /donaciones-segmentadas/indicadores/{id}` | Calculado localmente en Donaciones antes de llamar gRPC | `HttpDonacionEventPublisher.java:49-52` | **SUSTITUIDO** |
| `GET /donantes` (Ranking) | Calculado localmente en Incentivos con `MisionCompletada` + `DonanteProyeccion` | `ServicioRanking.java:24-45` | **SUSTITUIDO** |
| `GET /donantes/{id}/contacto-notificacion` | Proyección local `DonanteProyeccion` en Incentivos | `IncentivosService.java:320-332` | **SUSTITUIDO** |
| `GET /donantes/ids-mision-actual` | Consulta local `DonanteProyeccionRepository.findAll()` | `RachaVerificacionService.java:38` | **SUSTITUIDO** |
| `GET /donantes/{id}/fecha-ultima-donacion` | Campo local `DonanteProyeccion.fechaUltimaDonacion` | `RachaVerificacionService.java:60-64` | **SUSTITUIDO** |
| `PUT /donantes/{id}/resetear-progreso-racha` | Reseteo local `donante.setProgreso(0.0)` | `RachaVerificacionService.java:78-80` | **SUSTITUIDO** |
| `GET /donantes/metricas/{donanteId}` | Proyección local `MetricasDonanteProyeccion` en Incentivos | `IncentivosController.java:110-121` | **SUSTITUIDO** *(falta caller de sync en Donaciones)* |

---

## 4. Verificación de Ausencia de Dependencia Circular

* **Inspección estática:** `servicio-incentivos` solo conserva `InsigniasRestClient` (webhook hacia n8n) y `NotificacionQueueClient` (RabbitMQ). Cero referencias a `8080`, `9080` o `DonacionesRestClient`.
* **Proyecciones locales:** `DonanteProyeccion`, `MetricasDonanteProyeccion` y `EventoDonacionProcesado` (con `eventId` único y flags `notificacionDespachada` / `n8nPublicado`) están implementadas en `servicio-incentivos/src/main/java/com/tp/incentivos/domain/proyecciones/`.

---

## 5. Seguridad y Transporte gRPC

* **Autenticación:** `GrpcJwtClientInterceptor` emite JWT HS256 vía `ServiceToken.emitir("DONACIONES_INCENTIVOS")` en metadata `authorization: Bearer <token>`. `GrpcJwtServerInterceptor` valida firma, expiración y `scope`, devolviendo `UNAUTHENTICATED` o `PERMISSION_DENIED`.
* **Transporte:** Puerto `9081` en `h2c` (plaintext HTTP/2) para red interna; `IncentivosGrpcClient` configura deadline de 5 segundos.

---

## 6. Entrega 7: Observabilidad, Monitoreo y Rate Limiting

* **Observabilidad (métricas, trazas, Prometheus/Micrometer):** **NO CUMPLE** (sin dependencias ni configuración).
* **Monitoreo (health checks, autorestart):** **NO CUMPLE** (sin `/actuator/health` ni políticas `restart` en `docker-compose.yml` raíz).
* **Rate Limiting:** **NO CUMPLE** (sin filtros `RequestRateLimiter` en `api-gateway`).

---

## 7. Respuestas al Dictamen Final (10 Preguntas)

1. **¿Los tres métodos gRPC actuales son suficientes?** Sí, cubren evaluación de eventos, sincronización de identidad/contacto y métricas.
2. **¿Donaciones los utiliza realmente?** Parcialmente: utiliza `EvaluarEventoDonacion` (`ENTREGA_CONFIRMADA`), pero aún no invoca `DONACION_REGISTRADA`, `ActualizarDatosDonante` ni `SincronizarMetricasDonante`.
3. **¿Se eliminó toda dependencia sincrónica inversa desde Incentivos hacia Donaciones?** **Sí, al 100%.**
4. **¿Las ocho integraciones históricas tienen resolución funcional?** **Sí**, todas están migradas o sustituidas por proyecciones locales.
5. **¿Se preservaron las APIs REST exigidas por el TPA?** **Sí.**
6. **¿Postman contiene todos los endpoints REST vigentes?** Cubre los 23 endpoints vigentes de Donaciones e Incentivos; faltan los de Logística, Notificaciones e IAM en `DonaTrack_REST.postman_collection.json`.
7. **¿El contrato gRPC y sus pruebas son consistentes?** Sí; `incentivos_donaciones.proto` compila y los 10 tests de `servicio-incentivos` pasan.
8. **¿La autenticación y autorización funcionan correctamente?** Sí, implementadas en `GrpcJwtClientInterceptor` y `GrpcJwtServerInterceptor` con `ServiceToken`.
9. **¿Se cumple efectivamente la alternativa gRPC de la Entrega 7?** **Parcialmente** (el canal `EvaluarEventoDonacion` funciona, faltan conectar los 2 RPC de sincronización y `DONACION_REGISTRADA`).
10. **¿Se cumplen observabilidad, monitoreo, autorestart y Rate Limiting?** **No.**
