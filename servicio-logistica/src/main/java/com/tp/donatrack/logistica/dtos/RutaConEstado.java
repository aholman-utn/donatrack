package com.tp.donatrack.logistica.dtos;

import com.tp.donatrack.logistica.domain.Ruta;

import java.util.List;

public record RutaConEstado(Ruta ruta, List<ParadaConEnvios> paradas) {}