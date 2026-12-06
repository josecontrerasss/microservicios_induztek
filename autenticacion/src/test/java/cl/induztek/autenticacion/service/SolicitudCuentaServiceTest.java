package cl.induztek.autenticacion.service;

import cl.induztek.autenticacion.exception.ConflictoException;
import cl.induztek.autenticacion.exception.DemasiadasSolicitudesException;
import cl.induztek.autenticacion.exception.RecursoNoEncontradoException;
import cl.induztek.autenticacion.exception.SolicitudInvalidaException;
import cl.induztek.autenticacion.model.ClienteCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuenta;
import cl.induztek.autenticacion.model.SolicitudCuentaCrearDTO;
import cl.induztek.autenticacion.model.SolicitudCuentaDTO;
import cl.induztek.autenticacion.model.UsuarioCreadoDTO;
import cl.induztek.autenticacion.model.UsuarioMostrarDTO;
import cl.induztek.autenticacion.repository.SolicitudCuentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SolicitudCuentaServiceTest {

    private static final String IP = "190.20.30.40";

    @Mock
    private SolicitudCuentaRepository repository;

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private CorreoService correoService;

    private SolicitudCuentaService service;

    @BeforeEach
    void setUp() {
        service = new SolicitudCuentaService(repository, usuarioService, correoService);
    }

    @Test
    @DisplayName("Una solicitud válida queda pendiente con el RUT formateado, el correo en minúsculas y la IP de origen")
    void crearSolicitudValida() {
        when(repository.save(any(SolicitudCuenta.class))).thenAnswer(invocacion -> {
            SolicitudCuenta guardada = invocacion.getArgument(0);
            guardada.setId(5L);
            return guardada;
        });

        SolicitudCuentaDTO respuesta = service.crear(dto("  Necesitamos mantención de 2 transformadores  "), IP);

        ArgumentCaptor<SolicitudCuenta> captor = ArgumentCaptor.forClass(SolicitudCuenta.class);
        verify(repository).save(captor.capture());
        SolicitudCuenta guardada = captor.getValue();
        assertThat(guardada.getRut()).isEqualTo("76.543.210-3");
        assertThat(guardada.getCorreo()).isEqualTo("contacto@electricanorte.cl");
        assertThat(guardada.getMotivo()).isEqualTo("Necesitamos mantención de 2 transformadores");
        assertThat(guardada.getGiro()).isNull();
        assertThat(guardada.getEstado()).isEqualTo("PENDIENTE");
        assertThat(guardada.getIpOrigen()).isEqualTo(IP);
        assertThat(respuesta.idSolicitud()).isEqualTo(5L);
        assertThat(respuesta.razonSocial()).isEqualTo("Eléctrica Norte SpA");
        assertThat(respuesta.fechaSolicitud()).matches("\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2}");
        verify(usuarioService).validarDatosEmpresa(any(ClienteCrearDTO.class));
    }

    @Test
    @DisplayName("Con 3 solicitudes en la última hora desde la misma IP responde demasiadas solicitudes y no guarda")
    void crearConDemasiadasSolicitudes() {
        when(repository.countByIpOrigenAndFechaSolicitudAfter(eq(IP), any(LocalDateTime.class))).thenReturn(3L);

        assertThatThrownBy(() -> service.crear(dto("Necesitamos mantención de transformadores"), IP))
                .isInstanceOf(DemasiadasSolicitudesException.class)
                .hasMessage("Ya se enviaron varias solicitudes desde esta conexión. Intenta de nuevo en una hora.");
        verify(repository, never()).save(any());
        verifyNoInteractions(usuarioService);
    }

    @Test
    @DisplayName("Un motivo sin letras se rechaza aunque tenga 10 caracteres")
    void crearConMotivoSinLetras() {
        assertThatThrownBy(() -> service.crear(dto("1234567890"), IP))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("Cuéntanos el motivo de la solicitud en al menos 10 caracteres");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Si los datos de la empresa son inválidos o ya tienen cuenta, el error se propaga y no se guarda")
    void crearConDatosDeEmpresaInvalidos() {
        doThrow(new ConflictoException("El RUT o el correo ya están registrados"))
                .when(usuarioService).validarDatosEmpresa(any(ClienteCrearDTO.class));

        assertThatThrownBy(() -> service.crear(dto("Necesitamos mantención de transformadores"), IP))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El RUT o el correo ya están registrados");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Si ya hay una solicitud pendiente con el mismo correo responde conflicto")
    void crearConSolicitudPendienteDuplicada() {
        when(repository.existsByCorreoAndEstado("contacto@electricanorte.cl", "PENDIENTE")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(dto("Necesitamos mantención de transformadores"), IP))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya hay una solicitud pendiente con ese RUT o correo. Te avisaremos por correo cuando se revise.");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Listar pendientes devuelve las solicitudes ordenadas que entrega el repositorio")
    void listarPendientes() {
        when(repository.findByEstadoOrderByFechaSolicitudAsc("PENDIENTE")).thenReturn(List.of(solicitud(1L), solicitud(2L)));

        List<SolicitudCuentaDTO> pendientes = service.listarPendientes();

        assertThat(pendientes).extracting(SolicitudCuentaDTO::idSolicitud).containsExactly(1L, 2L);
        assertThat(pendientes.get(0).motivo()).isEqualTo("Mantención de transformadores");
    }

    @Test
    @DisplayName("Rechazar una solicitud pendiente guarda el motivo, la marca rechazada y avisa por correo")
    void rechazarSolicitud() {
        SolicitudCuenta pendiente = solicitud(7L);
        when(repository.findByIdAndEstado(7L, "PENDIENTE")).thenReturn(Optional.of(pendiente));
        when(repository.save(pendiente)).thenReturn(pendiente);

        SolicitudCuentaDTO respuesta = service.rechazar(7L, "  El RUT no coincide con la razón social  ");

        assertThat(respuesta.estado()).isEqualTo("RECHAZADA");
        assertThat(pendiente.getMotivoRechazo()).isEqualTo("El RUT no coincide con la razón social");
        assertThat(pendiente.getFechaRevision()).isNotNull();
        verify(correoService).enviarRechazoSolicitud(pendiente);
    }

    @Test
    @DisplayName("Rechazar con un motivo de menos de 5 caracteres responde solicitud inválida")
    void rechazarConMotivoCorto() {
        when(repository.findByIdAndEstado(7L, "PENDIENTE")).thenReturn(Optional.of(solicitud(7L)));

        assertThatThrownBy(() -> service.rechazar(7L, " no "))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El motivo del rechazo debe tener al menos 5 caracteres");
        verify(repository, never()).save(any());
        verifyNoInteractions(correoService);
    }

    @Test
    @DisplayName("Rechazar una solicitud que no está pendiente responde no encontrada")
    void rechazarSolicitudYaRevisada() {
        when(repository.findByIdAndEstado(9L, "PENDIENTE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rechazar(9L, "Datos incompletos"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("La solicitud no existe o ya fue revisada");
    }

    @Test
    @DisplayName("Aprobar crea la empresa y deja la solicitud aprobada con el id del cliente creado")
    void aprobarSolicitud() {
        SolicitudCuenta pendiente = solicitud(7L);
        ClienteCrearDTO cliente = new ClienteCrearDTO();
        cliente.setIdSolicitud(7L);
        UsuarioMostrarDTO usuario = new UsuarioMostrarDTO();
        usuario.setIdUsuario(40L);
        UsuarioCreadoDTO creado = new UsuarioCreadoDTO(usuario);
        when(repository.findByIdAndEstado(7L, "PENDIENTE")).thenReturn(Optional.of(pendiente));
        when(usuarioService.crearCliente(cliente)).thenReturn(creado);

        UsuarioCreadoDTO respuesta = service.aprobar(cliente);

        assertThat(respuesta).isSameAs(creado);
        assertThat(pendiente.getEstado()).isEqualTo("APROBADA");
        assertThat(pendiente.getIdClienteCreado()).isEqualTo(40L);
        assertThat(pendiente.getFechaRevision()).isNotNull();
        verify(repository).save(pendiente);
    }

    @Test
    @DisplayName("Aprobar una solicitud ya revisada no crea la empresa")
    void aprobarSolicitudYaRevisada() {
        ClienteCrearDTO cliente = new ClienteCrearDTO();
        cliente.setIdSolicitud(9L);
        when(repository.findByIdAndEstado(9L, "PENDIENTE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.aprobar(cliente))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(usuarioService, never()).crearCliente(any());
    }

    private SolicitudCuentaCrearDTO dto(String motivo) {
        SolicitudCuentaCrearDTO dto = new SolicitudCuentaCrearDTO();
        dto.setRut("76543210-3");
        dto.setRazonSocial(" Eléctrica Norte SpA ");
        dto.setGiro("  ");
        dto.setContactoNombre(" Ana Rojas ");
        dto.setTelefono("912345678");
        dto.setCorreo(" Contacto@ElectricaNorte.cl ");
        dto.setMotivo(motivo);
        return dto;
    }

    private SolicitudCuenta solicitud(Long id) {
        SolicitudCuenta s = new SolicitudCuenta();
        s.setId(id);
        s.setRut("76.543.210-3");
        s.setRazonSocial("Eléctrica Norte SpA");
        s.setContactoNombre("Ana Rojas");
        s.setTelefono("912345678");
        s.setCorreo("contacto@electricanorte.cl");
        s.setMotivo("Mantención de transformadores");
        s.setEstado("PENDIENTE");
        s.setIpOrigen(IP);
        s.setFechaSolicitud(LocalDateTime.of(2026, 12, 6, 10, 30));
        return s;
    }
}
