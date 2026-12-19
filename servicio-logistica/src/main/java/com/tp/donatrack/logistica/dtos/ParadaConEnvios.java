package com.tp.donatrack.logistica.dtos;

import com.tp.donatrack.logistica.domain.Envio;

import java.util.List;

public record ParadaConEnvios(int orden, String direccion, List<Envio> envios) {}