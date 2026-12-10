# Base de datos de DonaTrack

`donatrack.sql` contiene la **estructura** completa y **datos de prueba** de las cuatro bases del sistema, una por servicio:

| Base | Servicio | Tablas |
|---|---|---|
| `donaciones` | servicio-donaciones | 23 (donantes, donaciones, bienes, entidades, necesidades, trazabilidad, comprobantes, etc.) |
| `incentivos` | servicio-incentivos | 6 (misiones y proyecciones de donantes) |
| `notificaciones` | servicio-notificaciones | 1 |
| `iam` | servicio-iam | 1 (cuentas y roles) |

La base de **logística** es MongoDB (no relacional) y no está en este script. Ver [docs/MongoDB.md](../docs/MongoDB.md).

## Cómo cargarlo

Necesita MySQL 8 (probado con 8.0). El script **borra y vuelve a crear** las cuatro bases:

```bash
mysql -u root -p < database/donatrack.sql
```

Con Docker, sin instalar nada:

```bash
docker run -d --name mysql-donatrack -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 mysql:8.0
docker exec -i mysql-donatrack mysql -uroot -proot < database/donatrack.sql
```

## Cuentas de prueba

| Correo | Rol | Clave |
|---|---|---|
| `admin@donatrack.com` | ADMIN | `123456` |
| `lucia.fernandez@ejemplo.com` | DONANTE (persona humana) | `Prueba-1234` |
| `marcos.rojas@ejemplo.com` | DONANTE (persona humana) | `Prueba-1234` |
| `contacto@laespiga.com` | DONANTE (persona jurídica) | `Prueba-1234` |
| `comedor.esperanza@ejemplo.com` | ENTIDAD_BENEFICIARIA | `Prueba-1234` |
| `hogar.rayito@ejemplo.com` | ENTIDAD_BENEFICIARIA | `Prueba-1234` |

Las claves están guardadas como hash bcrypt. Son solo para pruebas: no usarlas en un ambiente real.

## Datos de ejemplo

- 3 donantes y 2 entidades beneficiarias, con direcciones y medios de contacto.
- 4 donaciones con 6 bienes y 6 donaciones segmentadas, en estos estados: `EN_DEPOSITO` (3), `ASIGNACION_REALIZADA`, `EN_TRASLADO` y `ENTREGADA`.
- Dos bienes con foto (URL de Cloudinary), para ver el detalle de donación con imágenes.
- 5 necesidades activas de las entidades, la trazabilidad completa de cada segmento y un comprobante de recepción.
- Las 10 misiones de incentivos (datos del sistema).

## Cómo se generó

Con el sistema real, no con SQL escrito a mano:

1. Se levantaron los servicios con `ddl-auto=create` sobre un MySQL vacío, para que Hibernate cree las tablas.
2. Se cargaron los datos con la API: registro de donantes y entidades, alta de donaciones y necesidades, asignación y cambios de estado.
3. Se exportó con `mysqldump` (con `INSERT` completos, sin `LOCK TABLES`).

Se comprobó restaurándolo en una base vacía: las 31 tablas y la cantidad de filas coinciden, los servicios arrancan contra esa base con `ddl-auto=validate`, el login funciona con las cuentas de arriba y el detalle de donación devuelve los bienes con su foto.

## Para regenerarlo

Si cambia el modelo, hay que volver a generar el script con el mismo procedimiento. Los servicios en producción usan `ddl-auto=update`, así que este script no hace falta para desplegar: sirve para entregar y para levantar un ambiente local de prueba.
