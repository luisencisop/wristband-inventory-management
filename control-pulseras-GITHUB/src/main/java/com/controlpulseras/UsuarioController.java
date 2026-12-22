package com.controlpulseras;

import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import java.security.SecureRandom;
import java.util.Base64;

@RestController
@RequestMapping("/api")
public class UsuarioController {
    // Obtener token CSRF para el formulario
    @GetMapping("/csrf")
    public CsrfToken obtenerTokenCSRF(CsrfToken token) {
        return token;
    }
private final UsuarioRepository usuarioRepository;
private final PasswordEncoder passwordEncoder;

public UsuarioController(
        UsuarioRepository usuarioRepository,
        PasswordEncoder passwordEncoder) {
    this.usuarioRepository = usuarioRepository;
    this.passwordEncoder = passwordEncoder;

    }

    // Obtener información del usuario que inició sesión
    @GetMapping("/usuario-actual")
    public ResponseEntity<UsuarioDTO> usuarioActual(
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(new UsuarioDTO(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getUsername(),
                usuario.getRol(),
                usuario.isActivo()
        ));
    }

    // Consultar todos los usuarios (solo ADMIN)
    @GetMapping("/usuarios")
    public ResponseEntity<List<UsuarioDTO>> listarUsuarios(
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null || !"ADMIN".equals(usuario.getRol())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        List<UsuarioDTO> usuarios = usuarioRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(Usuario::getNombre))
                .map(u -> new UsuarioDTO(
                        u.getId(),
                        u.getNombre(),
                        u.getUsername(),
                        u.getRol(),
                        u.isActivo()
                ))
                .toList();

        return ResponseEntity.ok(usuarios);
    }
// Crear usuario (solo ADMIN)
@PostMapping("/usuarios")
public ResponseEntity<?> crearUsuario(
        @AuthenticationPrincipal Usuario usuario,
        @RequestBody CrearUsuarioDTO datos) {

    if (usuario == null || !"ADMIN".equals(usuario.getRol())) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("No tienes permiso para crear usuarios.");
    }

    if (datos.nombre() == null || datos.nombre().isBlank()
            || datos.username() == null || datos.username().isBlank()
            || datos.password() == null || datos.password().isBlank()
            || datos.rol() == null
            || (!datos.rol().equals("ADMIN")
            && !datos.rol().equals("OPERADOR"))) {

        return ResponseEntity.badRequest()
                .body("Completa todos los campos correctamente.");
    }

    if (usuarioRepository.existsByUsername(datos.username().trim())) {
        return ResponseEntity.badRequest()
                .body("Ese nombre de usuario ya existe.");
    }

    Usuario nuevo = new Usuario();
    nuevo.setNombre(datos.nombre().trim());
    nuevo.setUsername(datos.username().trim());
    nuevo.setPassword(passwordEncoder.encode(datos.password()));
    nuevo.setRol(datos.rol());
    nuevo.setActivo(true);

    usuarioRepository.save(nuevo);

    return ResponseEntity.ok("Usuario creado correctamente.");
}
// Editar usuario (solo ADMIN)
@PutMapping("/usuarios/{id}")
public ResponseEntity<?> editarUsuario(
        @AuthenticationPrincipal Usuario usuario,
        @org.springframework.web.bind.annotation.PathVariable Long id,
        @RequestBody EditarUsuarioDTO datos) {

    if (usuario == null || !"ADMIN".equals(usuario.getRol())) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("No tienes permiso para editar usuarios.");
    }

    Usuario existente = usuarioRepository.findById(id).orElse(null);

    if (existente == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("Usuario no encontrado.");
    }

    if (datos.nombre() == null || datos.nombre().isBlank()
            || datos.username() == null || datos.username().isBlank()
            || datos.rol() == null
            || (!datos.rol().equals("ADMIN")
            && !datos.rol().equals("OPERADOR"))) {
        return ResponseEntity.badRequest()
                .body("Completa los campos correctamente.");
    }

    String nuevoUsername = datos.username().trim();

    if (!existente.getUsername().equals(nuevoUsername)
            && usuarioRepository.existsByUsername(nuevoUsername)) {
        return ResponseEntity.badRequest()
                .body("Ese nombre de usuario ya existe.");
    }
    // Evitar quitar el rol ADMIN al último administrador activo
    if ("ADMIN".equals(existente.getRol())
            && !"ADMIN".equals(datos.rol())
            && existente.isActivo()) {

        long administradoresActivos = usuarioRepository.findAll()
                .stream()
                .filter(u -> "ADMIN".equals(u.getRol()) && u.isActivo())
                .count();

        if (administradoresActivos <= 1) {
            return ResponseEntity.badRequest()
                    .body("No puedes quitar el rol al último administrador activo.");
        }
    }
    existente.setNombre(datos.nombre().trim());
    existente.setUsername(nuevoUsername);
    existente.setRol(datos.rol());

    usuarioRepository.save(existente);

    return ResponseEntity.ok("Usuario actualizado correctamente.");
}
    // Activar o desactivar usuario (solo ADMIN)
