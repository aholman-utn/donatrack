package com.tp.incentivos.services;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.incentivos.clients.DonacionesGrpcClient;
import com.tp.incentivos.domain.misiones.Mision;
import com.tp.incentivos.domain.misiones.MisionRacha;
import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import com.tp.incentivos.repositories.DonanteProyeccionRepository;
import com.tp.incentivos.repositories.MisionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class RachaVerificacionService {

    private final DonanteProyeccionRepository donanteProyeccionRepository;
    private final MisionRepository misionRepository;
    private final IncentivosService incentivosService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DonacionesGrpcClient donacionesGrpcClient;
    private static final Logger logger = LoggerFactory.getLogger(RachaVerificacionService.class);

    private static final int DIAS_ADVERTENCIA_RACHA = 5;

    public RachaVerificacionService(
            DonanteProyeccionRepository donanteProyeccionRepository,
            MisionRepository misionRepository,
            IncentivosService incentivosService) {
        this.donanteProyeccionRepository = donanteProyeccionRepository;
        this.misionRepository = misionRepository;
        this.incentivosService = incentivosService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void verificarRachasDonantes() {
        logger.info("Iniciando verificación diaria de rachas sobre proyección local...");
        List<DonanteProyeccion> donantes = donanteProyeccionRepository.findByFechaUltimaDonacionIsNotNull();
        java.util.Map<String, Optional<Mision>> cacheMisiones = new java.util.HashMap<>();

        for (DonanteProyeccion donante : donantes) {
            try {
                verificarRachaDonante(donante, cacheMisiones);
            } catch (Exception e) {
                logger.error("Error al verificar racha del donante {}: {}", donante.getDonanteId(), e.getMessage());
            }
        }
    }

    private void verificarRachaDonante(DonanteProyeccion donante, java.util.Map<String, Optional<Mision>> cacheMisiones) {
        if (donante.getMisionActualId() == null) {
            return;
        }
        Nivel nivel = donante.getNivel() != null ? donante.getNivel() : Nivel.COLABORADOR;
        Optional<Mision> misionOpt = cacheMisiones.computeIfAbsent(nivel.name() + ":" + donante.getMisionActualId(),
                k -> misionRepository.findById(nivel, donante.getMisionActualId()));

        if (misionOpt.isEmpty() || !(misionOpt.get() instanceof MisionRacha)) {
            return;
        }

        if (donante.getFechaUltimaDonacion() == null) {
            return;
        }

        evaluarRachaEnFecha(donante, donante.getFechaUltimaDonacion(), LocalDate.now());
    }

    public void evaluarRachaEnFecha(DonanteProyeccion donante, LocalDate fechaUltimaDonacion, LocalDate fechaReferencia) {
        if (fechaUltimaDonacion == null) {
            return;
        }

        YearMonth mesUltimaDonacion = YearMonth.from(fechaUltimaDonacion);
        YearMonth mesActual = YearMonth.from(fechaReferencia);
        long mesesSinDonar = ChronoUnit.MONTHS.between(mesUltimaDonacion, mesActual);

        if (mesesSinDonar >= 2) {
            logger.info("Donante {} perdió la racha. Última donación en {} ({} meses calendario de diferencia).",
                    donante.getDonanteId(), mesUltimaDonacion, mesesSinDonar);

            donante.setProgreso(0.0);
            donanteProyeccionRepository.save(donante);
            if (donacionesGrpcClient != null) {
                try {
                    donacionesGrpcClient.actualizarPerfilGamificacion(
                            donante.getDonanteId(), donante.getMisionActualId(), 0.0, donante.getNivel());
                } catch (Exception e) {
                    logger.warn("[gRPC-Client Incentivos] Error notificando reset de racha a Donaciones donanteId={}: {}",
                            donante.getDonanteId(), e.getMessage());
                }
            }
            incentivosService.notificarRachaPerdida(donante.getDonanteId());

        } else if (mesesSinDonar == 1) {
            LocalDate finDeMesActual = mesActual.atEndOfMonth();
            long diasRestantes = ChronoUnit.DAYS.between(fechaReferencia, finDeMesActual) + 1;
            if (diasRestantes <= DIAS_ADVERTENCIA_RACHA) {
                incentivosService.notificarAdvertenciaRacha(donante.getDonanteId(), diasRestantes);
            }
        }
    }
}
