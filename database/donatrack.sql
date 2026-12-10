-- ============================================================================
-- DonaTrack - script de base de datos: estructura y datos de prueba
-- ============================================================================
-- Contenido: las 4 bases del sistema (una por servicio) con todas sus tablas y
-- un conjunto pequeno de datos de ejemplo.
--
--   donaciones      Servicio de donaciones (donantes, donaciones, bienes, entidades,
--                   necesidades, trazabilidad, comprobantes).
--   incentivos      Servicio de incentivos (misiones, proyecciones de donantes).
--   notificaciones  Servicio de notificaciones (avisos enviados).
--   iam             Servicio de identidad (cuentas y roles).
--
-- Motor: MySQL 8 (probado en 8.0). Juego de caracteres utf8mb4.
-- ATENCION: el script BORRA y vuelve a crear las 4 bases (DROP DATABASE IF EXISTS).
--
-- Uso:
--   mysql -u root -p < database/donatrack.sql
--
-- Cuentas de prueba (clave de todas: Prueba-1234, salvo el admin):
--   admin@donatrack.com              ADMIN                 clave 123456
--   lucia.fernandez@ejemplo.com      DONANTE (persona humana)
--   marcos.rojas@ejemplo.com         DONANTE (persona humana)
--   contacto@laespiga.com            DONANTE (persona juridica)
--   comedor.esperanza@ejemplo.com    ENTIDAD_BENEFICIARIA
--   hogar.rayito@ejemplo.com         ENTIDAD_BENEFICIARIA
--
-- Datos: 4 donaciones con 6 segmentos en distintos estados (EN_DEPOSITO,
-- ASIGNACION_REALIZADA, EN_TRASLADO, ENTREGADA), una con foto (Cloudinary),
-- necesidades activas de las entidades, trazabilidad completa y un comprobante.
-- Las 10 misiones de incentivos son datos del sistema, no de prueba.
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

