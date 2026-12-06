package cl.induztek.autenticacion.controller;

import cl.induztek.autenticacion.config.ManejadorExcepciones;
import cl.induztek.autenticacion.exception.CredencialesInvalidasException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.AuthRespuestaDTO;
import cl.induztek.autenticacion.model.LoginDTO;
import cl.induztek.autenticacion.model.RecuperarClaveDTO;
import cl.induztek.autenticacion.model.RestablecerClaveDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.service.RecuperacionClaveService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private RecuperacionClaveService recuperacionService;

    @Mock
    private SolicitudCuentaService solicitudService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(usuarioService, recuperacionService, solicitudService))
                .setControllerAdvice(new ManejadorExcepciones())
                .build();
    }

    @Test
    @DisplayName("La ruta de registro público ya no existe y responde 404")
    void rutaDeRegistroResponde404() throws Exception {
        MockMvcBuilders.standaloneSetup(new AuthController(usuarioService, recuperacionService, solicitudService))
                .build()
                .perform(post("/auth/registro"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Iniciar sesión con credenciales correctas responde 200 con el JWT")
    void iniciarSesionResponde200() throws Exception {
        UsuarioMostrarDTO usuario = new UsuarioMostrarDTO();
        usuario.setIdUsuario(3L);
        usuario.setCorreo("tecnico@induztek.cl");
        usuario.setRol("TECNICO");
        usuario.setIdRol(1);

        AuthRespuestaDTO respuesta = new AuthRespuestaDTO("jwt-token", "TECNICO", usuario, false);
        when(usuarioService.iniciarSesion(any(LoginDTO.class))).thenReturn(respuesta);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "tecnico@induztek.cl",
                                  "password": "Clave123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.rol").value("TECNICO"))
                .andExpect(jsonPath("$.usuario.correo").value("tecnico@induztek.cl"));
    }

    @Test
    @DisplayName("Iniciar sesión con contraseña incorrecta responde 401")
    void iniciarSesionCredencialesInvalidasResponde401() throws Exception {
        when(usuarioService.iniciarSesion(any(LoginDTO.class)))
                .thenThrow(new CredencialesInvalidasException("Correo o contraseña incorrectos"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "tecnico@induztek.cl",
                                  "password": "mala"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value(401));
    }

    @Test
    @DisplayName("Iniciar sesión con correo inválido falla la validación y responde 400")
    void iniciarSesionCorreoInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "no-es-correo",
                                  "password": "Clave123!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.correo").exists());
    }

    @Test
    @DisplayName("Recuperar clave responde 202 aunque el correo exista")
    void recuperarClaveResponde202() throws Exception {
        mockMvc.perform(post("/auth/recuperar-clave")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "cliente@induztek.cl"
                                }
                                """))
                .andExpect(status().isAccepted());

        verify(recuperacionService).solicitarCodigo(any(RecuperarClaveDTO.class));
    }

    @Test
    @DisplayName("Recuperar clave con un correo mal formado responde 400")
    void recuperarClaveCorreoInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/auth/recuperar-clave")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "sin-arroba"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.correo").exists());
    }

    @Test
    @DisplayName("Restablecer clave con datos válidos responde 204")
    void restablecerClaveResponde204() throws Exception {
        mockMvc.perform(post("/auth/restablecer-clave")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "cliente@induztek.cl",
                                  "codigo": "123456",
                                  "claveNueva": "Nueva123!"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(recuperacionService).restablecerClave(any(RestablecerClaveDTO.class));
    }

    @Test
    @DisplayName("Restablecer clave con un código inválido responde 400")
    void restablecerClaveCodigoInvalidoResponde400() throws Exception {
        doThrow(new SolicitudInvalidaException("Código inválido o expirado"))
                .when(recuperacionService).restablecerClave(any(RestablecerClaveDTO.class));

        mockMvc.perform(post("/auth/restablecer-clave")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "cliente@induztek.cl",
                                  "codigo": "123456",
                                  "claveNueva": "Nueva123!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Código inválido o expirado"));
    }

    @Test
    @DisplayName("Restablecer clave con código no numérico falla la validación y responde 400")
    void restablecerClaveCodigoNoNumericoResponde400() throws Exception {
        mockMvc.perform(post("/auth/restablecer-clave")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "correo": "cliente@induztek.cl",
                                  "codigo": "abc",
                                  "claveNueva": "Nueva123!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.codigo").exists());
    }

    @Test
    @DisplayName("Un cuerpo JSON malformado responde 400 con mensaje de cuerpo inválido")
    void cuerpoMalformadoResponde400() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ esto no es JSON"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cuerpo de la solicitud no es válido"));
    }

    private static final String SOLICITUD_VALIDA = """
            {
              "rut": "76543210-3",
              "razonSocial": "Eléctrica Norte SpA",
              "contactoNombre": "Ana Rojas",
              "telefono": "912345678",
              "correo": "contacto@electricanorte.cl",
              "motivo": "Necesitamos mantención de transformadores"
            }
            """;

    private SolicitudCuentaDTO solicitudRecibida() {
        return new SolicitudCuentaDTO(5L, "76.543.210-3", "Eléctrica Norte SpA", null, "Ana Rojas", null,
                "912345678", "contacto@electricanorte.cl", "Necesitamos mantención de transformadores",
                "PENDIENTE", "06-12-2026 10:30");
    }

    @Test
    @DisplayName("Solicitar cuenta responde 201 y usa la última IP de X-Forwarded-For, la que agrega el gateway")
    void solicitarCuentaUsaUltimaIpReenviada() throws Exception {
        when(solicitudService.crear(any(SolicitudCuentaCrearDTO.class), eq("200.1.2.3"))).thenReturn(solicitudRecibida());

        mockMvc.perform(post("/auth/solicitudes")
                        .header("X-Forwarded-For", "1.1.1.1, 200.1.2.3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SOLICITUD_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idSolicitud").value(5))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    @DisplayName("Solicitar cuenta sin X-Forwarded-For usa la IP de la conexión")
    void solicitarCuentaSinCabeceraUsaIpDeConexion() throws Exception {
        when(solicitudService.crear(any(SolicitudCuentaCrearDTO.class), eq("127.0.0.1"))).thenReturn(solicitudRecibida());

        mockMvc.perform(post("/auth/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SOLICITUD_VALIDA))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Solicitar cuenta con un motivo de menos de 10 caracteres responde 400 y no llega al servicio")
    void solicitarCuentaConMotivoCorto() throws Exception {
        mockMvc.perform(post("/auth/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SOLICITUD_VALIDA.replace("Necesitamos mantención de transformadores", "corto")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").value("El motivo debe tener entre 10 y 500 caracteres"));
        verify(solicitudService, never()).crear(any(), anyString());
    }
}
