package com.controlpulseras;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PulserasService {

    private static final String ENTREGA = "ENTREGA";
    private static final String RECEPCION = "RECEPCION";

    private final EstablecimientoRepository establecimientos;
    private final MovimientoRepository movimientos;

    public PulserasService(EstablecimientoRepository establecimientos, MovimientoRepository movimientos) {
        this.establecimientos = establecimientos;
        this.movimientos = movimientos;
    }

    // ------------------------------------------------------------------
    // Estado completo: inventario + directorio + historial
    // ------------------------------------------------------------------
    @Transactional(readOnly = true)
    public Dto.Estado estado() {
        List<Movimiento> movs = movimientos.findAllByOrderByIdDesc();
        int[] stock = calcularStock(movs);
        List<Dto.Est> ests = establecimientos.findAllByOrderByNombreAsc().stream()
                .map(e -> new Dto.Est(e.getId(), e.getNombre(), e.getCategoria()))
                .toList();
        List<Dto.Mov> movDtos = movs.stream().map(this::aDto).toList();
        return new Dto.Estado(stock[0], stock[1], ests, movDtos);
    }

    // ------------------------------------------------------------------
    // Directorio
    // ------------------------------------------------------------------
    @Transactional
    public Dto.Estado crearEstablecimiento(Dto.EstablecimientoReq req) {
        String nombre = req.name() == null ? "" : req.name().trim();
        if (nombre.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escribe el nombre del establecimiento");
        }
        if (nombre.length() > 70) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El nombre es demasiado largo (máximo 70 letras)");
        }
        if (establecimientos.findByNombreIgnoreCase(nombre).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Ese establecimiento ya está en el directorio");
        }
        String categoria = (req.category() == null || req.category().isBlank()) ? "Otros" : req.category().trim();
        if (categoria.length() > 40) {
            categoria = categoria.substring(0, 40);
        }
        Establecimiento e = new Establecimiento();
        e.setNombre(nombre);
        e.setCategoria(categoria);
        establecimientos.save(e);
        return estado();
    }

    // ------------------------------------------------------------------
    // Entrega: resta del inventario
    // ------------------------------------------------------------------
    @Transactional
    public Dto.Estado registrarEntrega(Dto.EntregaReq req, Usuario usuario) {
        LocalDate fecha = parseFecha(req.date());
        int staff = cantidad(req.staff());
        int invitados = cantidad(req.invitados());
        if (staff + invitados <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingresa una cantidad mayor que cero");
        }
        String nombre = req.establishment() == null ? "" : req.establishment().trim();
        if (nombre.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escribe y selecciona un establecimiento");
        }
        Establecimiento est = establecimientos.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Primero registra el establecimiento en el directorio"));

        int[] stock = calcularStock(movimientos.findAllByOrderByIdDesc());
        if (staff > stock[0] || invitados > stock[1]) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Inventario insuficiente. Disponible: Staff " + stock[0] + " · Invitados " + stock[1]);
        }

        Movimiento m = new Movimiento();
        m.setFecha(fecha);
        m.setTipo(ENTREGA);
        m.setEstablecimiento(est);
        m.setStaff(staff);
        m.setInvitados(invitados);
        m.setObservacion(limpiar(req.observation()));
        m.setUsuario(usuario);
        m.setResponsableNombre(usuario.getUsername());
        movimientos.save(m);
        return estado();
    }

    // ------------------------------------------------------------------
    // Recepción: suma al inventario
    // ------------------------------------------------------------------
    @Transactional
    public Dto.Estado registrarRecepcion(Dto.RecepcionReq req, Usuario usuario) {
        LocalDate fecha = parseFecha(req.date());
        int staff = cantidad(req.staff());
        int invitados = cantidad(req.invitados());
        if (staff + invitados <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Ingresa una cantidad válida. Al menos una debe ser mayor que cero.");
        }
        Movimiento m = new Movimiento();
        m.setFecha(fecha);
        m.setTipo(RECEPCION);
        m.setEstablecimiento(null);
        m.setStaff(staff);
        m.setInvitados(invitados);
        m.setObservacion(limpiar(req.observation()));
        m.setUsuario(usuario);
        m.setResponsableNombre(usuario.getUsername());
        movimientos.save(m);
        return estado();
    }

    // ------------------------------------------------------------------
    // Anular un movimiento (revierte el inventario)
    // ------------------------------------------------------------------
    @Transactional
public Dto.Estado anular(Long id, Usuario usuario) {

    if (usuario == null) {
        throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "Debes iniciar sesión."
        );
    }

    Movimiento m = movimientos.findById(id)
            .orElseThrow(() -> new ApiException(
                    HttpStatus.NOT_FOUND,
                    "Ese movimiento ya no existe"
            ));

    // El ADMIN puede anular cualquier movimiento.
    // El OPERADOR solo puede anular sus propios movimientos.
    if (!"ADMIN".equals(usuario.getRol())
            && (m.getUsuario() == null
            || !m.getUsuario().getId().equals(usuario.getId()))) {

        throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Solo puedes anular tus propios movimientos."
        );
    }

    // Comprobar que la anulación no deje el inventario negativo.
    if (RECEPCION.equals(m.getTipo())) {

        int[] stock = calcularStock(
                movimientos.findAllByOrderByIdDesc()
        );

        if (stock[0] - m.getStaff() < 0
                || stock[1] - m.getInvitados() < 0) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "No se puede anular: el inventario quedaría negativo (esas pulseras ya se entregaron)"
            );
        }
    }

    movimientos.delete(m);

    return estado();
}

    // ------------------------------------------------------------------
    // Ayudas
    // ------------------------------------------------------------------

    /** Devuelve {staff, invitados}: recepciones suman, entregas restan. */
    private int[] calcularStock(List<Movimiento> movs) {
        int staff = 0;
        int invitados = 0;
        for (Movimiento m : movs) {
            int signo = RECEPCION.equals(m.getTipo()) ? 1 : -1;
            staff += signo * m.getStaff();
            invitados += signo * m.getInvitados();
        }
        return new int[] {staff, invitados};
    }

    private Dto.Mov aDto(Movimiento m) {
        boolean recepcion = RECEPCION.equals(m.getTipo());
        int signo = recepcion ? 1 : -1;
        Establecimiento e = m.getEstablecimiento();
        return new Dto.Mov(
        m.getId(),
        m.getFecha().toString(),
        recepcion ? "Recepción" : "Entrega",
        e != null ? e.getNombre() : "Inkateam",
        e != null ? e.getCategoria() : "",
        signo * m.getStaff(),
        signo * m.getInvitados(),
        m.getObservacion() == null ? "" : m.getObservacion(),
        m.getResponsableNombre() == null ? "" : m.getResponsableNombre());
    }

    private LocalDate parseFecha(String texto) {
        try {
            return LocalDate.parse(texto == null ? "" : texto.trim());
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La fecha no es válida");
        }
    }

    private int cantidad(Integer valor) {
        if (valor == null) {
            return 0;
        }
        if (valor < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Las cantidades no pueden ser negativas");
        }
        return valor;
    }

    private String limpiar(String texto) {
        if (texto == null) {
            return null;
        }
        String t = texto.trim();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > 255 ? t.substring(0, 255) : t;
    }
}
