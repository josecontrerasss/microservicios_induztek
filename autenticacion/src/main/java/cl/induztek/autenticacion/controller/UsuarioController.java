package cl.induztek.autenticacion.controller;

import cl.induztek.autenticacion.exception.AccesoDenegadoException;
import cl.induztek.autenticacion.model.CambiarClaveDTO;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.ContactoTecnicoDTO;
import cl.induztek.autenticacion.model.RechazoSolicitudDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.model.TecnicoCrearDTO;
import cl.induztek.autenticacion.model.Usuario;
import cl.induztek.autenticacion.model.UsuarioActualizarDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.security.JwtFiltro;
import cl.induztek.autenticacion.security.UsuarioToken;
import cl.induztek.autenticacion.service.SolicitudCuentaService;
import cl.induztek.autenticacion.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuarios", description = "Perfil y cambio de clave del usuario autenticado")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final SolicitudCuentaService solicitudService;

    public UsuarioController(UsuarioService usuarioService, SolicitudCuentaService solicitudService) {
        this.usuarioService = usuarioService;
        this.solicitudService = solicitudService;
    }

    @Operation(summary = "Listar solicitudes de cuenta pendientes", description = "Solo el supervisor ve las empresas que pidieron una cuenta y aún no se revisan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Solo para supervisor")
    })
    @GetMapping("/solicitudes")
    public ResponseEntity<List<SolicitudCuentaDTO>> solicitudesPendientes(
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        exigirSupervisor(usuarioToken, "Solo el supervisor puede ver las solicitudes de cuenta");
        return ResponseEntity.ok(solicitudService.listarPendientes());
    }

    @Operation(summary = "Rechazar solicitud de cuenta", description = "El supervisor rechaza una solicitud pendiente con un motivo, que se envía al correo del solicitante.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Solicitud rechazada"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Solo para supervisor"),
            @ApiResponse(responseCode = "404", description = "La solicitud no existe o ya fue revisada")
    })
    @PostMapping("/solicitudes/{id}/rechazar")
    public ResponseEntity<SolicitudCuentaDTO> rechazarSolicitud(
            @PathVariable Long id,
            @Valid @RequestBody RechazoSolicitudDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        exigirSupervisor(usuarioToken, "Solo el supervisor puede rechazar solicitudes de cuenta");
        return ResponseEntity.ok(solicitudService.rechazar(id, dto.getMotivo()));
    }

    @Operation(summary = "Listar usuarios por rol", description = "Solo el supervisor puede listar técnicos o clientes para crear asignaciones.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Solo para supervisor")
    })
    @GetMapping
    public ResponseEntity<List<UsuarioMostrarDTO>> listarPorRol(
            @RequestParam String rol,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        if (!Usuario.ROL_SUPERVISOR.equals(usuarioToken.rol())) {
            throw new AccesoDenegadoException("Solo el supervisor puede listar usuarios");
        }
        return ResponseEntity.ok(usuarioService.listarPorRol(rol.trim().toUpperCase()));
    }

    @Operation(summary = "Crear técnico", description = "El supervisor crea un técnico con RUT, nombre, apellido, teléfono y correo. La contraseña temporal solo se devuelve si no se pudo enviar por correo.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Técnico creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Solo para supervisor"),
            @ApiResponse(responseCode = "409", description = "El RUT o el correo ya están registrados")
    })
    @PostMapping("/tecnicos")
    public ResponseEntity<UsuarioCreadoDTO> crearTecnico(
            @Valid @RequestBody TecnicoCrearDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        if (!Usuario.ROL_SUPERVISOR.equals(usuarioToken.rol())) {
            throw new AccesoDenegadoException("Solo el supervisor puede crear técnicos");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.crearTecnico(dto));
    }

    @Operation(summary = "Crear empresa cliente", description = "El supervisor crea una empresa cliente con RUT, razón social, teléfono y correo. Si viene idSolicitud, además aprueba esa solicitud de cuenta. La contraseña temporal solo se devuelve si no se pudo enviar por correo.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Empresa cliente creada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Solo para supervisor"),
            @ApiResponse(responseCode = "404", description = "La solicitud indicada no existe o ya fue revisada"),
            @ApiResponse(responseCode = "409", description = "El RUT o el correo ya están registrados")
    })
    @PostMapping("/clientes")
    public ResponseEntity<UsuarioCreadoDTO> crearCliente(
            @Valid @RequestBody ClienteCrearDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        exigirSupervisor(usuarioToken, "Solo el supervisor puede crear empresas");
        UsuarioCreadoDTO creado = dto.getIdSolicitud() == null
                ? usuarioService.crearCliente(dto)
                : solicitudService.aprobar(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @Operation(summary = "Contacto de un técnico", description = "Devuelve nombre, correo y teléfono de un técnico activo para que la empresa asignada pueda contactarlo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Contacto encontrado"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "404", description = "No existe un técnico activo con ese id")
    })
    @GetMapping("/tecnicos/{id}/contacto")
    public ResponseEntity<ContactoTecnicoDTO> contactoTecnico(@PathVariable Long id) {
        return ResponseEntity.ok(usuarioService.contactoTecnico(id));
    }

    @Operation(summary = "Obtener usuario", description = "Obtiene el perfil del usuario autenticado por su id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuario encontrado"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "No autorizado para acceder a este perfil"),
            @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioMostrarDTO> obtener(
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        verificarPropietario(id, usuarioToken);
        return ResponseEntity.ok(usuarioService.obtenerUsuario(id));
    }

    @Operation(summary = "Actualizar perfil", description = "Actualiza los datos del perfil del usuario autenticado")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "No autorizado para acceder a este perfil"),
            @ApiResponse(responseCode = "409", description = "El correo ya está en uso")
    })
    @PutMapping("/{id}")
    public ResponseEntity<UsuarioMostrarDTO> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody UsuarioActualizarDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        verificarPropietario(id, usuarioToken);
        return ResponseEntity.ok(usuarioService.actualizarPerfil(id, dto));
    }

    @Operation(summary = "Cambiar contraseña", description = "Cambia la contraseña del usuario autenticado")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Contraseña cambiada"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "No autorizado para acceder a este perfil")
    })
    @PutMapping("/{id}/clave")
    public ResponseEntity<Void> cambiarClave(
            @PathVariable Long id,
            @Valid @RequestBody CambiarClaveDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuarioToken) {
        verificarPropietario(id, usuarioToken);
        usuarioService.cambiarClave(id, dto);
        return ResponseEntity.noContent().build();
    }

    private void exigirSupervisor(UsuarioToken usuarioToken, String mensaje) {
        if (!Usuario.ROL_SUPERVISOR.equals(usuarioToken.rol())) {
            throw new AccesoDenegadoException(mensaje);
        }
    }

    private void verificarPropietario(Long id, UsuarioToken usuarioToken) {
        if (!usuarioToken.idUsuario().equals(id)) {
            throw new AccesoDenegadoException("Solo puedes acceder a tu propio perfil");
        }
    }
}
