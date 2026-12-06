package cl.induztek.protocolos.controller;

import cl.induztek.protocolos.model.FotoRespuestaDTO;
import cl.induztek.protocolos.model.ProtocoloConMedicionesDTO;
import cl.induztek.protocolos.model.ProtocoloDTO;
import cl.induztek.protocolos.model.RechazoDTO;
import cl.induztek.protocolos.model.SyncRespuestaDTO;
import cl.induztek.protocolos.security.JwtFiltro;
import cl.induztek.protocolos.security.UsuarioToken;
import cl.induztek.protocolos.service.FotoService;
import cl.induztek.protocolos.service.ProtocoloService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Protocolos", description = "Protocolos de prueba, mediciones y sincronización")
public class ProtocoloController {

    private final ProtocoloService service;
    private final FotoService fotoService;

    public ProtocoloController(ProtocoloService service, FotoService fotoService) {
        this.service = service;
        this.fotoService = fotoService;
    }

    @Operation(summary = "Crear protocolo", description = "Registra un protocolo con sus mediciones y devuelve el protocolo creado.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Protocolo creado"),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Sin permisos"),
        @ApiResponse(responseCode = "409", description = "Conflicto, número de protocolo duplicado"),
        @ApiResponse(responseCode = "503", description = "Servicio remoto no disponible")
    })
    @PostMapping("/protocolos")
    public ResponseEntity<ProtocoloConMedicionesDTO> crear(
            @Valid @RequestBody ProtocoloConMedicionesDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(dto, usuario, autorizacion));
    }

    @Operation(summary = "Sincronizar protocolos", description = "Recibe los protocolos registrados sin conexión en la app. Los que ya existen se cuentan como sincronizados y los inválidos se informan en rechazados.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Sincronización procesada"),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Sin permisos"),
        @ApiResponse(responseCode = "503", description = "Servicio remoto no disponible")
    })
    @PostMapping("/protocolos/sincronizar")
    public ResponseEntity<SyncRespuestaDTO> sincronizar(
            @RequestBody List<ProtocoloConMedicionesDTO> lista,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario,
            @Parameter(hidden = true) @RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacion) {
        return ResponseEntity.ok(service.sincronizar(lista, usuario, autorizacion));
    }

    @Operation(summary = "Obtener protocolo", description = "Devuelve un protocolo con sus mediciones por identificador.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Protocolo encontrado"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Sin permisos"),
        @ApiResponse(responseCode = "404", description = "Protocolo no encontrado")
    })
    @GetMapping("/protocolos/{id}")
    public ResponseEntity<ProtocoloConMedicionesDTO> obtener(
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.obtener(id, usuario));
    }

    @Operation(summary = "Protocolos por cliente", description = "Lista los protocolos asociados a un cliente.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Listado obtenido"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Sin permisos")
    })
    @GetMapping("/clientes/{id}/protocolos")
    public ResponseEntity<List<ProtocoloDTO>> protocolosDeCliente(
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.protocolosDeCliente(id, usuario));
    }

    @Operation(summary = "Protocolos por técnico", description = "Lista los protocolos asociados a un técnico.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Listado obtenido"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Sin permisos")
    })
    @GetMapping("/tecnicos/{id}/protocolos")
    public ResponseEntity<List<ProtocoloDTO>> protocolosDeTecnico(
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.protocolosDeTecnico(id, usuario));
    }

    @Operation(summary = "Protocolos pendientes de revisión", description = "El supervisor ve los protocolos enviados desde terreno que aún no revisa.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Listado obtenido"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Solo para supervisor")
    })
    @GetMapping("/protocolos/pendientes")
    public ResponseEntity<List<ProtocoloConMedicionesDTO>> pendientes(
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.pendientesDeRevision(usuario));
    }

    @Operation(summary = "Aprobar protocolo", description = "El supervisor formaliza el protocolo y queda visible como oficial para el cliente.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Protocolo aprobado"),
        @ApiResponse(responseCode = "403", description = "Solo para supervisor"),
        @ApiResponse(responseCode = "404", description = "Protocolo no encontrado"),
        @ApiResponse(responseCode = "409", description = "Ya revisado")
    })
    @PutMapping("/protocolos/{id}/aprobar")
    public ResponseEntity<ProtocoloDTO> aprobar(
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.cambiarEstado(id, true, null, usuario));
    }

    @Operation(summary = "Rechazar protocolo", description = "El supervisor anula el protocolo con un motivo obligatorio y el protocolo deja de mostrarse al cliente.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Protocolo rechazado"),
        @ApiResponse(responseCode = "400", description = "Falta el motivo del rechazo o no es válido"),
        @ApiResponse(responseCode = "403", description = "Solo para supervisor"),
        @ApiResponse(responseCode = "404", description = "Protocolo no encontrado"),
        @ApiResponse(responseCode = "409", description = "Ya revisado")
    })
    @PutMapping("/protocolos/{id}/rechazar")
    public ResponseEntity<ProtocoloDTO> rechazar(
            @PathVariable Long id,
            @Valid @RequestBody RechazoDTO dto,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.ok(service.cambiarEstado(id, false, dto.getMotivo(), usuario));
    }

    @Operation(summary = "Subir foto", description = "El técnico sube una foto JPG o PNG de hasta 5 MB y recibe su URL.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Foto guardada"),
        @ApiResponse(responseCode = "400", description = "Foto ausente o inválida"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "403", description = "Solo para técnico"),
        @ApiResponse(responseCode = "503", description = "No se pudo guardar la foto")
    })
    @PostMapping(value = "/protocolos/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FotoRespuestaDTO> subirFoto(
            @RequestParam("archivo") MultipartFile archivo,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fotoService.guardar(archivo, usuario));
    }

    @Operation(summary = "Descargar foto", description = "Devuelve una foto JPG o PNG a un usuario autenticado.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Foto encontrada"),
        @ApiResponse(responseCode = "401", description = "No autenticado"),
        @ApiResponse(responseCode = "404", description = "Foto no encontrada"),
        @ApiResponse(responseCode = "503", description = "No se pudo leer la foto")
    })
    @GetMapping("/protocolos/fotos/{nombre}")
    public ResponseEntity<byte[]> descargarFoto(
            @PathVariable String nombre,
            @Parameter(hidden = true) @RequestAttribute(JwtFiltro.ATRIBUTO_USUARIO) UsuarioToken usuario) {
        FotoService.FotoDescargada foto = fotoService.leer(nombre);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.tipo()))
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                .body(foto.contenido());
    }
}
