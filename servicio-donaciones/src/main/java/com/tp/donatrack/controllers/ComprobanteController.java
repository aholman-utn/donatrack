package com.tp.donatrack.controllers;

import com.tp.donatrack.domain.donacion.ComprobanteRecepcionDonacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.FotoEntrega;
import com.tp.donatrack.repositories.ComprobanteRepository;
import com.tp.donatrack.repositories.DonacionSegmentadaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Objects;

@Controller
@RequestMapping("/api/comprobantes")
public class ComprobanteController {

    private final ComprobanteRepository comprobanteRepository;
    private final DonacionSegmentadaRepository segmentoRepository;

    public ComprobanteController(
            ComprobanteRepository comprobanteRepository,
            DonacionSegmentadaRepository segmentoRepository
    ) {
        this.comprobanteRepository = comprobanteRepository;
        this.segmentoRepository = segmentoRepository;
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public String verComprobante(@PathVariable String id, Model model) {
        ComprobanteRecepcionDonacion comprobante = comprobanteRepository.findById(id).orElse(null);

        if (comprobante == null) {
            return "error/404";
        }

        DonacionSegmentada segmento = segmentoRepository
                .findByComprobanteRecepcionDonacion_Id(id)
                .orElse(null);

        List<String> fotosUrls = List.of();
        if (segmento != null && segmento.getFotosEntrega() != null) {
            fotosUrls = segmento.getFotosEntrega().stream()
                    .map(FotoEntrega::getFotoUrl)
                    .filter(Objects::nonNull)
                    .toList();
        }

        model.addAttribute("comprobante", comprobante);
        model.addAttribute("segmento", segmento);
        model.addAttribute("fotosUrls", fotosUrls);

        return "comprobante";
    }

    @GetMapping
    @ResponseBody
    public List<ComprobanteRecepcionDonacion> listarComprobantes() {
        return comprobanteRepository.findAll();
    }
}