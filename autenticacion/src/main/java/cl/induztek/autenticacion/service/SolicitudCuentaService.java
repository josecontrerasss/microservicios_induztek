package cl.induztek.autenticacion.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.induztek.autenticacion.exception.ConflictoException;
import cl.induztek.autenticacion.exception.DemasiadasSolicitudesException;
import cl.induztek.autenticacion.exception.RecursoNoEncontradoException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuenta;
import cl.induztek.autenticacion.model.SolicitudCuentaCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.repository.SolicitudCuentaRepository;

@Service
public class SolicitudCuentaService {
    public static final int MAXIMO_POR_HORA = 3;
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final SolicitudCuentaRepository repository;
    private final UsuarioService usuarioService;
    private final CorreoService correoService;

    public SolicitudCuentaService(SolicitudCuentaRepository repository, UsuarioService usuarioService,
            CorreoService correoService) {
        this.repository = repository;
        this.usuarioService = usuarioService;
        this.correoService = correoService;
    }

    @Transactional
    public SolicitudCuentaDTO crear(SolicitudCuentaCrearDTO dto, String ipOrigen) {
        if (repository.countByIpOrigenAndFechaSolicitudAfter(ipOrigen, LocalDateTime.now().minusHours(1)) >= MAXIMO_POR_HORA) {
            throw new DemasiadasSolicitudesException("Ya se enviaron varias solicitudes desde esta conexión. Intenta de nuevo en una hora.");
        }
        String motivo = dto.getMotivo().trim();
        if (motivo.length() < 10 || motivo.codePoints().noneMatch(Character::isLetter)) {
            throw new SolicitudInvalidaException("Cuéntanos el motivo de la solicitud en al menos 10 caracteres");
        }
        usuarioService.validarDatosEmpresa(comoCliente(dto));

        String rut = RutValidador.formatear(dto.getRut());
        String correo = dto.getCorreo().trim().toLowerCase();
        if (repository.existsByRutAndEstado(rut, SolicitudCuenta.ESTADO_PENDIENTE)
                || repository.existsByCorreoAndEstado(correo, SolicitudCuenta.ESTADO_PENDIENTE)) {
            throw new ConflictoException("Ya hay una solicitud pendiente con ese RUT o correo. Te avisaremos por correo cuando se revise.");
        }

        SolicitudCuenta solicitud = new SolicitudCuenta();
        solicitud.setRut(rut);
        solicitud.setRazonSocial(dto.getRazonSocial().trim());
        solicitud.setGiro(textoOpcional(dto.getGiro()));
        solicitud.setContactoNombre(dto.getContactoNombre().trim());
        solicitud.setContactoCargo(textoOpcional(dto.getContactoCargo()));
        solicitud.setTelefono(dto.getTelefono().trim());
        solicitud.setCorreo(correo);
        solicitud.setMotivo(motivo);
        solicitud.setEstado(SolicitudCuenta.ESTADO_PENDIENTE);
        solicitud.setIpOrigen(ipOrigen);
        solicitud.setFechaSolicitud(LocalDateTime.now());
        return convertir(repository.save(solicitud));
    }

    public List<SolicitudCuentaDTO> listarPendientes() {
        return repository.findByEstadoOrderByFechaSolicitudAsc(SolicitudCuenta.ESTADO_PENDIENTE).stream()
                .map(this::convertir)
                .toList();
    }

    @Transactional
    public SolicitudCuentaDTO rechazar(Long id, String motivo) {
        SolicitudCuenta solicitud = buscarPendiente(id);
        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (motivoLimpio.length() < 5) {
            throw new SolicitudInvalidaException("El motivo del rechazo debe tener al menos 5 caracteres");
        }
        solicitud.setEstado(SolicitudCuenta.ESTADO_RECHAZADA);
        solicitud.setMotivoRechazo(motivoLimpio);
        solicitud.setFechaRevision(LocalDateTime.now());
        SolicitudCuenta guardada = repository.save(solicitud);
        correoService.enviarRechazoSolicitud(guardada);
        return convertir(guardada);
    }

    @Transactional
    public UsuarioCreadoDTO aprobar(ClienteCrearDTO dto) {
        SolicitudCuenta solicitud = buscarPendiente(dto.getIdSolicitud());
        UsuarioCreadoDTO creado = usuarioService.crearCliente(dto);
        solicitud.setEstado(SolicitudCuenta.ESTADO_APROBADA);
        solicitud.setIdClienteCreado(creado.getUsuario().getIdUsuario());
        solicitud.setFechaRevision(LocalDateTime.now());
        repository.save(solicitud);
        return creado;
    }

    private SolicitudCuenta buscarPendiente(Long id) {
        return repository.findByIdAndEstado(id, SolicitudCuenta.ESTADO_PENDIENTE)
                .orElseThrow(() -> new RecursoNoEncontradoException("La solicitud no existe o ya fue revisada"));
    }

    private ClienteCrearDTO comoCliente(SolicitudCuentaCrearDTO dto) {
        ClienteCrearDTO cliente = new ClienteCrearDTO();
        cliente.setRut(dto.getRut());
        cliente.setRazonSocial(dto.getRazonSocial());
        cliente.setGiro(dto.getGiro());
        cliente.setContactoNombre(dto.getContactoNombre());
        cliente.setContactoCargo(dto.getContactoCargo());
        cliente.setTelefono(dto.getTelefono());
        cliente.setCorreo(dto.getCorreo());
        return cliente;
    }

    private String textoOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private SolicitudCuentaDTO convertir(SolicitudCuenta s) {
        return new SolicitudCuentaDTO(s.getId(), s.getRut(), s.getRazonSocial(), s.getGiro(), s.getContactoNombre(),
                s.getContactoCargo(), s.getTelefono(), s.getCorreo(), s.getMotivo(), s.getEstado(),
                s.getFechaSolicitud().format(FORMATO_FECHA));
    }
}