DROP DATABASE IF EXISTS `donaciones`;
CREATE DATABASE `donaciones` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `donaciones`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bienes` (
  `id_bien` bigint NOT NULL AUTO_INCREMENT,
  `id_donacion` bigint DEFAULT NULL,
  `id_donacion_segmentada` bigint DEFAULT NULL,
  `id_subcategoria` bigint DEFAULT NULL,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `foto` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_bien`),
  KEY `FKrge5dby757b8bc5i68ywdwxse` (`id_subcategoria`),
  KEY `FKte8wa21t4glu3nxwp3gd0541r` (`id_donacion_segmentada`),
  KEY `FK585l7xy2197guhy4iq311a9w3` (`id_donacion`),
  CONSTRAINT `FK585l7xy2197guhy4iq311a9w3` FOREIGN KEY (`id_donacion`) REFERENCES `donaciones` (`id_donacion`),
  CONSTRAINT `FKrge5dby757b8bc5i68ywdwxse` FOREIGN KEY (`id_subcategoria`) REFERENCES `subcategorias` (`id_subcategoria`),
  CONSTRAINT `FKte8wa21t4glu3nxwp3gd0541r` FOREIGN KEY (`id_donacion_segmentada`) REFERENCES `donaciones_segmentadas` (`id_donacion_segmentada`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `bienes` DISABLE KEYS */;
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (1,1,2,1,'Paquetes de 1 kg','https://res.cloudinary.com/wh3gfagu/image/upload/v1796657575/rhp4wh64c92w5b2jaeoa.jpg','Arroz');
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (2,1,1,2,'Paquetes de 500 g',NULL,'Fideos');
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (3,2,3,3,'Camperas talle M y L','https://res.cloudinary.com/wh3gfagu/image/upload/v1796657575/rhp4wh64c92w5b2jaeoa.jpg','Campera');
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (4,3,5,4,'Mesas plegables',NULL,'Mesa');
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (5,3,4,5,'Jabon de tocador',NULL,'Jabon');
INSERT INTO `bienes` (`id_bien`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `descripcion`, `foto`, `nombre`) VALUES (6,4,6,6,'Paquetes de 800 g',NULL,'Leche en polvo');
/*!40000 ALTER TABLE `bienes` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bienes_duraderos` (
  `id_bien` bigint NOT NULL,
  `estado_bien` enum('NUEVO','USADO') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_bien`),
  CONSTRAINT `FKijsyu11wv39qp9mh9hmla36yd` FOREIGN KEY (`id_bien`) REFERENCES `bienes` (`id_bien`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `bienes_duraderos` DISABLE KEYS */;
INSERT INTO `bienes_duraderos` (`id_bien`, `estado_bien`) VALUES (3,'USADO');
INSERT INTO `bienes_duraderos` (`id_bien`, `estado_bien`) VALUES (4,'NUEVO');
/*!40000 ALTER TABLE `bienes_duraderos` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bienes_perecederos` (
  `fecha_vencimiento` date DEFAULT NULL,
  `id_bien` bigint NOT NULL,
  PRIMARY KEY (`id_bien`),
  CONSTRAINT `FKd9h97xvywe3ndf4nmdl7bvgtw` FOREIGN KEY (`id_bien`) REFERENCES `bienes` (`id_bien`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `bienes_perecederos` DISABLE KEYS */;
INSERT INTO `bienes_perecederos` (`fecha_vencimiento`, `id_bien`) VALUES ('2027-06-29',1);
INSERT INTO `bienes_perecederos` (`fecha_vencimiento`, `id_bien`) VALUES ('2027-06-29',2);
INSERT INTO `bienes_perecederos` (`fecha_vencimiento`, `id_bien`) VALUES ('2028-01-30',5);
INSERT INTO `bienes_perecederos` (`fecha_vencimiento`, `id_bien`) VALUES ('2027-03-14',6);
/*!40000 ALTER TABLE `bienes_perecederos` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ciudades` (
  `id_ciudad` bigint NOT NULL AUTO_INCREMENT,
  `id_provincia` bigint DEFAULT NULL,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_ciudad`),
  KEY `FK6h3l8h0ojmralgau26drq0ar` (`id_provincia`),
  CONSTRAINT `FK6h3l8h0ojmralgau26drq0ar` FOREIGN KEY (`id_provincia`) REFERENCES `provincias` (`id_provincia`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `ciudades` DISABLE KEYS */;
INSERT INTO `ciudades` (`id_ciudad`, `id_provincia`, `nombre`) VALUES (1,1,'CABA');
INSERT INTO `ciudades` (`id_ciudad`, `id_provincia`, `nombre`) VALUES (2,2,'Rosario');
INSERT INTO `ciudades` (`id_ciudad`, `id_provincia`, `nombre`) VALUES (3,3,'Cordoba');
INSERT INTO `ciudades` (`id_ciudad`, `id_provincia`, `nombre`) VALUES (4,4,'CABA');
INSERT INTO `ciudades` (`id_ciudad`, `id_provincia`, `nombre`) VALUES (5,5,'Cordoba');
/*!40000 ALTER TABLE `ciudades` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comprobantes_recepcion` (
  `donacion_segmentada_id` bigint DEFAULT NULL,
  `fecha_entrega` datetime(6) DEFAULT NULL,
  `detalles_logistica` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `id_comprobante` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombre_donante` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre_entidad` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_comprobante`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `comprobantes_recepcion` DISABLE KEYS */;
INSERT INTO `comprobantes_recepcion` (`donacion_segmentada_id`, `fecha_entrega`, `detalles_logistica`, `id_comprobante`, `nombre_donante`, `nombre_entidad`) VALUES (2,'2026-12-10 17:11:51.082427','Confirmación manual de la entidad','ae5b8a7d-eaed-45cb-b101-031f75b32f16','Lucia Fernandez','Entidad Desconocida');
/*!40000 ALTER TABLE `comprobantes_recepcion` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `direcciones` (
  `altura` int DEFAULT NULL,
  `cuerpo` int DEFAULT NULL,
  `latitud` double DEFAULT NULL,
  `longitud` double DEFAULT NULL,
  `piso` int DEFAULT NULL,
  `sin_altura` bit(1) DEFAULT NULL,
  `id_ciudad` bigint DEFAULT NULL,
  `id_direccion` bigint NOT NULL AUTO_INCREMENT,
  `calle1` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `calle2` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `departamento` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_direccion`),
  KEY `FKrw6mswjh3bvifa6hjquywndfp` (`id_ciudad`),
  CONSTRAINT `FKrw6mswjh3bvifa6hjquywndfp` FOREIGN KEY (`id_ciudad`) REFERENCES `ciudades` (`id_ciudad`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `direcciones` DISABLE KEYS */;
INSERT INTO `direcciones` (`altura`, `cuerpo`, `latitud`, `longitud`, `piso`, `sin_altura`, `id_ciudad`, `id_direccion`, `calle1`, `calle2`, `departamento`) VALUES (1200,0,NULL,NULL,0,0x00,1,1,'Av. Corrientes',NULL,NULL);
INSERT INTO `direcciones` (`altura`, `cuerpo`, `latitud`, `longitud`, `piso`, `sin_altura`, `id_ciudad`, `id_direccion`, `calle1`, `calle2`, `departamento`) VALUES (455,0,NULL,NULL,0,0x00,2,2,'San Martin',NULL,NULL);
INSERT INTO `direcciones` (`altura`, `cuerpo`, `latitud`, `longitud`, `piso`, `sin_altura`, `id_ciudad`, `id_direccion`, `calle1`, `calle2`, `departamento`) VALUES (88,0,NULL,NULL,0,0x00,3,3,'Belgrano',NULL,NULL);
INSERT INTO `direcciones` (`altura`, `cuerpo`, `latitud`, `longitud`, `piso`, `sin_altura`, `id_ciudad`, `id_direccion`, `calle1`, `calle2`, `departamento`) VALUES (340,0,-34.6037,-58.3816,0,0x00,4,4,'Calle 9',NULL,NULL);
INSERT INTO `direcciones` (`altura`, `cuerpo`, `latitud`, `longitud`, `piso`, `sin_altura`, `id_ciudad`, `id_direccion`, `calle1`, `calle2`, `departamento`) VALUES (850,0,-31.4201,-64.1888,0,0x00,5,5,'Av. Colon',NULL,NULL);
/*!40000 ALTER TABLE `direcciones` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `donaciones` (
  `fecha_ingreso` datetime(6) DEFAULT NULL,
  `id_donacion` bigint NOT NULL AUTO_INCREMENT,
  `id_donante` bigint DEFAULT NULL,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estado` enum('ADJUDICADA','PENDIENTE') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_donacion`),
  KEY `FKlsuypc43ljd7olwbka03ny5u7` (`id_donante`),
  CONSTRAINT `FKlsuypc43ljd7olwbka03ny5u7` FOREIGN KEY (`id_donante`) REFERENCES `donantes` (`id_donante`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `donaciones` DISABLE KEYS */;
INSERT INTO `donaciones` (`fecha_ingreso`, `id_donacion`, `id_donante`, `descripcion`, `estado`) VALUES ('2026-12-10 17:10:46.542000',1,1,'Alimentos no perecederos para comedor','PENDIENTE');
INSERT INTO `donaciones` (`fecha_ingreso`, `id_donacion`, `id_donante`, `descripcion`, `estado`) VALUES ('2026-12-10 17:10:46.700000',2,2,'Ropa de abrigo de invierno','PENDIENTE');
INSERT INTO `donaciones` (`fecha_ingreso`, `id_donacion`, `id_donante`, `descripcion`, `estado`) VALUES ('2026-12-10 17:10:46.778000',3,3,'Muebles y kit de higiene','PENDIENTE');
INSERT INTO `donaciones` (`fecha_ingreso`, `id_donacion`, `id_donante`, `descripcion`, `estado`) VALUES ('2026-12-10 17:10:46.889000',4,1,'Leche en polvo','PENDIENTE');
/*!40000 ALTER TABLE `donaciones` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `donaciones_segmentadas` (
  `cantidad` int DEFAULT NULL,
  `incentivos_procesados` bit(1) DEFAULT NULL,
  `donante_id` bigint DEFAULT NULL,
  `entidad_beneficiaria_asignada_id` bigint DEFAULT NULL,
  `id_donacion` bigint DEFAULT NULL,
  `id_donacion_segmentada` bigint NOT NULL AUTO_INCREMENT,
  `id_subcategoria` bigint DEFAULT NULL,
  `llegada_logistica` datetime(6) DEFAULT NULL,
  `entidad_beneficiaria_nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estado_donacion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `id_comprobante` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `ruta_logistica_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `categoria_bien` enum('ALIMENTOS','HIGIENE','MOBILIARIO','VESTIMENTA') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_donacion_segmentada`),
  UNIQUE KEY `UK8ao7ip7nsrhynqj49ekxt3baj` (`id_comprobante`),
  KEY `FKssdsakjr11e5t9wka5qgcf77s` (`id_subcategoria`),
  KEY `FK8dbv2n98uo7orw7ik9ihne09g` (`id_donacion`),
  CONSTRAINT `FK8dbv2n98uo7orw7ik9ihne09g` FOREIGN KEY (`id_donacion`) REFERENCES `donaciones` (`id_donacion`),
  CONSTRAINT `FKc4wtxnuqi4u3av0yocqsnchgh` FOREIGN KEY (`id_comprobante`) REFERENCES `comprobantes_recepcion` (`id_comprobante`),
  CONSTRAINT `FKssdsakjr11e5t9wka5qgcf77s` FOREIGN KEY (`id_subcategoria`) REFERENCES `subcategorias` (`id_subcategoria`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `donaciones_segmentadas` DISABLE KEYS */;
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,1,NULL,1,1,2,NULL,NULL,'EN_DEPOSITO',NULL,NULL,'ALIMENTOS');
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,1,4,1,2,1,NULL,'Comedor Esperanza','ENTREGADA','ae5b8a7d-eaed-45cb-b101-031f75b32f16',NULL,'ALIMENTOS');
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,2,5,2,3,3,NULL,'Hogar Rayito de Sol','ASIGNACION_REALIZADA',NULL,NULL,'VESTIMENTA');
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,3,5,3,4,5,NULL,'Hogar Rayito de Sol','EN_TRASLADO',NULL,NULL,'HIGIENE');
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,3,4,3,5,4,NULL,'Comedor Esperanza','EN_DEPOSITO',NULL,NULL,'MOBILIARIO');
INSERT INTO `donaciones_segmentadas` (`cantidad`, `incentivos_procesados`, `donante_id`, `entidad_beneficiaria_asignada_id`, `id_donacion`, `id_donacion_segmentada`, `id_subcategoria`, `llegada_logistica`, `entidad_beneficiaria_nombre`, `estado_donacion`, `id_comprobante`, `ruta_logistica_id`, `categoria_bien`) VALUES (1,NULL,1,NULL,4,6,6,NULL,NULL,'EN_DEPOSITO',NULL,NULL,'ALIMENTOS');
/*!40000 ALTER TABLE `donaciones_segmentadas` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `donantes` (
  `fecha_ultima_donacion` date DEFAULT NULL,
  `progreso_mision_actual` double DEFAULT NULL,
  `total_donaciones_exitosas` int DEFAULT NULL,
  `total_misiones_completadas` int DEFAULT NULL,
  `visibilidad_insignia` bit(1) DEFAULT NULL,
  `id_donante` bigint NOT NULL,
  `mision_actual_id` bigint DEFAULT NULL,
  `nivel_donante` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_donante`),
  CONSTRAINT `FK48nigvqy3codso9euddg2qvc4` FOREIGN KEY (`id_donante`) REFERENCES `personas` (`id_persona`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `donantes` DISABLE KEYS */;
