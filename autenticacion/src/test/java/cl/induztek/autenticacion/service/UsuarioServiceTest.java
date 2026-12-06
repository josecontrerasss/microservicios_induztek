package cl.induztek.autenticacion.service;

import cl.induztek.autenticacion.model.ContactoTecnicoDTO;
import cl.induztek.autenticacion.exception.ConflictoException;
import cl.induztek.autenticacion.exception.CorreoNoEnviadoException;
import cl.induztek.autenticacion.exception.CredencialesInvalidasException;
import cl.induztek.autenticacion.exception.RecursoNoEncontradoException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.AuthRespuestaDTO;
import cl.induztek.autenticacion.model.CambiarClaveDTO;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.LoginDTO;
import cl.induztek.autenticacion.model.TecnicoCrearDTO;
import cl.induztek.autenticacion.model.Usuario;
import cl.induztek.autenticacion.model.UsuarioActualizarDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.repository.UsuarioRepository;
import cl.induztek.autenticacion.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private CorreoService correoService;

    @InjectMocks
    private UsuarioService service;

    @Test
    @DisplayName("Iniciar sesión con credenciales válidas devuelve un JWT con el rol del usuario")
    void iniciarSesionExitoso() {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo("Tecnico@Induztek.cl");
        dto.setPassword("Clave123!");

        Usuario usuario = usuario(3L, "tecnico@induztek.cl", Usuario.ROL_TECNICO, true, "hash");
        when(repository.findByCorreo("tecnico@induztek.cl")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Clave123!", "hash")).thenReturn(true);
        when(jwtService.generarToken(3L, "tecnico@induztek.cl", Usuario.ROL_TECNICO)).thenReturn("jwt-token");

        AuthRespuestaDTO respuesta = service.iniciarSesion(dto);

        assertThat(respuesta.getToken()).isEqualTo("jwt-token");
        assertThat(respuesta.getRol()).isEqualTo("TECNICO");
        assertThat(respuesta.getUsuario().getIdUsuario()).isEqualTo(3L);
        assertThat(respuesta.getUsuario().getIdRol()).isEqualTo(1);
        assertThat(respuesta.isDebeCambiarClave()).isFalse();
    }

    @Test
    @DisplayName("Al iniciar sesión con la clave temporal, la respuesta avisa que debe crear su contraseña")
    void iniciarSesionConClaveTemporal() {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo("nuevo@induztek.cl");
        dto.setPassword("Tec123456!");

        Usuario usuario = usuario(4L, "nuevo@induztek.cl", Usuario.ROL_TECNICO, true, "hash");
        usuario.setDebeCambiarClave(true);
        when(repository.findByCorreo("nuevo@induztek.cl")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Tec123456!", "hash")).thenReturn(true);
        when(jwtService.generarToken(4L, "nuevo@induztek.cl", Usuario.ROL_TECNICO)).thenReturn("jwt-token");

        assertThat(service.iniciarSesion(dto).isDebeCambiarClave()).isTrue();
    }

    @Test
    @DisplayName("Iniciar sesión con un correo inexistente responde credenciales inválidas")
    void iniciarSesionCorreoInexistente() {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo("no-existe@induztek.cl");
        dto.setPassword("Clave123!");

        when(repository.findByCorreo("no-existe@induztek.cl")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.iniciarSesion(dto))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos");
    }

    @Test
    @DisplayName("Iniciar sesión con contraseña incorrecta responde credenciales inválidas")
    void iniciarSesionPasswordIncorrecta() {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo("tecnico@induztek.cl");
        dto.setPassword("mala");

        Usuario usuario = usuario(3L, "tecnico@induztek.cl", Usuario.ROL_TECNICO, true, "hash");
        when(repository.findByCorreo("tecnico@induztek.cl")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("mala", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.iniciarSesion(dto))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos");
    }

    @Test
    @DisplayName("Un usuario inactivo no puede iniciar sesión")
    void iniciarSesionUsuarioInactivo() {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo("tecnico@induztek.cl");
        dto.setPassword("Clave123!");

        Usuario usuario = usuario(3L, "tecnico@induztek.cl", Usuario.ROL_TECNICO, false, "hash");
        when(repository.findByCorreo("tecnico@induztek.cl")).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.iniciarSesion(dto))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Correo o contraseña incorrectos");
        verify(jwtService, never()).generarToken(any(), any(), any());
    }

    @Test
    @DisplayName("Listar técnicos activos devuelve el rol como idRol 1")
    void listarTecnicosDevuelveIdRol1() {
        Usuario tecnico = usuario(7L, "tec@induztek.cl", Usuario.ROL_TECNICO, true, "hash");
        when(repository.findByRolAndActivoTrueOrderByNombreAsc("TECNICO"))
                .thenReturn(List.of(tecnico));

        List<UsuarioMostrarDTO> resultado = service.listarPorRol("TECNICO");

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).getIdRol()).isEqualTo(1);
        assertThat(resultado.get(0).getRol()).isEqualTo("TECNICO");
    }

    @Test
    @DisplayName("Listar supervisores devuelve el rol como idRol 3")
    void listarSupervisoresDevuelveIdRol3() {
        Usuario supervisor = usuario(8L, "sup@induztek.cl", Usuario.ROL_SUPERVISOR, true, "hash");
        when(repository.findByRolAndActivoTrueOrderByNombreAsc("SUPERVISOR"))
                .thenReturn(List.of(supervisor));

        List<UsuarioMostrarDTO> resultado = service.listarPorRol("SUPERVISOR");

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).getIdRol()).isEqualTo(3);
    }

    @Test
    @DisplayName("Listar un rol sin usuarios activos devuelve lista vacía")
    void listarRolSinUsuarios() {
        when(repository.findByRolAndActivoTrueOrderByNombreAsc("TECNICO")).thenReturn(List.of());
        assertThat(service.listarPorRol("TECNICO")).isEmpty();
    }

    @Test
    @DisplayName("Obtener un usuario existente devuelve sus datos")
    void obtenerUsuarioExistente() {
        Usuario cliente = usuario(9L, "cli@induztek.cl", Usuario.ROL_CLIENTE, true, "hash");
        when(repository.findById(9L)).thenReturn(Optional.of(cliente));

        UsuarioMostrarDTO dto = service.obtenerUsuario(9L);

        assertThat(dto.getIdUsuario()).isEqualTo(9L);
        assertThat(dto.getCorreo()).isEqualTo("cli@induztek.cl");
        assertThat(dto.getIdRol()).isEqualTo(4);
    }

    @Test
    @DisplayName("Obtener un usuario inexistente responde recurso no encontrado")
    void obtenerUsuarioInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerUsuario(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Usuario no encontrado con ID: 99");
    }

    @Test
    @DisplayName("Actualizar perfil con correo nuevo y datos válidos guarda los cambios")
    void actualizarPerfilExitoso() {
        Usuario cliente = usuario(11L, "viejo@induztek.cl", Usuario.ROL_CLIENTE, true, "hash");
        when(repository.findById(11L)).thenReturn(Optional.of(cliente));
        when(repository.existsByCorreoAndIdNot("nuevo@induztek.cl", 11L)).thenReturn(false);
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioActualizarDTO dto = new UsuarioActualizarDTO();
        dto.setNombre("  Juan Actualizado ");
        dto.setCorreo("  Nuevo@Induztek.CL ");
        dto.setTelefono("+56911112222");
        dto.setGiro("Servicios");
        dto.setContactoNombre("Pedro");
        dto.setContactoCargo("Jefe");

        UsuarioMostrarDTO resultado = service.actualizarPerfil(11L, dto);

        assertThat(resultado.getNombre()).isEqualTo("Juan Actualizado");
        assertThat(resultado.getCorreo()).isEqualTo("nuevo@induztek.cl");
        assertThat(resultado.getTelefono()).isEqualTo("+56911112222");
        assertThat(resultado.getContactoNombre()).isEqualTo("Pedro");
    }

    @Test
    @DisplayName("Actualizar perfil con correo usado por otro usuario responde conflicto")
    void actualizarPerfilCorreoEnUso() {
        Usuario cliente = usuario(11L, "viejo@induztek.cl", Usuario.ROL_CLIENTE, true, "hash");
        when(repository.findById(11L)).thenReturn(Optional.of(cliente));
        when(repository.existsByCorreoAndIdNot("nuevo@induztek.cl", 11L)).thenReturn(true);

        UsuarioActualizarDTO dto = new UsuarioActualizarDTO();
        dto.setNombre("Juan");
        dto.setCorreo("nuevo@induztek.cl");

        assertThatThrownBy(() -> service.actualizarPerfil(11L, dto))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ese correo ya está en uso");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Actualizar un usuario inexistente responde recurso no encontrado")
    void actualizarPerfilUsuarioNoExiste() {
        when(repository.findById(50L)).thenReturn(Optional.empty());
        UsuarioActualizarDTO dto = new UsuarioActualizarDTO();
        dto.setNombre("Juan");
        dto.setCorreo("juan@induztek.cl");

        assertThatThrownBy(() -> service.actualizarPerfil(50L, dto))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Cambiar la clave con la actual correcta y una nueva distinta guarda el nuevo hash y quita el aviso de clave temporal")
    void cambiarClaveExitoso() {
        Usuario usuario = usuario(20L, "tec@induztek.cl", Usuario.ROL_TECNICO, true, "hash-viejo");
        usuario.setDebeCambiarClave(true);
        when(repository.findById(20L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hash-viejo")).thenReturn(true);
        when(passwordEncoder.encode("Nueva456!")).thenReturn("hash-nuevo");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        CambiarClaveDTO dto = new CambiarClaveDTO();
        dto.setClaveActual("Vieja123!");
        dto.setClaveNueva("Nueva456!");

        service.cambiarClave(20L, dto);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getContrasena()).isEqualTo("hash-nuevo");
        assertThat(captor.getValue().getDebeCambiarClave()).isFalse();
    }

    @Test
    @DisplayName("Cambiar la clave con la actual incorrecta responde solicitud inválida")
    void cambiarClaveActualIncorrecta() {
        Usuario usuario = usuario(20L, "tec@induztek.cl", Usuario.ROL_TECNICO, true, "hash-viejo");
        when(repository.findById(20L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("mala", "hash-viejo")).thenReturn(false);

        CambiarClaveDTO dto = new CambiarClaveDTO();
        dto.setClaveActual("mala");
        dto.setClaveNueva("Nueva456!");

        assertThatThrownBy(() -> service.cambiarClave(20L, dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La contraseña actual es incorrecta");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Cambiar la clave por la misma actual responde solicitud inválida")
    void cambiarClaveIgualALaActual() {
        Usuario usuario = usuario(20L, "tec@induztek.cl", Usuario.ROL_TECNICO, true, "hash-viejo");
        when(repository.findById(20L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hash-viejo")).thenReturn(true);

        CambiarClaveDTO dto = new CambiarClaveDTO();
        dto.setClaveActual("Vieja123!");
        dto.setClaveNueva("Vieja123!");

        assertThatThrownBy(() -> service.cambiarClave(20L, dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La nueva contraseña debe ser distinta a la actual");
    }

    @Test
    @DisplayName("Cambiar la clave de un usuario inexistente responde recurso no encontrado")
    void cambiarClaveUsuarioNoExiste() {
        when(repository.findById(50L)).thenReturn(Optional.empty());
        CambiarClaveDTO dto = new CambiarClaveDTO();
        dto.setClaveActual("Vieja123!");
        dto.setClaveNueva("Nueva456!");

        assertThatThrownBy(() -> service.cambiarClave(50L, dto))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    private Usuario usuario(Long id, String correo, String rol, Boolean activo, String contrasena) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setCorreo(correo);
        usuario.setNombre("Usuario de prueba");
        usuario.setRut("12.345.678-5");
        usuario.setRol(rol);
        usuario.setActivo(activo);
        usuario.setContrasena(contrasena);
        return usuario;
    }

    @Test
    @DisplayName("Actualizar perfil con un teléfono corto responde solicitud inválida")
    void actualizarPerfilConTelefonoInvalido() {
        Usuario cliente = usuario(11L, "viejo@induztek.cl", Usuario.ROL_CLIENTE, true, "hash");
        when(repository.findById(11L)).thenReturn(Optional.of(cliente));

        UsuarioActualizarDTO dto = new UsuarioActualizarDTO();
        dto.setNombre("Juan");
        dto.setCorreo("viejo@induztek.cl");
        dto.setTelefono("1111111");

        assertThatThrownBy(() -> service.actualizarPerfil(11L, dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("Teléfono inválido. Ejemplo: +56 9 1234 5678");
        verify(repository, never()).save(any());
    }

    private TecnicoCrearDTO tecnicoValido() {
        TecnicoCrearDTO dto = new TecnicoCrearDTO();
        dto.setRut("15234567-4");
        dto.setNombre(" pedro ");
        dto.setApellido("SOTO");
        dto.setTelefono("+56 9 8765 4321");
        dto.setCorreo(" Pedro.Soto@Induztek.cl ");
        return dto;
    }

    @Test
    @DisplayName("Crear un técnico guarda la clave codificada, la envía por correo y le pide cambiarla al entrar")
    void crearTecnicoExitoso() {
        when(repository.existsByRut("15.234.567-4")).thenReturn(false);
        when(repository.existsByCorreo("pedro.soto@induztek.cl")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(20L);
            return u;
        });

        UsuarioCreadoDTO resultado = service.crearTecnico(tecnicoValido());

        assertThat(resultado.getUsuario().getIdUsuario()).isEqualTo(20L);
        assertThat(resultado.getUsuario().getNombre()).isEqualTo("Pedro Soto");
        assertThat(resultado.getUsuario().getRut()).isEqualTo("15.234.567-4");
        assertThat(resultado.getUsuario().getCorreo()).isEqualTo("pedro.soto@induztek.cl");
        assertThat(resultado.getUsuario().getRol()).isEqualTo(Usuario.ROL_TECNICO);

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        ArgumentCaptor<String> claveCaptor = ArgumentCaptor.forClass(String.class);
        InOrder orden = inOrder(passwordEncoder, repository, correoService);
        orden.verify(passwordEncoder).encode(claveCaptor.capture());
        orden.verify(repository).save(usuarioCaptor.capture());
        orden.verify(correoService).enviarClaveTemporal(same(usuarioCaptor.getValue()), eq(claveCaptor.getValue()));

        assertThat(claveCaptor.getValue()).matches("Tec\\d{6}!");
        assertThat(usuarioCaptor.getValue().getContrasena()).isEqualTo("hash");
        assertThat(usuarioCaptor.getValue().getDebeCambiarClave()).isTrue();
    }

    @Test
    @DisplayName("Si no sale el correo con la clave temporal, la cuenta del técnico no se crea y la clave no se devuelve")
    void crearTecnicoConCorreoFallido() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new MailSendException("El correo no está configurado"))
                .when(correoService).enviarClaveTemporal(any(Usuario.class), anyString());

        assertThatThrownBy(() -> service.crearTecnico(tecnicoValido()))
                .isInstanceOf(CorreoNoEnviadoException.class)
                .hasMessage("No se pudo enviar la contraseña temporal a pedro.soto@induztek.cl. "
                        + "La cuenta no se creó: revisa la configuración del correo e inténtalo de nuevo.");
    }

    @Test
    @DisplayName("Crear un técnico con números en el nombre responde solicitud inválida")
    void crearTecnicoConNombreInvalido() {
        TecnicoCrearDTO dto = tecnicoValido();
        dto.setNombre("Pedro2");

        assertThatThrownBy(() -> service.crearTecnico(dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El nombre y el apellido deben tener solo letras, entre 2 y 30");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Crear un técnico con RUT inválido responde solicitud inválida")
    void crearTecnicoConRutInvalido() {
        TecnicoCrearDTO dto = tecnicoValido();
        dto.setRut("11.111.111-1");

        assertThatThrownBy(() -> service.crearTecnico(dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("RUT inválido");
    }

    @Test
    @DisplayName("Crear un técnico con teléfono o correo inválido responde solicitud inválida")
    void crearTecnicoConContactoInvalido() {
        TecnicoCrearDTO telefonoMalo = tecnicoValido();
        telefonoMalo.setTelefono("1111111");
        TecnicoCrearDTO correoMalo = tecnicoValido();
        correoMalo.setCorreo("1111@asdas.cl");
        TecnicoCrearDTO apellidoMalo = tecnicoValido();
        apellidoMalo.setApellido("S");

        assertThatThrownBy(() -> service.crearTecnico(telefonoMalo))
                .hasMessage("Teléfono inválido. Ejemplo: +56 9 1234 5678");
        assertThatThrownBy(() -> service.crearTecnico(correoMalo))
                .hasMessage("Correo electrónico inválido");
        assertThatThrownBy(() -> service.crearTecnico(apellidoMalo))
                .hasMessage("El nombre y el apellido deben tener solo letras, entre 2 y 30");
    }

    @Test
    @DisplayName("Crear un técnico con RUT o correo ya registrado responde conflicto")
    void crearTecnicoDuplicado() {
        when(repository.existsByRut("15.234.567-4")).thenReturn(false);
        when(repository.existsByCorreo("pedro.soto@induztek.cl")).thenReturn(true);

        assertThatThrownBy(() -> service.crearTecnico(tecnicoValido()))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El RUT o el correo ya están registrados");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Crear una empresa cliente guarda los datos normalizados y envía la clave temporal")
    void crearClienteExitoso() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(30L);
            return u;
        });
        UsuarioCreadoDTO resultado = service.crearCliente(clienteValido());

        assertThat(resultado.getUsuario().getIdUsuario()).isEqualTo(30L);
        assertThat(resultado.getUsuario().getIdRol()).isEqualTo(4);

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        ArgumentCaptor<String> claveCaptor = ArgumentCaptor.forClass(String.class);
        verify(repository).save(usuarioCaptor.capture());
        verify(passwordEncoder).encode(claveCaptor.capture());

        Usuario guardado = usuarioCaptor.getValue();
        assertThat(guardado.getRol()).isEqualTo(Usuario.ROL_CLIENTE);
        assertThat(guardado.getActivo()).isTrue();
        assertThat(guardado.getRut()).isEqualTo("12.345.678-5");
        assertThat(guardado.getNombre()).isEqualTo("Servicios del Sur SpA");
        assertThat(guardado.getCorreo()).isEqualTo("contacto@empresa.cl");
        assertThat(guardado.getTelefono()).isEqualTo("+56 9 1234 5678");
        assertThat(guardado.getGiro()).isEqualTo("Mantención industrial");
        assertThat(guardado.getContactoNombre()).isEqualTo("María Pérez");
        assertThat(guardado.getContactoCargo()).isEqualTo("Jefa de Operaciones");
        assertThat(guardado.getContrasena()).isEqualTo("hash");
        assertThat(guardado.getDebeCambiarClave()).isTrue();
        assertThat(claveCaptor.getValue()).matches("Cli\\d{6}!");
        verify(correoService).enviarClaveTemporal(same(guardado), eq(claveCaptor.getValue()));
    }

    @Test
    @DisplayName("Crear una empresa cliente admite datos opcionales vacíos")
    void crearClienteSinDatosOpcionales() {
        ClienteCrearDTO dto = clienteValido();
        dto.setGiro("   ");
        dto.setContactoNombre("");
        dto.setContactoCargo(null);
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioCreadoDTO resultado = service.crearCliente(dto);

        assertThat(resultado.getUsuario().getGiro()).isNull();
        assertThat(resultado.getUsuario().getContactoNombre()).isNull();
        assertThat(resultado.getUsuario().getContactoCargo()).isNull();
        verify(correoService).enviarClaveTemporal(any(Usuario.class), anyString());
    }

    @Test
    @DisplayName("Si no sale el correo con la clave temporal, la empresa no se crea")
    void crearClienteConCorreoFallido() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new MailSendException("Authentication failed"))
                .when(correoService).enviarClaveTemporal(any(Usuario.class), anyString());

        assertThatThrownBy(() -> service.crearCliente(clienteValido()))
                .isInstanceOf(CorreoNoEnviadoException.class)
                .hasMessageContaining("contacto@empresa.cl");
    }

    @Test
    @DisplayName("Crear una empresa cliente con RUT inválido responde solicitud inválida")
    void crearClienteConRutInvalido() {
        ClienteCrearDTO dto = clienteValido();
        dto.setRut("12345678-9");

        verificarClienteInvalido(dto, "RUT inválido");
    }

    @Test
    @DisplayName("Crear una empresa cliente con razón social sin letras responde solicitud inválida")
    void crearClienteConRazonSocialInvalida() {
        ClienteCrearDTO dto = clienteValido();
        dto.setRazonSocial("123 & 456");

        verificarClienteInvalido(dto, "La razón social debe tener entre 2 y 150 caracteres y al menos una letra");
    }

    @Test
    @DisplayName("Crear una empresa cliente con números en el nombre de contacto responde solicitud inválida")
    void crearClienteConNombreContactoInvalido() {
        ClienteCrearDTO dto = clienteValido();
        dto.setContactoNombre("María 2");

        verificarClienteInvalido(dto, "El nombre de contacto debe tener solo letras, entre 2 y 60");
    }

    @Test
    @DisplayName("Crear una empresa cliente con un cargo de contacto sin letras responde solicitud inválida")
    void crearClienteConCargoContactoSinLetras() {
        ClienteCrearDTO dto = clienteValido();
        dto.setContactoCargo("123-456");

        verificarClienteInvalido(dto, "El cargo de contacto no es válido");
    }

    @Test
    @DisplayName("Crear una empresa cliente con un cargo de contacto de más de 60 caracteres responde solicitud inválida")
    void crearClienteConCargoContactoLargo() {
        ClienteCrearDTO dto = clienteValido();
        dto.setContactoCargo("A".repeat(61));

        verificarClienteInvalido(dto, "El cargo de contacto no es válido");
    }

    @Test
    @DisplayName("Crear una empresa cliente sin teléfono responde solicitud inválida")
    void crearClienteSinTelefono() {
        ClienteCrearDTO dto = clienteValido();
        dto.setTelefono(null);

        verificarClienteInvalido(dto, "Teléfono inválido. Ejemplo: +56 9 1234 5678");
    }

    @Test
    @DisplayName("Crear una empresa cliente con teléfono inválido responde solicitud inválida")
    void crearClienteConTelefonoInvalido() {
        ClienteCrearDTO dto = clienteValido();
        dto.setTelefono("999999999");

        verificarClienteInvalido(dto, "Teléfono inválido. Ejemplo: +56 9 1234 5678");
    }

    @Test
    @DisplayName("Crear una empresa cliente con correo inválido responde solicitud inválida")
    void crearClienteConCorreoInvalido() {
        ClienteCrearDTO dto = clienteValido();
        dto.setCorreo("123@empresa.cl");

        verificarClienteInvalido(dto, "Correo electrónico inválido");
    }

    @Test
    @DisplayName("Crear una empresa cliente con RUT ya registrado responde conflicto")
    void crearClienteConRutDuplicado() {
        when(repository.existsByRut("12.345.678-5")).thenReturn(true);

        assertThatThrownBy(() -> service.crearCliente(clienteValido()))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El RUT o el correo ya están registrados");
        verify(repository, never()).save(any());
        verifyNoInteractions(correoService);
    }

    @Test
    @DisplayName("Crear una empresa cliente con correo ya registrado responde conflicto")
    void crearClienteConCorreoDuplicado() {
        when(repository.existsByCorreo("contacto@empresa.cl")).thenReturn(true);

        assertThatThrownBy(() -> service.crearCliente(clienteValido()))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El RUT o el correo ya están registrados");
        verify(repository, never()).save(any());
        verifyNoInteractions(correoService);
    }

    private ClienteCrearDTO clienteValido() {
        ClienteCrearDTO dto = new ClienteCrearDTO();
        dto.setRut("12345678-5");
        dto.setRazonSocial(" Servicios del Sur SpA ");
        dto.setGiro(" Mantención industrial ");
        dto.setContactoNombre(" María Pérez ");
        dto.setContactoCargo(" Jefa de Operaciones ");
        dto.setTelefono(" +56 9 1234 5678 ");
        dto.setCorreo(" Contacto@Empresa.CL ");
        return dto;
    }

    private void verificarClienteInvalido(ClienteCrearDTO dto, String mensaje) {
        assertThatThrownBy(() -> service.crearCliente(dto))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage(mensaje);
        verifyNoInteractions(repository, passwordEncoder, correoService);
    }

    @Test
    @DisplayName("El contacto de un técnico activo devuelve su nombre, correo y teléfono")
    void contactoTecnicoActivo() {
        Usuario tecnico = usuario(1L, "tecnico@induztek.cl", Usuario.ROL_TECNICO, true, "hash");
        tecnico.setTelefono("+56 9 8765 4321");
        when(repository.findById(1L)).thenReturn(Optional.of(tecnico));

        ContactoTecnicoDTO contacto = service.contactoTecnico(1L);

        assertThat(contacto.correo()).isEqualTo("tecnico@induztek.cl");
        assertThat(contacto.telefono()).isEqualTo("+56 9 8765 4321");
    }

    @Test
    @DisplayName("Pedir el contacto de un usuario que no es técnico responde no encontrado")
    void contactoDeNoTecnicoNoSeEntrega() {
        when(repository.findById(10L)).thenReturn(Optional.of(usuario(10L, "cliente@induztek.cl", Usuario.ROL_CLIENTE, true, "hash")));

        assertThatThrownBy(() -> service.contactoTecnico(10L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Técnico no encontrado");
    }
}
