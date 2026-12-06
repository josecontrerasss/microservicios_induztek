package cl.induztek.autenticacion.controller;

import cl.induztek.autenticacion.config.ManejadorExcepciones;
import cl.induztek.autenticacion.exception.ConflictoException;
import cl.induztek.autenticacion.exception.RecursoNoEncontradoException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.CambiarClaveDTO;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.ContactoTecnicoDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.model.TecnicoCrearDTO;
import cl.induztek.autenticacion.model.UsuarioActualizarDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.security.JwtFiltro;
import cl.induztek.autenticacion.security.UsuarioToken;
import cl.induztek.autenticacion.service.SolicitudCuentaService;
import cl.induztek.autenticacion.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    private static final String CLIENTE_VALIDO = """
            {
              "rut": "12345678-5",
              "razonSocial": "Servicios del Sur SpA",
              "telefono": "912345678",
              "correo": "contacto@empresa.cl"
            }
            """;

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private SolicitudCuentaService solicitudService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UsuarioController(usuarioService, solicitudService))
                .setControllerAdvice(new ManejadorExcepciones())
                .build();
    }

    @Test
    @DisplayName("Un supervisor lista los técnicos y recibe el listado con rol TECNICO")
    void supervisorListaTecnicos() throws Exception {
        UsuarioMostrarDTO tecnico = new UsuarioMostrarDTO();
        tecnico.setIdUsuario(7L);
        tecnico.setNombre("Técnico Uno");
        tecnico.setRol("TECNICO");
        tecnico.setIdRol(1);

        when(usuarioService.listarPorRol("TECNICO")).thenReturn(List.of(tecnico));

        mockMvc.perform(get("/usuarios")
                        .param("rol", "tecnico")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "SUPERVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].idUsuario").value(7))
                .andExpect(jsonPath("$[0].rol").value("TECNICO"));

        verify(usuarioService).listarPorRol("TECNICO");
    }

    @Test
    @DisplayName("Un técnico no puede listar usuarios y recibe 403")
    void tecnicoNoPuedeListar() throws Exception {
        mockMvc.perform(get("/usuarios")
                        .param("rol", "tecnico")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(3L, "TECNICO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403));

        verify(usuarioService, never()).listarPorRol(any());
    }

    @Test
    @DisplayName("Un cliente obtiene los datos de su propio perfil")
    void clienteObtieneSuPerfil() throws Exception {
        UsuarioMostrarDTO perfil = new UsuarioMostrarDTO();
        perfil.setIdUsuario(30L);
        perfil.setNombre("Cliente Uno");
        perfil.setCorreo("cli@induztek.cl");
        perfil.setRol("CLIENTE");
        perfil.setIdRol(4);

        when(usuarioService.obtenerUsuario(30L)).thenReturn(perfil);

        mockMvc.perform(get("/usuarios/30")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(30L, "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(30))
                .andExpect(jsonPath("$.correo").value("cli@induztek.cl"));
    }

    @Test
    @DisplayName("Un usuario intentando ver el perfil de otro recibe 403")
    void usuarioNoPuedeVerOtroPerfil() throws Exception {
        mockMvc.perform(get("/usuarios/30")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(99L, "CLIENTE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Solo puedes acceder a tu propio perfil"));

        verify(usuarioService, never()).obtenerUsuario(any());
    }

    @Test
    @DisplayName("Obtener un usuario inexistente responde 404")
    void obtenerUsuarioInexistente() throws Exception {
        when(usuarioService.obtenerUsuario(55L))
                .thenThrow(new RecursoNoEncontradoException("Usuario no encontrado con ID: 55"));

        mockMvc.perform(get("/usuarios/55")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(55L, "CLIENTE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.estado").value(404));
    }

    @Test
    @DisplayName("Un cliente actualiza su propio perfil con datos válidos y recibe 200")
    void actualizarPerfilExitoso() throws Exception {
        UsuarioMostrarDTO actualizado = new UsuarioMostrarDTO();
        actualizado.setIdUsuario(40L);
        actualizado.setNombre("Cliente Nuevo");
        actualizado.setCorreo("nuevo@induztek.cl");

        when(usuarioService.actualizarPerfil(eq(40L), any(UsuarioActualizarDTO.class))).thenReturn(actualizado);

        mockMvc.perform(put("/usuarios/40")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(40L, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Cliente Nuevo",
                                  "correo": "nuevo@induztek.cl"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("nuevo@induztek.cl"));
    }

    @Test
    @DisplayName("Un usuario no puede actualizar el perfil de otro y recibe 403")
    void actualizarPerfilAjenoResponde403() throws Exception {
        mockMvc.perform(put("/usuarios/40")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(99L, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Cliente Nuevo",
                                  "correo": "nuevo@induztek.cl"
                                }
                                """))
                .andExpect(status().isForbidden());

        verify(usuarioService, never()).actualizarPerfil(any(), any());
    }

    @Test
    @DisplayName("Actualizar con un correo ya usado por otro usuario responde 409")
    void actualizarPerfilCorreoEnUso() throws Exception {
        when(usuarioService.actualizarPerfil(eq(40L), any(UsuarioActualizarDTO.class)))
                .thenThrow(new ConflictoException("Ese correo ya está en uso"));

        mockMvc.perform(put("/usuarios/40")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(40L, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Cliente Nuevo",
                                  "correo": "nuevo@induztek.cl"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estado").value(409));
    }

    @Test
    @DisplayName("Actualizar con un correo mal formado falla la validación y responde 400")
    void actualizarPerfilValidacionInvalida() throws Exception {
        mockMvc.perform(put("/usuarios/40")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(40L, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "",
                                  "correo": "no-es-correo"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Datos de entrada inválidos"));
    }

    @Test
    @DisplayName("Un técnico cambia su clave con datos válidos y recibe 204")
    void cambiarClaveExitosa() throws Exception {
        mockMvc.perform(put("/usuarios/20/clave")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(20L, "TECNICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "claveActual": "Clave123!",
                                  "claveNueva": "Nueva456!"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(usuarioService).cambiarClave(eq(20L), any(CambiarClaveDTO.class));
    }

    @Test
    @DisplayName("Un usuario no puede cambiar la clave de otro y recibe 403")
    void cambiarClaveAjenaResponde403() throws Exception {
        mockMvc.perform(put("/usuarios/20/clave")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(99L, "TECNICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "claveActual": "Clave123!",
                                  "claveNueva": "Nueva456!"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Cambiar clave con la actual incorrecta responde 400")
    void cambiarClaveActualIncorrecta() throws Exception {
        doThrow(new SolicitudInvalidaException("La contraseña actual es incorrecta"))
                .when(usuarioService).cambiarClave(eq(20L), any(CambiarClaveDTO.class));

        mockMvc.perform(put("/usuarios/20/clave")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(20L, "TECNICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "claveActual": "mala",
                                  "claveNueva": "Nueva456!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La contraseña actual es incorrecta"));
    }

    @Test
    @DisplayName("Cambiar clave con una nueva contraseña débil falla la validación y responde 400")
    void cambiarClaveNuevaDebilResponde400() throws Exception {
        mockMvc.perform(put("/usuarios/20/clave")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(20L, "TECNICO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "claveActual": "Clave123!",
                                  "claveNueva": "corta"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.claveNueva").exists());
    }

    @Test
    @DisplayName("Un supervisor crea un técnico y recibe 201 con la clave temporal si el correo falla")
    void supervisorCreaTecnico() throws Exception {
        UsuarioMostrarDTO tecnico = new UsuarioMostrarDTO();
        tecnico.setIdUsuario(20L);
        tecnico.setNombre("Pedro Soto");
        tecnico.setRol("TECNICO");
        when(usuarioService.crearTecnico(any(TecnicoCrearDTO.class)))
                .thenReturn(new UsuarioCreadoDTO(tecnico));

        mockMvc.perform(post("/usuarios/tecnicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"15234567-4\",\"nombre\":\"Pedro\",\"apellido\":\"Soto\",\"telefono\":\"987654321\",\"correo\":\"pedro@induztek.cl\"}")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(3L, "SUPERVISOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.nombre").value("Pedro Soto"))
                .andExpect(jsonPath("$.correoEnviado").doesNotExist())
                .andExpect(jsonPath("$.claveTemporal").doesNotExist());
    }

    @Test
    @DisplayName("Un técnico no puede crear técnicos y recibe 403")
    void tecnicoNoPuedeCrearTecnicos() throws Exception {
        mockMvc.perform(post("/usuarios/tecnicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"15234567-4\",\"nombre\":\"Pedro\",\"apellido\":\"Soto\",\"telefono\":\"987654321\",\"correo\":\"pedro@induztek.cl\"}")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "TECNICO")))
                .andExpect(status().isForbidden());
        verify(usuarioService, never()).crearTecnico(any());
    }

    @Test
    @DisplayName("Un supervisor crea una empresa cliente y recibe 201 sin la clave si se envió por correo")
    void supervisorCreaCliente() throws Exception {
        UsuarioMostrarDTO cliente = new UsuarioMostrarDTO();
        cliente.setIdUsuario(30L);
        cliente.setNombre("Servicios del Sur SpA");
        cliente.setRol("CLIENTE");
        when(usuarioService.crearCliente(any(ClienteCrearDTO.class)))
                .thenReturn(new UsuarioCreadoDTO(cliente));

        mockMvc.perform(post("/usuarios/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_VALIDO)
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(3L, "SUPERVISOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.nombre").value("Servicios del Sur SpA"))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.correoEnviado").doesNotExist())
                .andExpect(jsonPath("$.claveTemporal").doesNotExist());
    }

    @Test
    @DisplayName("Un técnico no puede crear empresas cliente y recibe 403")
    void tecnicoNoPuedeCrearCliente() throws Exception {
        mockMvc.perform(post("/usuarios/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_VALIDO)
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "TECNICO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Solo el supervisor puede crear empresas"));

        verify(usuarioService, never()).crearCliente(any());
    }

    @Test
    @DisplayName("Crear una empresa cliente sin razón social responde 400")
    void crearClienteSinRazonSocialResponde400() throws Exception {
        mockMvc.perform(post("/usuarios/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rut": "12345678-5",
                                  "telefono": "912345678",
                                  "correo": "contacto@empresa.cl"
                                }
                                """)
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(3L, "SUPERVISOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.razonSocial").value("La razón social es obligatoria"));

        verify(usuarioService, never()).crearCliente(any());
    }

    @Test
    @DisplayName("Una empresa consulta el contacto de su técnico y recibe nombre, correo y teléfono")
    void clienteConsultaContactoTecnico() throws Exception {
        when(usuarioService.contactoTecnico(1L)).thenReturn(new ContactoTecnicoDTO(1L, "Juan Pérez", "tecnico@induztek.cl", "+56 9 8765 4321"));

        mockMvc.perform(get("/usuarios/tecnicos/1/contacto")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(10L, "CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Juan Pérez"))
                .andExpect(jsonPath("$.telefono").value("+56 9 8765 4321"));
    }

    private SolicitudCuentaDTO solicitud(String estado) {
        return new SolicitudCuentaDTO(5L, "76.543.210-3", "Eléctrica Norte SpA", null, "Ana Rojas", null,
                "912345678", "contacto@electricanorte.cl", "Necesitamos mantención de transformadores",
                estado, "06-12-2026 10:30");
    }

    @Test
    @DisplayName("El supervisor ve las solicitudes de cuenta pendientes")
    void supervisorListaSolicitudes() throws Exception {
        when(solicitudService.listarPendientes()).thenReturn(List.of(solicitud("PENDIENTE")));

        mockMvc.perform(get("/usuarios/solicitudes")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "SUPERVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].razonSocial").value("Eléctrica Norte SpA"))
                .andExpect(jsonPath("$[0].motivo").value("Necesitamos mantención de transformadores"));
    }

    @Test
    @DisplayName("Un técnico no puede ver las solicitudes de cuenta y recibe 403")
    void tecnicoNoListaSolicitudes() throws Exception {
        mockMvc.perform(get("/usuarios/solicitudes")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(3L, "TECNICO")))
                .andExpect(status().isForbidden());
        verify(solicitudService, never()).listarPendientes();
    }

    @Test
    @DisplayName("El supervisor rechaza una solicitud con motivo y recibe el estado RECHAZADA")
    void supervisorRechazaSolicitud() throws Exception {
        when(solicitudService.rechazar(5L, "El RUT no coincide")).thenReturn(solicitud("RECHAZADA"));

        mockMvc.perform(post("/usuarios/solicitudes/5/rechazar")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "SUPERVISOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"El RUT no coincide\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"));
    }

    @Test
    @DisplayName("Un cliente no puede rechazar solicitudes de cuenta y recibe 403")
    void clienteNoRechazaSolicitud() throws Exception {
        mockMvc.perform(post("/usuarios/solicitudes/5/rechazar")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(40L, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"El RUT no coincide\"}"))
                .andExpect(status().isForbidden());
        verify(solicitudService, never()).rechazar(any(), any());
    }

    @Test
    @DisplayName("Crear una empresa con idSolicitud aprueba la solicitud en vez de crear la empresa suelta")
    void crearEmpresaDesdeSolicitud() throws Exception {
        UsuarioMostrarDTO cliente = new UsuarioMostrarDTO();
        cliente.setIdUsuario(40L);
        cliente.setNombre("Eléctrica Norte SpA");
        when(solicitudService.aprobar(any(ClienteCrearDTO.class))).thenReturn(new UsuarioCreadoDTO(cliente));

        mockMvc.perform(post("/usuarios/clientes")
                        .requestAttr(JwtFiltro.ATRIBUTO_USUARIO, new UsuarioToken(1L, "SUPERVISOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_VALIDO.replace("\"correo\"", "\"idSolicitud\": 5, \"correo\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.idUsuario").value(40));
        verify(usuarioService, never()).crearCliente(any());
    }
}