INSERT INTO `donantes` (`fecha_ultima_donacion`, `progreso_mision_actual`, `total_donaciones_exitosas`, `total_misiones_completadas`, `visibilidad_insignia`, `id_donante`, `mision_actual_id`, `nivel_donante`, `password_hash`) VALUES (NULL,0,0,0,0x01,1,1,'COLABORADOR',NULL);
INSERT INTO `donantes` (`fecha_ultima_donacion`, `progreso_mision_actual`, `total_donaciones_exitosas`, `total_misiones_completadas`, `visibilidad_insignia`, `id_donante`, `mision_actual_id`, `nivel_donante`, `password_hash`) VALUES (NULL,0,0,0,0x01,2,1,'COLABORADOR',NULL);
INSERT INTO `donantes` (`fecha_ultima_donacion`, `progreso_mision_actual`, `total_donaciones_exitosas`, `total_misiones_completadas`, `visibilidad_insignia`, `id_donante`, `mision_actual_id`, `nivel_donante`, `password_hash`) VALUES (NULL,0,0,0,0x01,3,1,'COLABORADOR',NULL);
/*!40000 ALTER TABLE `donantes` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `entidades_beneficiarias` (
  `total_donaciones_recibidas` int DEFAULT NULL,
  `id_entidad_beneficiaria` bigint NOT NULL AUTO_INCREMENT,
  `id_persona_juridica` bigint DEFAULT NULL,
  `email_acceso` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_entidad_beneficiaria`),
  UNIQUE KEY `UKj9ewrgdr70mo5yspkskvbujwr` (`id_persona_juridica`),
  UNIQUE KEY `UK778ew91ghuq6dlmtfixs5uyh2` (`email_acceso`),
  CONSTRAINT `FKk3kcgs88vtu5r5phn4iuxths6` FOREIGN KEY (`id_persona_juridica`) REFERENCES `personas_juridicas` (`id_persona`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `entidades_beneficiarias` DISABLE KEYS */;
