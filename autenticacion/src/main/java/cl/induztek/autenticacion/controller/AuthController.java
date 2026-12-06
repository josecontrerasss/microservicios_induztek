package cl.induztek.autenticacion.controller;

import cl.induztek.autenticacion.model.AuthRespuestaDTO;
import cl.induztek.autenticacion.model.LoginDTO;
import cl.induztek.autenticacion.model.RecuperarClaveDTO;
import cl.induztek.autenticacion.model.RestablecerClaveDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.service.RecuperacionClaveService;
import cl.induztek.autenticacion.service.SolicitudCuentaService;
import cl.induztek.autenticacion.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticación", description = "Inicio de sesión, recuperación de clave y solicitud de cuenta")
public class AuthController {

    private final UsuarioService usuarioService;
    private final RecuperacionClaveService recuperacionService;
    private final SolicitudCuentaService solicitudService;

    public AuthController(UsuarioService usuarioService, RecuperacionClaveService recuperacionService,
            SolicitudCuentaService solicitudService) {
        this.usuarioService = usuarioService;
        this.recuperacionService = recuperacionService;
        this.solicitudService = solicitudService;
    }

    @Operation(summary = "Solicitar cuenta de empresa", description = "Una empresa sin cuenta envía sus datos y el motivo. Queda pendiente hasta que un supervisor la apruebe o la rechace. Máximo 3 solicitudes por hora desde la misma conexión.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Solicitud recibida"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "409", description = "Ya existe una cuenta o una solicitud pendiente con ese RUT o correo"),
            @ApiResponse(responseCode = "429", description = "Demasiadas solicitudes desde la misma conexión")
    })
    @PostMapping("/solicitudes")
    public ResponseEntity<SolicitudCuentaDTO> solicitarCuenta(@Valid @RequestBody SolicitudCuentaCrearDTO dto,
            HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(solicitudService.crear(dto, ipCliente(request)));
    }

    static String ipCliente(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            String[] partes = reenviada.split(",");
            String ultima = partes[partes.length - 1].trim();
            if (!ultima.isEmpty()) {
                return ultima.length() > 45 ? ultima.substring(0, 45) : ultima;
            }
        }
        return request.getRemoteAddr();
    }

    @Operation(summary = "Iniciar sesión", description = "Autentica al usuario y devuelve un token JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autenticación exitosa"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "Credenciales inválidas")
    })
    @PostMapping("/login")
    public ResponseEntity<AuthRespuestaDTO> login(@Valid @RequestBody LoginDTO dto) {
        return ResponseEntity.ok(usuarioService.iniciarSesion(dto));
    }

    @Operation(summary = "Recuperar contraseña", description = "Envía un código de 6 dígitos al correo si está registrado. Siempre responde 202 para no revelar qué correos existen.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Solicitud aceptada"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos")
    })
    @PostMapping("/recuperar-clave")
    public ResponseEntity<Void> recuperarClave(@Valid @RequestBody RecuperarClaveDTO dto) {
        recuperacionService.solicitarCodigo(dto);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Restablecer contraseña", description = "Restablece la contraseña usando el código de recuperación")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Contraseña restablecida"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos")
    })
    @PostMapping("/restablecer-clave")
    public ResponseEntity<Void> restablecerClave(@Valid @RequestBody RestablecerClaveDTO dto) {
        recuperacionService.restablecerClave(dto);
        return ResponseEntity.noContent().build();
    }
}
