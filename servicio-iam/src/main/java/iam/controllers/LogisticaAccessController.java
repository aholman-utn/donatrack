package iam.controllers;

import iam.dtos.LogisticaDtos.*;
import iam.services.LogisticaAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class LogisticaAccessController {

    private final LogisticaAccessService logisticaAccessService;

    public LogisticaAccessController(LogisticaAccessService logisticaAccessService) {
        this.logisticaAccessService = logisticaAccessService;
    }

    @GetMapping("/api/users/administradores-logistica")
    public List<Cuenta> cuentas() {
        return logisticaAccessService.listarCuentas();
    }

    @PostMapping("/api/users/administradores-logistica")
    @ResponseStatus(HttpStatus.CREATED)
    public Cuenta autorizar(@RequestBody Alta request) {
        return logisticaAccessService.autorizar(request);
    }

    @PostMapping("/api/auth/registro/logistica")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activar(@RequestBody Activacion request) {
        logisticaAccessService.activar(request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail error(ResponseStatusException error) {
        return error.getBody();
    }
}