INSERT INTO `entidades_beneficiarias` (`total_donaciones_recibidas`, `id_entidad_beneficiaria`, `id_persona_juridica`, `email_acceso`) VALUES (2,1,4,'comedor.esperanza@ejemplo.com');
INSERT INTO `entidades_beneficiarias` (`total_donaciones_recibidas`, `id_entidad_beneficiaria`, `id_persona_juridica`, `email_acceso`) VALUES (2,2,5,'hogar.rayito@ejemplo.com');
/*!40000 ALTER TABLE `entidades_beneficiarias` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eventos_trazabilidad` (
  `orden_historial` int DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `id_donacion_segmentada` bigint DEFAULT NULL,
  `id_evento_trazabilidad` bigint NOT NULL AUTO_INCREMENT,
  `actor` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estado_anterior` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estado_nuevo` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_evento_trazabilidad`),
  KEY `FKnund1hcvi2u9fbkbd46vbvxpm` (`id_donacion_segmentada`),
  CONSTRAINT `FKnund1hcvi2u9fbkbd46vbvxpm` FOREIGN KEY (`id_donacion_segmentada`) REFERENCES `donaciones_segmentadas` (`id_donacion_segmentada`)
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `eventos_trazabilidad` DISABLE KEYS */;
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.544339',1,1,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.544366',2,2,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.701005',3,3,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.778817',4,4,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.778841',5,5,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (0,'2026-12-10 17:10:46.889221',6,6,'Administrador','Donación registrada e ingresada al depósito',NULL,'EN_DEPOSITO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (1,'2026-12-10 17:11:09.738176',2,7,'Administrador','Donación asignada a entidad beneficiaria','EN_DEPOSITO','ASIGNACION_REALIZADA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (1,'2026-12-10 17:11:10.060629',3,8,'Administrador','Donación asignada a entidad beneficiaria','EN_DEPOSITO','ASIGNACION_REALIZADA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (2,'2026-12-10 17:11:10.468789',2,9,'Administrador','Ruta de entrega planificada','ASIGNACION_REALIZADA','LISTA_PARA_ENTREGAR');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (3,'2026-12-10 17:11:10.586160',2,10,'Administrador','Lote enviado a logística para planificación','LISTA_PARA_ENTREGAR','EN_PLANIFICACION');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (4,'2026-12-10 17:11:51.053622',2,11,'Chofer','Camión inició el recorrido de entrega','EN_PLANIFICACION','EN_TRASLADO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (5,'2026-12-10 17:11:51.096480',2,12,'4','Entidad beneficiaria confirmó la recepción','EN_TRASLADO','ENTREGADA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (1,'2026-12-10 17:13:50.054046',4,13,'Administrador','Donación asignada a entidad beneficiaria','EN_DEPOSITO','ASIGNACION_REALIZADA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (2,'2026-12-10 17:13:50.119474',4,14,'Administrador','Ruta de entrega planificada','ASIGNACION_REALIZADA','LISTA_PARA_ENTREGAR');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (3,'2026-12-10 17:13:50.163109',4,15,'Administrador','Lote enviado a logística para planificación','LISTA_PARA_ENTREGAR','EN_PLANIFICACION');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (4,'2026-12-10 17:13:50.203187',4,16,'Chofer','Camión inició el recorrido de entrega','EN_PLANIFICACION','EN_TRASLADO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (1,'2026-12-10 17:13:50.271649',5,17,'Administrador','Donación asignada a entidad beneficiaria','EN_DEPOSITO','ASIGNACION_REALIZADA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (2,'2026-12-10 17:13:50.329167',5,18,'Administrador','Ruta de entrega planificada','ASIGNACION_REALIZADA','LISTA_PARA_ENTREGAR');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (3,'2026-12-10 17:13:50.378898',5,19,'Administrador','Lote enviado a logística para planificación','LISTA_PARA_ENTREGAR','EN_PLANIFICACION');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (4,'2026-12-10 17:13:50.431760',5,20,'Chofer','Camión inició el recorrido de entrega','EN_PLANIFICACION','EN_TRASLADO');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (5,'2026-12-10 17:13:50.473508',5,21,'Chofer','Entidad cerrada','EN_TRASLADO','ENTREGA_FALLIDA');
INSERT INTO `eventos_trazabilidad` (`orden_historial`, `fecha`, `id_donacion_segmentada`, `id_evento_trazabilidad`, `actor`, `descripcion`, `estado_anterior`, `estado_nuevo`) VALUES (6,'2026-12-10 17:13:50.473546',5,22,'Sistema','Donación devuelta al depósito tras entrega fallida','ENTREGA_FALLIDA','EN_DEPOSITO');
/*!40000 ALTER TABLE `eventos_trazabilidad` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fotos_recepcion` (
  `donacion_segmentada_id` bigint NOT NULL,
  `entidad_beneficiaria_id` bigint NOT NULL,
  `fecha_carga` datetime(6) NOT NULL,
  `id_foto` bigint NOT NULL AUTO_INCREMENT,
  `content_type` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `contenido` mediumblob NOT NULL,
  PRIMARY KEY (`id_foto`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `fotos_recepcion` DISABLE KEYS */;
/*!40000 ALTER TABLE `fotos_recepcion` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `medios_de_contacto` (
  `es_predeterminado` bit(1) DEFAULT NULL,
  `id_medio_contacto` bigint NOT NULL AUTO_INCREMENT,
  `id_persona` bigint DEFAULT NULL,
  `valor` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tipo_notificador` enum('EMAIL','SMS','WHATSAPP') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_medio_contacto`),
  KEY `FK54fi1uxvb2ea9ll45oskgvjgi` (`id_persona`),
  CONSTRAINT `FK54fi1uxvb2ea9ll45oskgvjgi` FOREIGN KEY (`id_persona`) REFERENCES `personas` (`id_persona`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `medios_de_contacto` DISABLE KEYS */;
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,1,1,'1155550101','SMS');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,2,1,'lucia.fernandez@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x01,3,1,'lucia.fernandez@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,4,2,'marcos.rojas@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x01,5,2,'marcos.rojas@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,6,3,'contacto@laespiga.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x01,7,3,'contacto@laespiga.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x01,8,4,'comedor.esperanza@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,9,4,'1155550202','SMS');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,10,4,'comedor.esperanza@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x01,11,5,'hogar.rayito@ejemplo.com','EMAIL');
INSERT INTO `medios_de_contacto` (`es_predeterminado`, `id_medio_contacto`, `id_persona`, `valor`, `tipo_notificador`) VALUES (0x00,12,5,'hogar.rayito@ejemplo.com','EMAIL');
/*!40000 ALTER TABLE `medios_de_contacto` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `necesidades` (
  `cantidad_objetivo` int DEFAULT NULL,
  `cantidad_recibida` int DEFAULT NULL,
  `entidad_beneficiaria_id` bigint DEFAULT NULL,
  `fecha_del_pedido` datetime(6) DEFAULT NULL,
  `id_necesidad_material` bigint NOT NULL AUTO_INCREMENT,
  `id_subcategoria` bigint DEFAULT NULL,
  `estado` enum('ACTIVO','INSATISFECHO','SATISFECHO') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_necesidad_material`),
  KEY `FK2fnahebk62jrfj96pqj3ac3ri` (`id_subcategoria`),
  CONSTRAINT `FK2fnahebk62jrfj96pqj3ac3ri` FOREIGN KEY (`id_subcategoria`) REFERENCES `subcategorias` (`id_subcategoria`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `necesidades` DISABLE KEYS */;
INSERT INTO `necesidades` (`cantidad_objetivo`, `cantidad_recibida`, `entidad_beneficiaria_id`, `fecha_del_pedido`, `id_necesidad_material`, `id_subcategoria`, `estado`) VALUES (50,1,1,'2027-02-08 00:00:00.000000',1,7,'ACTIVO');
INSERT INTO `necesidades` (`cantidad_objetivo`, `cantidad_recibida`, `entidad_beneficiaria_id`, `fecha_del_pedido`, `id_necesidad_material`, `id_subcategoria`, `estado`) VALUES (20,1,2,'2027-02-08 00:00:00.000000',2,8,'ACTIVO');
INSERT INTO `necesidades` (`cantidad_objetivo`, `cantidad_recibida`, `entidad_beneficiaria_id`, `fecha_del_pedido`, `id_necesidad_material`, `id_subcategoria`, `estado`) VALUES (60,1,2,'2027-02-08 00:00:00.000000',3,9,'ACTIVO');
INSERT INTO `necesidades` (`cantidad_objetivo`, `cantidad_recibida`, `entidad_beneficiaria_id`, `fecha_del_pedido`, `id_necesidad_material`, `id_subcategoria`, `estado`) VALUES (6,1,1,'2027-02-08 00:00:00.000000',4,10,'ACTIVO');
INSERT INTO `necesidades` (`cantidad_objetivo`, `cantidad_recibida`, `entidad_beneficiaria_id`, `fecha_del_pedido`, `id_necesidad_material`, `id_subcategoria`, `estado`) VALUES (40,0,1,'2027-02-08 00:00:00.000000',5,11,'ACTIVO');
/*!40000 ALTER TABLE `necesidades` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `necesidades_extraordinarias` (
  `id_necesidad_material` bigint NOT NULL,
  `causa` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_necesidad_material`),
  CONSTRAINT `FKg1850soxl3rd20v3eyj0war6t` FOREIGN KEY (`id_necesidad_material`) REFERENCES `necesidades` (`id_necesidad_material`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `necesidades_extraordinarias` DISABLE KEYS */;
INSERT INTO `necesidades_extraordinarias` (`id_necesidad_material`, `causa`) VALUES (2,'Ola de frio');
INSERT INTO `necesidades_extraordinarias` (`id_necesidad_material`, `causa`) VALUES (4,'Nuevo salon comedor');
/*!40000 ALTER TABLE `necesidades_extraordinarias` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `necesidades_recurrentes` (
  `dias` int DEFAULT NULL,
  `renovacion_procesada` bit(1) NOT NULL,
  `id_necesidad_material` bigint NOT NULL,
  PRIMARY KEY (`id_necesidad_material`),
  CONSTRAINT `FK1w598092nau8uv7iq3x47om0b` FOREIGN KEY (`id_necesidad_material`) REFERENCES `necesidades` (`id_necesidad_material`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `necesidades_recurrentes` DISABLE KEYS */;
INSERT INTO `necesidades_recurrentes` (`dias`, `renovacion_procesada`, `id_necesidad_material`) VALUES (30,0x00,1);
INSERT INTO `necesidades_recurrentes` (`dias`, `renovacion_procesada`, `id_necesidad_material`) VALUES (30,0x00,3);
INSERT INTO `necesidades_recurrentes` (`dias`, `renovacion_procesada`, `id_necesidad_material`) VALUES (15,0x00,5);
/*!40000 ALTER TABLE `necesidades_recurrentes` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `paises` (
  `id_pais` bigint NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_pais`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `paises` DISABLE KEYS */;
INSERT INTO `paises` (`id_pais`, `nombre`) VALUES (1,'Argentina');
INSERT INTO `paises` (`id_pais`, `nombre`) VALUES (2,'Argentina');
INSERT INTO `paises` (`id_pais`, `nombre`) VALUES (3,'Argentina');
INSERT INTO `paises` (`id_pais`, `nombre`) VALUES (4,'Argentina');
INSERT INTO `paises` (`id_pais`, `nombre`) VALUES (5,'Argentina');
/*!40000 ALTER TABLE `paises` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `personas` (
  `fecha_aviso_inactividad` datetime(6) DEFAULT NULL,
  `fecha_ultima_interaccion` datetime(6) DEFAULT NULL,
  `id_direccion` bigint DEFAULT NULL,
  `id_persona` bigint NOT NULL AUTO_INCREMENT,
  `tipo_notificador` enum('EMAIL','SMS','WHATSAPP') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_persona`),
  KEY `FKllyksc7sw4ldnknypqm4n6c47` (`id_direccion`),
  CONSTRAINT `FKllyksc7sw4ldnknypqm4n6c47` FOREIGN KEY (`id_direccion`) REFERENCES `direcciones` (`id_direccion`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `personas` DISABLE KEYS */;
INSERT INTO `personas` (`fecha_aviso_inactividad`, `fecha_ultima_interaccion`, `id_direccion`, `id_persona`, `tipo_notificador`) VALUES (NULL,'2026-12-10 17:08:40.299678',1,1,NULL);
INSERT INTO `personas` (`fecha_aviso_inactividad`, `fecha_ultima_interaccion`, `id_direccion`, `id_persona`, `tipo_notificador`) VALUES (NULL,'2026-12-10 17:08:40.920783',2,2,NULL);
INSERT INTO `personas` (`fecha_aviso_inactividad`, `fecha_ultima_interaccion`, `id_direccion`, `id_persona`, `tipo_notificador`) VALUES (NULL,'2026-12-10 17:08:41.102524',3,3,NULL);
INSERT INTO `personas` (`fecha_aviso_inactividad`, `fecha_ultima_interaccion`, `id_direccion`, `id_persona`, `tipo_notificador`) VALUES (NULL,NULL,4,4,NULL);
INSERT INTO `personas` (`fecha_aviso_inactividad`, `fecha_ultima_interaccion`, `id_direccion`, `id_persona`, `tipo_notificador`) VALUES (NULL,NULL,5,5,NULL);
/*!40000 ALTER TABLE `personas` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `personas_humanas` (
  `edad` int DEFAULT NULL,
  `fecha_nacimiento` date DEFAULT NULL,
  `id_persona` bigint NOT NULL,
  `apellido` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `genero` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nro_documento` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_persona`),
  CONSTRAINT `FK9pe3b08kmh4qleqw2inlbrgav` FOREIGN KEY (`id_persona`) REFERENCES `personas` (`id_persona`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `personas_humanas` DISABLE KEYS */;
INSERT INTO `personas_humanas` (`edad`, `fecha_nacimiento`, `id_persona`, `apellido`, `genero`, `nombre`, `nro_documento`) VALUES (34,NULL,1,'Fernandez','FEMENINO','Lucia','30123456');
INSERT INTO `personas_humanas` (`edad`, `fecha_nacimiento`, `id_persona`, `apellido`, `genero`, `nombre`, `nro_documento`) VALUES (41,NULL,2,'Rojas','MASCULINO','Marcos','28999111');
/*!40000 ALTER TABLE `personas_humanas` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `personas_juridicas` (
  `id_persona` bigint NOT NULL,
  `cuit` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `razon_social` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `rubro` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tipo_organizacion` enum('EMPRESA','GUBERNAMENTAL','INSTITUCION','ONG') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_persona`),
  CONSTRAINT `FK5yvs9b054udxjmcwww8agtidv` FOREIGN KEY (`id_persona`) REFERENCES `personas` (`id_persona`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `personas_juridicas` DISABLE KEYS */;
INSERT INTO `personas_juridicas` (`id_persona`, `cuit`, `razon_social`, `rubro`, `tipo_organizacion`) VALUES (3,'30712345678','Panaderia La Espiga SRL','Alimentos','EMPRESA');
INSERT INTO `personas_juridicas` (`id_persona`, `cuit`, `razon_social`, `rubro`, `tipo_organizacion`) VALUES (4,'30700000011','Comedor Esperanza','Comedor comunitario','ONG');
INSERT INTO `personas_juridicas` (`id_persona`, `cuit`, `razon_social`, `rubro`, `tipo_organizacion`) VALUES (5,'30700000022','Hogar Rayito de Sol','Hogar de ninos','ONG');
/*!40000 ALTER TABLE `personas_juridicas` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `personas_representantes` (
  `nro_documento` int DEFAULT NULL,
  `id_persona_juridica` bigint DEFAULT NULL,
  `id_representante` bigint NOT NULL AUTO_INCREMENT,
  `apellido` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_representante`),
  KEY `FK5jwbaa53y507bbcrqjnuffdsa` (`id_persona_juridica`),
  CONSTRAINT `FK5jwbaa53y507bbcrqjnuffdsa` FOREIGN KEY (`id_persona_juridica`) REFERENCES `personas_juridicas` (`id_persona`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `personas_representantes` DISABLE KEYS */;
INSERT INTO `personas_representantes` (`nro_documento`, `id_persona_juridica`, `id_representante`, `apellido`, `email`, `nombre`) VALUES (20111222,3,1,'Paz',NULL,'Hugo');
/*!40000 ALTER TABLE `personas_representantes` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `provincias` (
  `id_pais` bigint DEFAULT NULL,
  `id_provincia` bigint NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_provincia`),
  KEY `FKsldsc3xskq39k3lqlooqtobg4` (`id_pais`),
  CONSTRAINT `FKsldsc3xskq39k3lqlooqtobg4` FOREIGN KEY (`id_pais`) REFERENCES `paises` (`id_pais`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `provincias` DISABLE KEYS */;
INSERT INTO `provincias` (`id_pais`, `id_provincia`, `nombre`) VALUES (1,1,'Buenos Aires');
INSERT INTO `provincias` (`id_pais`, `id_provincia`, `nombre`) VALUES (2,2,'Santa Fe');
INSERT INTO `provincias` (`id_pais`, `id_provincia`, `nombre`) VALUES (3,3,'Cordoba');
INSERT INTO `provincias` (`id_pais`, `id_provincia`, `nombre`) VALUES (4,4,'Buenos Aires');
INSERT INTO `provincias` (`id_pais`, `id_provincia`, `nombre`) VALUES (5,5,'Cordoba');
/*!40000 ALTER TABLE `provincias` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `subcategorias` (
  `id_subcategoria` bigint NOT NULL AUTO_INCREMENT,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `categoria_bien` enum('ALIMENTOS','HIGIENE','MOBILIARIO','VESTIMENTA') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `unidad` enum('KG','LITROS','METROS','UNIDADES') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_subcategoria`)
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `subcategorias` DISABLE KEYS */;
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (1,'Arroz','ALIMENTOS','KG');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (2,'Fideos','ALIMENTOS','KG');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (3,'Camperas','VESTIMENTA','UNIDADES');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (4,'Mesas','MOBILIARIO','UNIDADES');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (5,'Jabon','HIGIENE','UNIDADES');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (6,'Leche en polvo','ALIMENTOS','KG');
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (7,'Arroz',NULL,NULL);
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (8,'Camperas',NULL,NULL);
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (9,'Jabon',NULL,NULL);
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (10,'Mesas',NULL,NULL);
INSERT INTO `subcategorias` (`id_subcategoria`, `descripcion`, `categoria_bien`, `unidad`) VALUES (11,'Fideos',NULL,NULL);
/*!40000 ALTER TABLE `subcategorias` ENABLE KEYS */;

DROP DATABASE IF EXISTS `incentivos`;
CREATE DATABASE `incentivos` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `incentivos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `donantes_proyeccion` (
  `fecha_ultima_donacion` date DEFAULT NULL,
  `progreso` double NOT NULL,
  `donante_id` bigint NOT NULL,
  `id_persona` bigint DEFAULT NULL,
  `mision_actual_id` bigint NOT NULL,
  `destinatario_contacto` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nivel` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombre_donante` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `medio_contacto` enum('EMAIL','SMS','WHATSAPP') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`donante_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `donantes_proyeccion` DISABLE KEYS */;
/*!40000 ALTER TABLE `donantes_proyeccion` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eventos_donacion_procesados` (
  `mision_cumplida` bit(1) NOT NULL,
  `n8n_publicado` bit(1) NOT NULL,
  `notificacion_despachada` bit(1) NOT NULL,
  `nuevo_progreso` double NOT NULL,
  `subio_de_categoria` bit(1) NOT NULL,
  `donante_id` bigint NOT NULL,
  `fecha_procesamiento` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `siguiente_mision_id` bigint DEFAULT NULL,
  `event_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `insignia_descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `insignia_titulo` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nuevo_nivel` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tipo_evento` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKt9cqypfiu3b9kiroeikt3y665` (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `eventos_donacion_procesados` DISABLE KEYS */;
/*!40000 ALTER TABLE `eventos_donacion_procesados` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `metricas_donante_proyeccion` (
  `donante_id` bigint NOT NULL,
  `payload_json` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`donante_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `metricas_donante_proyeccion` DISABLE KEYS */;
/*!40000 ALTER TABLE `metricas_donante_proyeccion` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `misiones` (
  `objetivo` int NOT NULL,
  `orden` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `nivel` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tipo_mision` varchar(31) COLLATE utf8mb4_unicode_ci NOT NULL,
  `descripcion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `titulo` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `misiones` DISABLE KEYS */;
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (1,1,1,'COLABORADOR','DONACIONES_EXITOSAS','Lograr 1 donación que sea recibida exitosamente por una entidad beneficiaria.','Donacion Exitosa');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (5,2,2,'COLABORADOR','HABIL_DONADOR','Realizar una donación que supere los 5 bienes en una sola entrega.','Habil Donador');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (2,3,3,'COLABORADOR','COMPLETITUD','Realizar donaciones de 2 categorías distintas.','Completitud');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (5,1,4,'SOSTENEDOR','DONACIONES_EXITOSAS','Lograr 5 donaciones que sean recibidas exitosamente por una entidad beneficiaria.','Donacion Exitosa');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (4,2,5,'SOSTENEDOR','COMPLETITUD','Realizar donaciones de 4 categorías distintas.','Completitud');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (10,3,6,'SOSTENEDOR','HABIL_DONADOR','Realizar una donación que supere los 10 bienes en una sola entrega.','Habil Donador');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (3,1,7,'TRANSFORMADOR','RACHA','Realizar una donación durante 3 meses consecutivos.','Racha');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (15,2,8,'TRANSFORMADOR','DONACIONES_EXITOSAS','Lograr 15 donaciones que sean recibidas exitosamente por una entidad beneficiaria.','Donacion Exitosa');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (5,3,9,'TRANSFORMADOR','COMPLETITUD','Realizar donaciones de 5 categorías distintas.','Completitud');
INSERT INTO `misiones` (`objetivo`, `orden`, `id`, `nivel`, `tipo_mision`, `descripcion`, `titulo`) VALUES (20,4,10,'TRANSFORMADOR','HABIL_DONADOR','Realizar una donación que supere los 20 bienes en una sola entrega.','Habil Donador');
/*!40000 ALTER TABLE `misiones` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `misiones_completadas` (
  `donante_id` bigint NOT NULL,
  `fecha_completado` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `mision_id` bigint NOT NULL,
  `categoria` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombre_donante` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `titulo_mision` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `misiones_completadas` DISABLE KEYS */;
/*!40000 ALTER TABLE `misiones_completadas` ENABLE KEYS */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ranking_mensual` (
  `anio` int NOT NULL,
  `mes` int NOT NULL,
  `misiones_completadas` int NOT NULL,
  `posicion` int NOT NULL,
  `donante_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `nombre_donante` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK88k0j5ntvdd9100ign31fabmw` (`anio`,`mes`,`donante_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `ranking_mensual` DISABLE KEYS */;
/*!40000 ALTER TABLE `ranking_mensual` ENABLE KEYS */;

DROP DATABASE IF EXISTS `notificaciones`;
CREATE DATABASE `notificaciones` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `notificaciones`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notificacion` (
  `enviado` bit(1) NOT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `id_persona` bigint DEFAULT NULL,
  `asunto` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `destinatario` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `mensaje` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `medio` enum('EMAIL','SMS','WHATSAPP') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `notificacion` DISABLE KEYS */;
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:11:09.956080',1,1,'Tu donación ya tiene destino','lucia.fernandez@ejemplo.com','Hola Lucia Fernandez, tu donación de Arroz fue asignada a Comedor Esperanza. Te avisaremos cuando salga hacia su destino.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:11:10.269119',2,4,'Tu entidad recibió una donación','comedor.esperanza@ejemplo.com','Se asignó a Comedor Esperanza una donación de Arroz (1 unidades). Podés seguir su estado en DonaTrack, sección Donaciones recibidas.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:11:10.291184',3,2,'Tu donación ya tiene destino','marcos.rojas@ejemplo.com','Hola Marcos Rojas, tu donación de Camperas fue asignada a Hogar Rayito de Sol. Te avisaremos cuando salga hacia su destino.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:11:10.311639',4,5,'Tu entidad recibió una donación','hogar.rayito@ejemplo.com','Se asignó a Hogar Rayito de Sol una donación de Camperas (1 unidades). Podés seguir su estado en DonaTrack, sección Donaciones recibidas.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:11:51.133174',5,1,'¡Tu donación fue entregada con éxito!','lucia.fernandez@ejemplo.com','Hola Lucia Fernandez, tu donación de Arroz fue entregada exitosamente a la entidad beneficiaria. Podés ver tu comprobante de entrega digital aquí: http://localhost:8080/api/comprobantes/ae5b8a7d-eaed-45cb-b101-031f75b32f16','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:13:50.082998',6,3,'Tu donación ya tiene destino','contacto@laespiga.com','Hola Panaderia La Espiga SRL, tu donación de Jabon fue asignada a Hogar Rayito de Sol. Te avisaremos cuando salga hacia su destino.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:13:50.095556',7,5,'Tu entidad recibió una donación','hogar.rayito@ejemplo.com','Se asignó a Hogar Rayito de Sol una donación de Jabon (1 unidades). Podés seguir su estado en DonaTrack, sección Donaciones recibidas.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:13:50.294276',8,3,'Tu donación ya tiene destino','contacto@laespiga.com','Hola Panaderia La Espiga SRL, tu donación de Mesas fue asignada a Comedor Esperanza. Te avisaremos cuando salga hacia su destino.','EMAIL');
INSERT INTO `notificacion` (`enviado`, `fecha`, `id`, `id_persona`, `asunto`, `destinatario`, `mensaje`, `medio`) VALUES (0x01,'2026-12-10 17:13:50.303446',9,4,'Tu entidad recibió una donación','comedor.esperanza@ejemplo.com','Se asignó a Comedor Esperanza una donación de Mesas (1 unidades). Podés seguir su estado en DonaTrack, sección Donaciones recibidas.','EMAIL');
/*!40000 ALTER TABLE `notificacion` ENABLE KEYS */;

DROP DATABASE IF EXISTS `iam`;
CREATE DATABASE `iam` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `iam`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `donante_id` bigint DEFAULT NULL,
  `entidad_beneficiaria_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `picture` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `password` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `role` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `provider` enum('GOOGLE','LOCAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  CONSTRAINT `users_chk_1` CHECK ((`role` in (_utf8mb4'ADMIN',_utf8mb4'SUPERVISOR',_utf8mb4'ADMIN_LOGISTICA',_utf8mb4'DONANTE',_utf8mb4'ENTIDAD_BENEFICIARIA')))
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (NULL,NULL,1,NULL,'admin@donatrack.com',NULL,'$2a$10$3CL2KaF9SCaUtgQVQ8UtWex1ilD5DdYF6EttgcM.veiBroZ78VDfO','ADMIN','LOCAL');
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (1,NULL,2,NULL,'lucia.fernandez@ejemplo.com',NULL,'$2a$10$MH4Ylj4P4tODbzyvT2.t4uE.t.vv1vY2XmlzBmrsjMlw.Q5JiYs8y','DONANTE','LOCAL');
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (2,NULL,3,NULL,'marcos.rojas@ejemplo.com',NULL,'$2a$10$N7UXIA3LVdQFd8fC0W.DSeB.zR9.5QtaUbLFeTxdb2maqVbv54vOe','DONANTE','LOCAL');
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (3,NULL,4,NULL,'contacto@laespiga.com',NULL,'$2a$10$k.9cgCBiEoVcwNmpqeJokOfQ5zRjPyR4fNUSMDNHy/Ldt0KEGufym','DONANTE','LOCAL');
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (NULL,1,5,NULL,'comedor.esperanza@ejemplo.com',NULL,'$2a$10$NIyBzPE.rR2ar8vnmwmZ4uxFWRgqbg8r9szow69EyoeTjNWT6u/YW','ENTIDAD_BENEFICIARIA','LOCAL');
INSERT INTO `users` (`donante_id`, `entidad_beneficiaria_id`, `id`, `picture`, `email`, `name`, `password`, `role`, `provider`) VALUES (NULL,2,6,NULL,'hogar.rayito@ejemplo.com',NULL,'$2a$10$MmYGZVMC5vakozGOFsexcuBTxxbwIGSmLS2ORx56/oDWitMRwEJRu','ENTIDAD_BENEFICIARIA','LOCAL');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


SET FOREIGN_KEY_CHECKS = 1;
