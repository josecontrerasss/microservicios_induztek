package cl.induztek.autenticacion.service;

import java.security.SecureRandom;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.induztek.autenticacion.exception.ConflictoException;
import cl.induztek.autenticacion.exception.CorreoNoEnviadoException;
import cl.induztek.autenticacion.exception.CredencialesInvalidasException;
import cl.induztek.autenticacion.exception.RecursoNoEncontradoException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.AuthRespuestaDTO;
import cl.induztek.autenticacion.model.CambiarClaveDTO;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.ContactoTecnicoDTO;
import cl.induztek.autenticacion.model.LoginDTO;
import cl.induztek.autenticacion.model.TecnicoCrearDTO;
import cl.induztek.autenticacion.model.Usuario;
import cl.induztek.autenticacion.model.UsuarioActualizarDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.repository.UsuarioRepository;
import cl.induztek.autenticacion.security.JwtService;

@Service
public class UsuarioService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UsuarioService.class);
    private final UsuarioRepository repository;
    private static final String CORREO_INVALIDO = "Correo electrónico inválido";
    private static final String TELEFONO_INVALIDO = "Teléfono inválido. Ejemplo: +56 9 1234 5678";

    private final SecureRandom aleatorio = new SecureRandom();
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CorreoService correoService;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder, JwtService jwtService,
            CorreoService correoService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.correoService = correoService;
    }

    @Transactional
    public UsuarioCreadoDTO crearTecnico(TecnicoCrearDTO dto) {
        if (!RutValidador.esValido(dto.getRut())) {
            throw new SolicitudInvalidaException("RUT inválido");
        }
        if (!ContactoValidador.esNombreValido(dto.getNombre()) || !ContactoValidador.esNombreValido(dto.getApellido())) {
            throw new SolicitudInvalidaException("El nombre y el apellido deben tener solo letras, entre 2 y 30");
        }
        if (!ContactoValidador.esTelefonoValido(dto.getTelefono())) {
            throw new SolicitudInvalidaException(TELEFONO_INVALIDO);
        }
        if (!ContactoValidador.esCorreoValido(dto.getCorreo())) {
            throw new SolicitudInvalidaException(CORREO_INVALIDO);
        }
        String rut = RutValidador.formatear(dto.getRut());
        String correo = normalizarCorreo(dto.getCorreo());
        if (repository.existsByRut(rut) || repository.existsByCorreo(correo)) {
            throw new ConflictoException("El RUT o el correo ya están registrados");
        }

        Usuario usuario = new Usuario();
        usuario.setRut(rut);
        usuario.setNombre(capitalizar(dto.getNombre()) + " " + capitalizar(dto.getApellido()));
        usuario.setCorreo(correo);
        usuario.setTelefono(dto.getTelefono().trim());
        usuario.setRol(Usuario.ROL_TECNICO);
        usuario.setActivo(true);
        return guardarConClaveTemporal(usuario, "Tec");
    }

    @Transactional
    public UsuarioCreadoDTO crearCliente(ClienteCrearDTO dto) {
        validarDatosEmpresa(dto);

        Usuario usuario = new Usuario();
        usuario.setRut(RutValidador.formatear(dto.getRut()));
        usuario.setNombre(dto.getRazonSocial().trim());
        usuario.setCorreo(normalizarCorreo(dto.getCorreo()));
        usuario.setTelefono(dto.getTelefono().trim());
        usuario.setRol(Usuario.ROL_CLIENTE);
        usuario.setActivo(true);
        usuario.setGiro(textoOpcional(dto.getGiro()));
        usuario.setContactoNombre(textoOpcional(dto.getContactoNombre()));
        usuario.setContactoCargo(textoOpcional(dto.getContactoCargo()));
        return guardarConClaveTemporal(usuario, "Cli");
    }

    public void validarDatosEmpresa(ClienteCrearDTO dto) {
        if (!RutValidador.esValido(dto.getRut())) {
            throw new SolicitudInvalidaException("RUT inválido");
        }
        if (!ContactoValidador.esRazonSocialValida(dto.getRazonSocial())) {
            throw new SolicitudInvalidaException("La razón social debe tener entre 2 y 150 caracteres y al menos una letra");
        }
        String contactoNombre = textoOpcional(dto.getContactoNombre());
        if (contactoNombre != null && !ContactoValidador.esNombreCompletoValido(contactoNombre)) {
            throw new SolicitudInvalidaException("El nombre de contacto debe tener solo letras, entre 2 y 60");
        }
        String contactoCargo = textoOpcional(dto.getContactoCargo());
        if (contactoCargo != null && (contactoCargo.length() > 60
                || contactoCargo.codePoints().noneMatch(Character::isLetter))) {
            throw new SolicitudInvalidaException("El cargo de contacto no es válido");
        }
        if (!ContactoValidador.esTelefonoValido(dto.getTelefono())) {
            throw new SolicitudInvalidaException(TELEFONO_INVALIDO);
        }
        if (!ContactoValidador.esCorreoValido(dto.getCorreo())) {
            throw new SolicitudInvalidaException(CORREO_INVALIDO);
        }
        if (repository.existsByRut(RutValidador.formatear(dto.getRut()))
                || repository.existsByCorreo(normalizarCorreo(dto.getCorreo()))) {
            throw new ConflictoException("El RUT o el correo ya están registrados");
        }
    }

    public AuthRespuestaDTO iniciarSesion(LoginDTO dto) {
        Usuario usuario = repository.findByCorreo(normalizarCorreo(dto.getCorreo()))
                .orElseThrow(() -> new CredencialesInvalidasException("Correo o contraseña incorrectos"));
        if (!Boolean.TRUE.equals(usuario.getActivo())
                || !passwordEncoder.matches(dto.getPassword(), usuario.getContrasena())) {
            throw new CredencialesInvalidasException("Correo o contraseña incorrectos");
        }
        String token = jwtService.generarToken(usuario.getId(), usuario.getCorreo(), usuario.getRol());
        return new AuthRespuestaDTO(token, usuario.getRol(), convertirADTO(usuario),
                Boolean.TRUE.equals(usuario.getDebeCambiarClave()));
    }

    public List<UsuarioMostrarDTO> listarPorRol(String rol) {
        return repository.findByRolAndActivoTrueOrderByNombreAsc(rol).stream().map(this::convertirADTO).toList();
    }

    public UsuarioMostrarDTO obtenerUsuario(Long id) {
        return convertirADTO(buscarPorId(id));
    }

    public UsuarioMostrarDTO actualizarPerfil(Long id, UsuarioActualizarDTO dto) {
        Usuario usuario = buscarPorId(id);
        validarContacto(dto.getCorreo(), dto.getTelefono());
        String correo = normalizarCorreo(dto.getCorreo());
        if (repository.existsByCorreoAndIdNot(correo, id)) {
            throw new ConflictoException("Ese correo ya está en uso");
        }
        usuario.setNombre(dto.getNombre().trim());
        usuario.setCorreo(correo);
        usuario.setTelefono(textoOpcional(dto.getTelefono()));
        usuario.setGiro(textoOpcional(dto.getGiro()));
        usuario.setContactoNombre(textoOpcional(dto.getContactoNombre()));
        usuario.setContactoCargo(textoOpcional(dto.getContactoCargo()));
        return convertirADTO(repository.save(usuario));
    }

    public void cambiarClave(Long id, CambiarClaveDTO dto) {
        Usuario usuario = buscarPorId(id);
        if (!passwordEncoder.matches(dto.getClaveActual(), usuario.getContrasena())) {
            throw new SolicitudInvalidaException("La contraseña actual es incorrecta");
        }
        if (dto.getClaveActual().equals(dto.getClaveNueva())) {
            throw new SolicitudInvalidaException("La nueva contraseña debe ser distinta a la actual");
        }
        usuario.setContrasena(passwordEncoder.encode(dto.getClaveNueva()));
        usuario.setDebeCambiarClave(false);
        repository.save(usuario);
    }

    public ContactoTecnicoDTO contactoTecnico(Long id) {
        Usuario usuario = repository.findById(id)
                .filter(u -> Usuario.ROL_TECNICO.equals(u.getRol()) && Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Técnico no encontrado"));
        return new ContactoTecnicoDTO(usuario.getId(), usuario.getNombre(), usuario.getCorreo(), usuario.getTelefono());
    }

    private Usuario buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado con ID: " + id));
    }

    private String normalizarCorreo(String correo) {
        return correo.trim().toLowerCase();
    }

    private String textoOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private void validarContacto(String correo, String telefono) {
        if (!ContactoValidador.esCorreoValido(correo)) {
            throw new SolicitudInvalidaException(CORREO_INVALIDO);
        }
        if (textoOpcional(telefono) != null && !ContactoValidador.esTelefonoValido(telefono)) {
            throw new SolicitudInvalidaException(TELEFONO_INVALIDO);
        }
    }

    private UsuarioCreadoDTO guardarConClaveTemporal(Usuario usuario, String prefijo) {
        String claveTemporal = generarClaveTemporal(prefijo);
        usuario.setContrasena(passwordEncoder.encode(claveTemporal));
        usuario.setDebeCambiarClave(true);
        Usuario guardado = repository.save(usuario);
        try {
            correoService.enviarClaveTemporal(guardado, claveTemporal);
        } catch (MailException e) {
            LOGGER.warn("No se pudo enviar la contraseña temporal a la cuenta nueva; se deshace la creación", e);
            throw new CorreoNoEnviadoException("No se pudo enviar la contraseña temporal a " + guardado.getCorreo()
                    + ". La cuenta no se creó: revisa la configuración del correo e inténtalo de nuevo.");
        }
        return new UsuarioCreadoDTO(convertirADTO(guardado));
    }

    private String generarClaveTemporal(String prefijo) {
        return prefijo + (100000 + aleatorio.nextInt(900000)) + "!";
    }

    private String capitalizar(String texto) {
        String limpio = texto.trim().toLowerCase();
        return Character.toUpperCase(limpio.charAt(0)) + limpio.substring(1);
    }

    private UsuarioMostrarDTO convertirADTO(Usuario u) {
        UsuarioMostrarDTO dto = new UsuarioMostrarDTO();
        dto.setIdUsuario(u.getId());
        dto.setRut(u.getRut());
        dto.setNombre(u.getNombre());
        dto.setCorreo(u.getCorreo());
        dto.setTelefono(u.getTelefono());
        dto.setRol(u.getRol());
        dto.setIdRol(switch (u.getRol()) {
            case Usuario.ROL_TECNICO -> 1;
            case Usuario.ROL_SUPERVISOR -> 3;
            default -> 4;
        });
        dto.setActivo(u.getActivo());
        dto.setGiro(u.getGiro());
        dto.setContactoNombre(u.getContactoNombre());
        dto.setContactoCargo(u.getContactoCargo());
        return dto;
    }
}