@PatchMapping("/usuarios/{id}/estado")
public ResponseEntity<?> cambiarEstadoUsuario(
        @AuthenticationPrincipal Usuario usuario,
        @org.springframework.web.bind.annotation.PathVariable Long id,
        @RequestBody CambiarEstadoUsuarioDTO datos) {

    if (usuario == null || !"ADMIN".equals(usuario.getRol())) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("No tienes permiso para cambiar el estado de usuarios.");
    }

    if (datos.activo() == null) {
        return ResponseEntity.badRequest()
                .body("Debes indicar el estado del usuario.");
    }

    Usuario existente = usuarioRepository.findById(id).orElse(null);

    if (existente == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("Usuario no encontrado.");
    }

    // Evitar que el administrador se desactive a sí mismo
    if (usuario.getId().equals(id) && !datos.activo()) {
        return ResponseEntity.badRequest()
                .body("No puedes desactivar tu propia cuenta.");
    }

    // Evitar que se desactive al último administrador activo
    if ("ADMIN".equals(existente.getRol())
            && existente.isActivo()
            && !datos.activo()) {

        long administradoresActivos = usuarioRepository.findAll()
                .stream()
                .filter(u -> "ADMIN".equals(u.getRol()) && u.isActivo())
                .count();

        if (administradoresActivos <= 1) {
            return ResponseEntity.badRequest()
                    .body("No puedes desactivar al último administrador activo.");
        }
    }

    existente.setActivo(datos.activo());
    usuarioRepository.save(existente);

    return ResponseEntity.ok(
            datos.activo()
                    ? "Usuario activado correctamente."
                    : "Usuario desactivado correctamente."
    );
}
    
// Restablecer contraseña (solo ADMIN)
@PostMapping("/usuarios/{id}/restablecer-password")
public ResponseEntity<?> restablecerPassword(
        @AuthenticationPrincipal Usuario usuario,
        @org.springframework.web.bind.annotation.PathVariable Long id) {

    if (usuario == null || !"ADMIN".equals(usuario.getRol())) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("No tienes permiso para restablecer contraseñas.");
    }

    Usuario existente = usuarioRepository.findById(id).orElse(null);

    if (existente == null) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("Usuario no encontrado.");
    }

    // Generar contraseña temporal aleatoria
    byte[] bytes = new byte[12];
    new SecureRandom().nextBytes(bytes);

    String temporal = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes);

    // Guardar la contraseña temporal mediante BCrypt
    existente.setPassword(passwordEncoder.encode(temporal));
    existente.setDebeCambiarPassword(true);

    usuarioRepository.save(existente);

    // Mostrar la contraseña temporal una sola vez al ADMIN
    return ResponseEntity.ok(
            new RestablecerPasswordDTO(
                    "Contraseña temporal generada correctamente.",
                    temporal
            )
    );
}
     // Cambiar contraseña temporal por una nueva
    @PostMapping("/cambiar-password")
    public ResponseEntity<?> cambiarPassword(
            @AuthenticationPrincipal Usuario usuario,
            @RequestBody CambiarPasswordDTO datos) {

        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new CambioPasswordRespuesta("Debes iniciar sesión."));
        }

        if (datos.passwordActual() == null
                || datos.passwordNueva() == null
                || datos.passwordNueva().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new CambioPasswordRespuesta("Completa todos los campos."));
        }

        if (!passwordEncoder.matches(
                datos.passwordActual(), usuario.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(new CambioPasswordRespuesta("La contraseña temporal es incorrecta."));
        }

        if (datos.passwordNueva().length() < 8) {
            return ResponseEntity.badRequest()
                    .body(new CambioPasswordRespuesta("La nueva contraseña debe tener al menos 8 caracteres."));
        }

        if (datos.passwordNueva().equals(datos.passwordActual())) {
            return ResponseEntity.badRequest()
                    .body(new CambioPasswordRespuesta("La nueva contraseña debe ser diferente."));
        }

        usuario.setPassword(passwordEncoder.encode(datos.passwordNueva()));
        usuario.setDebeCambiarPassword(false);

        usuarioRepository.save(usuario);

        return ResponseEntity.ok(
                new CambioPasswordRespuesta("Contraseña actualizada correctamente."));
    }   
    // Datos que se pueden mostrar en pantalla (sin contraseñas)
    public record UsuarioDTO(
            Long id,
            String nombre,
            String username,
            String rol,
            boolean activo
    ) {
    }

    public record CrearUsuarioDTO(
            String nombre,
            String username,
            String password,
            String rol
    ) {
    }
    public record EditarUsuarioDTO(
        String nombre,
        String username,
        String rol
) {
}
    public record RestablecerPasswordDTO(
        String mensaje,
        String passwordTemporal
) {
}
    public record CambiarEstadoUsuarioDTO(Boolean activo) {
}
        public record CambiarPasswordDTO(
            String passwordActual,
            String passwordNueva
    ) {
    }

    public record CambioPasswordRespuesta(String mensaje) {
    }
}
