package com.controlpulseras;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * API que usa la página. Cada operación devuelve el estado completo actualizado,
 * así la página siempre muestra lo que realmente hay en la base de datos.
 */
@RestController
@RequestMapping("/api")
public class PulserasController {

    private final PulserasService service;

    // Una sola operación de escritura a la vez: evita que dos personas que entregan
    // al mismo tiempo dejen el inventario en negativo.
    private final Object candado = new Object();

    public PulserasController(PulserasService service) {
        this.service = service;
    }

    @GetMapping("/estado")
    public Dto.Estado estado() {
        return service.estado();
    }

    @PostMapping("/establecimientos")
    public Dto.Estado crearEstablecimiento(@RequestBody Dto.EstablecimientoReq req) {
        synchronized (candado) {
            return service.crearEstablecimiento(req);
        }
    }

    @PostMapping("/entregas")
public Dto.Estado entrega(
        @RequestBody Dto.EntregaReq req,
        @AuthenticationPrincipal Usuario usuario) {

    synchronized (candado) {
        return service.registrarEntrega(req, usuario);
    }
}

    @PostMapping("/recepciones")
public Dto.Estado recepcion(
        @RequestBody Dto.RecepcionReq req,
        @AuthenticationPrincipal Usuario usuario) {

    synchronized (candado) {
        return service.registrarRecepcion(req, usuario);
    }
}

    @DeleteMapping("/movimientos/{id}")
public Dto.Estado anular(
        @PathVariable("id") Long id,
        @AuthenticationPrincipal Usuario usuario) {

    synchronized (candado) {
        return service.anular(id, usuario);
    }
}
}
