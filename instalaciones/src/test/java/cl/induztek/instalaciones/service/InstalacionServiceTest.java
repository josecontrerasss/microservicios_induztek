package cl.induztek.instalaciones.service;

import cl.induztek.instalaciones.model.TipoEquipoCrearDTO;
import cl.induztek.instalaciones.exception.AccesoDenegadoException;
import cl.induztek.instalaciones.exception.ConflictoException;
import cl.induztek.instalaciones.exception.RecursoNoEncontradoException;
import cl.induztek.instalaciones.exception.SolicitudInvalidaException;
import cl.induztek.instalaciones.model.Asignacion;
import cl.induztek.instalaciones.model.Equipo;
import cl.induztek.instalaciones.model.EquipoCrearDTO;
import cl.induztek.instalaciones.model.EquipoDTO;
import cl.induztek.instalaciones.model.Instalacion;
import cl.induztek.instalaciones.model.InstalacionCrearDTO;
import cl.induztek.instalaciones.model.InstalacionDTO;
import cl.induztek.instalaciones.model.TipoEquipo;
import cl.induztek.instalaciones.model.Visita;
import cl.induztek.instalaciones.model.VisitaDTO;
import cl.induztek.instalaciones.repository.AsignacionRepository;
import cl.induztek.instalaciones.repository.EquipoRepository;
import cl.induztek.instalaciones.repository.InstalacionRepository;
import cl.induztek.instalaciones.repository.TipoEquipoRepository;
import cl.induztek.instalaciones.repository.VisitaRepository;
import cl.induztek.instalaciones.security.UsuarioToken;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InstalacionServiceTest {

    @Mock
    private InstalacionRepository instalacionRepository;
    @Mock
    private EquipoRepository equipoRepository;
    @Mock
    private VisitaRepository visitaRepository;
    @Mock
    private TipoEquipoRepository tipoEquipoRepository;
    @Mock
    private AsignacionRepository asignacionRepository;
    @InjectMocks
    private InstalacionService service;

    private final UsuarioToken tecnico = new UsuarioToken(2L, "TECNICO");
    private final UsuarioToken cliente = new UsuarioToken(3L, "CLIENTE");
    private final UsuarioToken supervisor = new UsuarioToken(1L, "SUPERVISOR");

    private Instalacion instalacionDeCliente() {
        Instalacion i = new Instalacion();
        i.setId(100L);
        i.setIdCliente(3L);
        i.setCodigo("COD-1");
        i.setNombre("Sala Andes");
        i.setUbicacion("Santiago");
        i.setObservacionesAcceso("");
        i.setUltimaActividad("15 ene. 2026");
        return i;
    }

    private Visita visitaDeInstalacion() {
        Visita v = new Visita();
        v.setId(30L);
        v.setNumeroOt("OT-2026-AAAA1111");
        v.setIdInstalacion(100L);
        v.setFecha("15-01-2026");
        v.setTipoVisita("PRUEBAS_Y_MANT");
        v.setIdTecnico(2L);
        return v;
    }

    private Equipo equipoDeInstalacion() {
        Equipo e = new Equipo();
        e.setId(50L);
        e.setIdInstalacion(100L);
        e.setTag("TAG1");
        e.setIdTipoEquipo(1L);
        e.setMarca("Marca");
        e.setModelo("Modelo");
        e.setNumeroSerie("SN123");
        e.setAnioFabricacion(2020);
        e.setPotenciaKva(10.5);
        e.setTensionPrimariaKv(1.0);
        e.setTensionSecundariaKv(0.4);
        e.setCorrienteNominalA(20.0);
        e.setObservaciones("");
        return e;
    }

    private TipoEquipo tipoEquipo() {
        TipoEquipo t = new TipoEquipo();
        t.setId(1L);
        t.setNombre("Transformador");
        t.setClasificacion("ELECTRICO");
        return t;
    }

    private InstalacionCrearDTO datosInstalacion() {
        InstalacionCrearDTO dto = new InstalacionCrearDTO();
        dto.setIdCliente(3L);
        dto.setCodigo("COD-1");
        dto.setNombre("Sala Andes");
        dto.setUbicacion("Santiago");
        return dto;
    }

    private EquipoCrearDTO datosEquipo() {
        EquipoCrearDTO dto = new EquipoCrearDTO();
        dto.setTag("TAG1");
        dto.setIdTipoEquipo(1L);
        dto.setMarca("Marca");
        dto.setModelo("Modelo");
        dto.setNumeroSerie("SN123");
        return dto;
    }

    @Test
    @DisplayName("Cliente lista las instalaciones de su propia empresa")
    void instalacionesDeClienteOk() {
        when(instalacionRepository.findByIdClienteOrderByNombreAsc(3L)).thenReturn(List.of(instalacionDeCliente()));
        List<InstalacionDTO> lista = service.instalacionesDeCliente(3L, cliente);
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).getCodigo()).isEqualTo("COD-1");
    }

    @Test
    @DisplayName("Supervisor lista las instalaciones de cualquier empresa")
    void instalacionesDeClienteComoSupervisor() {
        when(instalacionRepository.findByIdClienteOrderByNombreAsc(3L)).thenReturn(List.of(instalacionDeCliente()));
        assertThat(service.instalacionesDeCliente(3L, supervisor))
                .extracting(InstalacionDTO::getIdInstalacion)
                .containsExactly(100L);
        verifyNoInteractions(asignacionRepository, visitaRepository);
    }

    @Test
    @DisplayName("Cliente no puede ver instalaciones de otra empresa")
    void instalacionesDeOtroCliente() {
        UsuarioToken otro = new UsuarioToken(99L, "CLIENTE");
        assertThatThrownBy(() -> service.instalacionesDeCliente(3L, otro))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("Solo puedes consultar tu propia información");
    }

    @Test
    @DisplayName("Técnico lista las instalaciones que tiene asignadas")
    void instalacionesDeTecnicoOk() {
        when(instalacionRepository.findAsignadasATecnico(2L)).thenReturn(List.of(instalacionDeCliente()));
        List<InstalacionDTO> lista = service.instalacionesDeTecnico(2L, tecnico);
        assertThat(lista).hasSize(1);
    }

    @Test
    @DisplayName("Técnico no puede ver instalaciones de otro técnico")
    void instalacionesDeOtroTecnico() {
        UsuarioToken otro = new UsuarioToken(99L, "TECNICO");
        assertThatThrownBy(() -> service.instalacionesDeTecnico(2L, otro))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    @DisplayName("Cliente lista las visitas de sus instalaciones")
    void visitasDeClienteOk() {
        when(instalacionRepository.findByIdClienteOrderByNombreAsc(3L)).thenReturn(List.of(instalacionDeCliente()));
        when(visitaRepository.findByIdInstalacionInOrderByIdDesc(List.of(100L))).thenReturn(List.of(visitaDeInstalacion()));
        List<VisitaDTO> lista = service.visitasDeCliente(3L, cliente);
        assertThat(lista).hasSize(1);
    }

    @Test
    @DisplayName("Técnico lista sus visitas asignadas")
    void visitasDeTecnicoOk() {
        when(visitaRepository.findByIdTecnicoOrderByIdDesc(2L)).thenReturn(List.of(visitaDeInstalacion()));
        List<VisitaDTO> lista = service.visitasDeTecnico(2L, tecnico);
        assertThat(lista).hasSize(1);
    }

    @Test
    @DisplayName("Técnico lista los equipos de sus instalaciones")
    void equiposDeTecnicoOk() {
        when(instalacionRepository.findAsignadasATecnico(2L)).thenReturn(List.of(instalacionDeCliente()));
        when(equipoRepository.findByIdInstalacionInOrderByTagAsc(List.of(100L))).thenReturn(List.of(equipoDeInstalacion()));
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        List<EquipoDTO> lista = service.equiposDeTecnico(2L, tecnico);
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).getTipoEquipo()).isEqualTo("Transformador");
    }

    @Test
    @DisplayName("Técnico obtiene una instalación a la que está asignado")
    void obtenerInstalacionVisibleParaTecnico() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        InstalacionDTO dto = service.obtenerInstalacion(100L, tecnico);
        assertThat(dto.getIdInstalacion()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Cliente obtiene una instalación de su propia empresa")
    void obtenerInstalacionVisibleParaCliente() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        InstalacionDTO dto = service.obtenerInstalacion(100L, cliente);
        assertThat(dto.getIdInstalacion()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Supervisor obtiene una instalación de cualquier empresa")
    void obtenerInstalacionVisibleParaSupervisor() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        InstalacionDTO dto = service.obtenerInstalacion(100L, supervisor);
        assertThat(dto.getIdInstalacion()).isEqualTo(100L);
        assertThat(dto.getIdUsuarioCliente()).isEqualTo(3L);
        verifyNoInteractions(asignacionRepository, visitaRepository);
    }

    @Test
    @DisplayName("Obtener instalación inexistente responde no encontrada")
    void obtenerInstalacionInexistente() {
        when(instalacionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtenerInstalacion(999L, tecnico))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Instalación no encontrada");
    }

    @Test
    @DisplayName("Instalación de otro cliente bloquea el acceso")
    void obtenerInstalacionSinAcceso() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        UsuarioToken otro = new UsuarioToken(77L, "CLIENTE");
        assertThatThrownBy(() -> service.obtenerInstalacion(100L, otro))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("No tienes acceso a esta instalación");
    }

    @Test
    @DisplayName("Técnico sin visita asignada no puede ver la instalación")
    void instalacionNoVisibleParaTecnicoNoAsignado() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(false);
        assertThatThrownBy(() -> service.obtenerInstalacion(100L, tecnico))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    @DisplayName("Listar equipos de una instalación propia expone sus equipos")
    void equiposDeInstalacionOk() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        when(equipoRepository.findByIdInstalacionOrderByTagAsc(100L)).thenReturn(List.of(equipoDeInstalacion()));
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        List<EquipoDTO> lista = service.equiposDeInstalacion(100L, tecnico);
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).getTag()).isEqualTo("TAG1");
    }

    @Test
    @DisplayName("Obtener equipo existente de una instalación visible")
    void obtenerEquipoVisible() {
        when(equipoRepository.findById(50L)).thenReturn(Optional.of(equipoDeInstalacion()));
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        EquipoDTO dto = service.obtenerEquipo(50L, tecnico);
        assertThat(dto.getIdEquipo()).isEqualTo(50L);
    }

    @Test
    @DisplayName("Obtener equipo inexistente responde no encontrado")
    void obtenerEquipoInexistente() {
        when(equipoRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtenerEquipo(999L, tecnico))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Equipo no encontrado");
    }

    @Test
    @DisplayName("Obtener visita existente de una instalación visible")
    void obtenerVisitaVisible() {
        when(visitaRepository.findById(30L)).thenReturn(Optional.of(visitaDeInstalacion()));
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        VisitaDTO dto = service.obtenerVisita(30L, tecnico);
        assertThat(dto.getIdVisita()).isEqualTo(30L);
    }

    @Test
    @DisplayName("Obtener visita inexistente responde no encontrada")
    void obtenerVisitaInexistente() {
        when(visitaRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtenerVisita(999L, tecnico))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Visita no encontrada");
    }

    @Test
    @DisplayName("Técnico asignado registra una nueva instalación en terreno")
    void crearInstalacionOk() {
        InstalacionCrearDTO dto = datosInstalacion();
        dto.setCodigo(" cod-1 ");
        dto.setNombre("  Sala Andes  ");
        dto.setUbicacion("  Santiago  ");
        when(asignacionRepository.existsByIdClienteAndIdTecnico(3L, 2L)).thenReturn(true);
        when(instalacionRepository.existsByIdClienteAndCodigo(3L, "COD-1")).thenReturn(false);
        when(instalacionRepository.save(any(Instalacion.class))).thenAnswer(inv -> {
            Instalacion i = inv.getArgument(0);
            i.setId(100L);
            return i;
        });
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(false);
        InstalacionDTO dtoResultado = service.crearInstalacion(dto, tecnico);
        assertThat(dtoResultado.getCodigo()).isEqualTo("COD-1");
        assertThat(dtoResultado.getNombre()).isEqualTo("Sala Andes");
        assertThat(dtoResultado.getObservacionesAcceso()).isEmpty();
        ArgumentCaptor<Visita> captor = ArgumentCaptor.forClass(Visita.class);
        verify(visitaRepository).save(captor.capture());
        assertThat(captor.getValue().getIdInstalacion()).isEqualTo(100L);
        assertThat(captor.getValue().getIdTecnico()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Supervisor registra una instalación sin asignación propia y asegura una visita por técnico asignado")
    void crearInstalacionComoSupervisorConTecnicosAsignados() {
        Asignacion primera = new Asignacion();
        primera.setIdCliente(3L);
        primera.setIdTecnico(2L);
        Asignacion segunda = new Asignacion();
        segunda.setIdCliente(3L);
        segunda.setIdTecnico(4L);
        when(asignacionRepository.findByIdClienteOrderByNombreTecnicoAsc(3L)).thenReturn(List.of(primera, segunda));
        when(instalacionRepository.save(any(Instalacion.class))).thenAnswer(inv -> {
            Instalacion i = inv.getArgument(0);
            i.setId(100L);
            return i;
        });
        InstalacionDTO dto = service.crearInstalacion(datosInstalacion(), supervisor);
        assertThat(dto.getIdInstalacion()).isEqualTo(100L);
        assertThat(dto.getIdUsuarioCliente()).isEqualTo(3L);
        verify(asignacionRepository, never()).existsByIdClienteAndIdTecnico(any(), any());
        ArgumentCaptor<Visita> captor = ArgumentCaptor.forClass(Visita.class);
        verify(visitaRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(visita -> assertThat(visita.getIdInstalacion()).isEqualTo(100L))
                .extracting(Visita::getIdTecnico)
                .containsExactlyInAnyOrder(2L, 4L);
    }

    @Test
    @DisplayName("Supervisor registra una instalación para una empresa sin técnicos asignados")
    void crearInstalacionComoSupervisorSinTecnicosAsignados() {
        when(asignacionRepository.findByIdClienteOrderByNombreTecnicoAsc(3L)).thenReturn(List.of());
        when(instalacionRepository.save(any(Instalacion.class))).thenAnswer(inv -> {
            Instalacion i = inv.getArgument(0);
            i.setId(100L);
            return i;
        });
        assertThat(service.crearInstalacion(datosInstalacion(), supervisor).getIdInstalacion()).isEqualTo(100L);
        verify(asignacionRepository, never()).existsByIdClienteAndIdTecnico(any(), any());
        verifyNoInteractions(visitaRepository);
    }

    @Test
    @DisplayName("Técnico no asignado no puede registrar instalación")
    void crearInstalacionSinAsignacion() {
        when(asignacionRepository.existsByIdClienteAndIdTecnico(3L, 2L)).thenReturn(false);
        assertThatThrownBy(() -> service.crearInstalacion(datosInstalacion(), tecnico))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("El supervisor no te ha asignado a esta empresa");
    }

    @Test
    @DisplayName("Cliente no puede registrar instalaciones")
    void crearInstalacionComoCliente() {
        assertThatThrownBy(() -> service.crearInstalacion(datosInstalacion(), cliente))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("Solo el supervisor o el técnico asignado pueden registrar instalaciones");
        verifyNoInteractions(instalacionRepository, asignacionRepository, visitaRepository);
    }

    @Test
    @DisplayName("Código de instalación con caracteres no permitidos responde solicitud inválida")
    void crearInstalacionConCodigoInvalido() {
        InstalacionCrearDTO dto = datosInstalacion();
        dto.setCodigo(" cod_1 ");
        assertThatThrownBy(() -> service.crearInstalacion(dto, supervisor))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El código solo admite letras, números y guiones (2 a 30)");
        verifyNoInteractions(instalacionRepository);
    }

    @Test
    @DisplayName("Código de instalación repetido en la misma empresa produce conflicto")
    void crearInstalacionConCodigoRepetido() {
        when(asignacionRepository.existsByIdClienteAndIdTecnico(3L, 2L)).thenReturn(true);
        when(instalacionRepository.existsByIdClienteAndCodigo(3L, "COD-1")).thenReturn(true);
        assertThatThrownBy(() -> service.crearInstalacion(datosInstalacion(), tecnico))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("en esta empresa");
        verify(instalacionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Dos empresas distintas pueden usar el mismo código de subestación")
    void crearInstalacionMismoCodigoOtraEmpresaSePermite() {
        InstalacionCrearDTO dto = datosInstalacion();
        dto.setIdCliente(20L);
        dto.setCodigo("SE-01");
        when(instalacionRepository.existsByIdClienteAndCodigo(20L, "SE-01")).thenReturn(false);
        when(asignacionRepository.findByIdClienteOrderByNombreTecnicoAsc(20L)).thenReturn(List.of());
        when(instalacionRepository.save(any(Instalacion.class))).thenAnswer(inv -> {
            Instalacion i = inv.getArgument(0);
            i.setId(200L);
            return i;
        });
        InstalacionDTO resultado = service.crearInstalacion(dto, supervisor);
        assertThat(resultado.getCodigo()).isEqualTo("SE-01");
        assertThat(resultado.getIdUsuarioCliente()).isEqualTo(20L);
        verify(instalacionRepository).save(any(Instalacion.class));
    }

    @Test
    @DisplayName("Observaciones de acceso no nulas se guardan sin espacios extremos")
    void crearInstalacionConObservaciones() {
        InstalacionCrearDTO dto = datosInstalacion();
        dto.setCodigo("cod-2");
        dto.setNombre("Sala 2");
        dto.setUbicacion("Viña");
        dto.setObservacionesAcceso("  timbre  ");
        when(asignacionRepository.existsByIdClienteAndIdTecnico(3L, 2L)).thenReturn(true);
        when(instalacionRepository.existsByIdClienteAndCodigo(3L, "COD-2")).thenReturn(false);
        when(instalacionRepository.save(any(Instalacion.class))).thenAnswer(inv -> {
            Instalacion i = inv.getArgument(0);
            i.setId(200L);
            return i;
        });
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(200L, 2L)).thenReturn(false);
        service.crearInstalacion(dto, tecnico);
        ArgumentCaptor<Instalacion> captor = ArgumentCaptor.forClass(Instalacion.class);
        verify(instalacionRepository).save(captor.capture());
        assertThat(captor.getValue().getObservacionesAcceso()).isEqualTo("timbre");
    }

    @Test
    @DisplayName("Técnico registra un equipo válido en su instalación")
    void crearEquipoOk() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setTag(" TAG1 ");
        dto.setMarca("  Marca  ");
        dto.setModelo("  Modelo  ");
        dto.setNumeroSerie("  SN123  ");
        dto.setAnioFabricacion(2020);
        dto.setPotenciaKva(10.5);
        dto.setTensionPrimariaKv(1.0);
        dto.setTensionSecundariaKv(0.4);
        dto.setCorrienteNominalA(20.0);
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        when(equipoRepository.existsByIdInstalacionAndTag(100L, "TAG1")).thenReturn(false);
        when(equipoRepository.save(any(Equipo.class))).thenAnswer(inv -> {
            Equipo e = inv.getArgument(0);
            e.setId(50L);
            return e;
        });
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        EquipoDTO resultado = service.crearEquipo(100L, dto, tecnico);
        assertThat(resultado.getTag()).isEqualTo("TAG1");
        assertThat(resultado.getNumeroSerie()).isEqualTo("SN123");
        assertThat(resultado.getTipoEquipo()).isEqualTo("Transformador");
        assertThat(resultado.getObservaciones()).isEmpty();
    }

    @Test
    @DisplayName("Supervisor registra un equipo en una instalación de cualquier empresa")
    void crearEquipoComoSupervisor() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setTag(" Transformador T-01 ");
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        when(equipoRepository.save(any(Equipo.class))).thenAnswer(inv -> {
            Equipo e = inv.getArgument(0);
            e.setId(50L);
            return e;
        });
        EquipoDTO resultado = service.crearEquipo(100L, dto, supervisor);
        assertThat(resultado.getIdEquipo()).isEqualTo(50L);
        assertThat(resultado.getIdInstalacion()).isEqualTo(100L);
        assertThat(resultado.getTag()).isEqualTo("Transformador T-01");
        verifyNoInteractions(asignacionRepository, visitaRepository);
    }

    @Test
    @DisplayName("Cliente no puede registrar equipos")
    void crearEquipoComoCliente() {
        assertThatThrownBy(() -> service.crearEquipo(100L, datosEquipo(), cliente))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("Solo el supervisor o el técnico asignado pueden registrar equipos");
    }

    @Test
    @DisplayName("Instalación inexistente al crear equipo responde no encontrada")
    void crearEquipoConInstalacionInexistente() {
        when(instalacionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.crearEquipo(999L, datosEquipo(), supervisor))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Instalación no encontrada");
    }

    @Test
    @DisplayName("Técnico sin acceso a la instalación no puede registrar equipos")
    void crearEquipoSinAccesoAInstalacion() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(false);
        assertThatThrownBy(() -> service.crearEquipo(100L, datosEquipo(), tecnico))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    @DisplayName("Tipo de equipo inexistente responde solicitud inválida")
    void crearEquipoConTipoInexistente() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setIdTipoEquipo(99L);
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        when(tipoEquipoRepository.existsById(99L)).thenReturn(false);
        assertThatThrownBy(() -> service.crearEquipo(100L, dto, tecnico))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El tipo de equipo no existe");
    }

    @Test
    @DisplayName("TAG duplicado en la instalación responde conflicto")
    void crearEquipoConTagDuplicado() {
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        when(equipoRepository.existsByIdInstalacionAndTag(100L, "TAG1")).thenReturn(true);
        assertThatThrownBy(() -> service.crearEquipo(100L, datosEquipo(), tecnico))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    @DisplayName("TAG con caracteres no permitidos responde solicitud inválida")
    void crearEquipoConTagInvalido() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setTag(" TAG_1 ");
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.crearEquipo(100L, dto, supervisor))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El TAG solo admite letras, números, espacios y guiones");
        verifyNoInteractions(equipoRepository);
    }

    @Test
    @DisplayName("Año de fabricación futuro responde solicitud inválida")
    void crearEquipoConAnioFuturo() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setAnioFabricacion(LocalDate.now().getYear() + 1);
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.crearEquipo(100L, dto, supervisor))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El año de fabricación no puede ser futuro");
        verify(equipoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Tensión secundaria mayor que la primaria responde solicitud inválida")
    void crearEquipoConTensionSecundariaMayor() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setTensionPrimariaKv(0.4);
        dto.setTensionSecundariaKv(1.0);
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.crearEquipo(100L, dto, supervisor))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("La tensión secundaria no puede ser mayor que la primaria");
        verify(equipoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Número de serie ya registrado en la misma empresa responde conflicto")
    void crearEquipoConSerieDuplicada() {
        EquipoCrearDTO dto = datosEquipo();
        dto.setNumeroSerie("  sN123  ");
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacionDeCliente()));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        when(equipoRepository.existsByClienteAndNumeroSerieNormalizado(3L, "sN123")).thenReturn(true);
        assertThatThrownBy(() -> service.crearEquipo(100L, dto, supervisor))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un equipo con el número de serie sN123 en esta empresa");
        verify(equipoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Dos empresas distintas pueden tener equipos con la misma serie")
    void crearEquipoMismaSerieOtraEmpresaSePermite() {
        EquipoCrearDTO dto = datosEquipo();
        Instalacion instalacion = instalacionDeCliente();
        instalacion.setIdCliente(20L);
        when(instalacionRepository.findById(100L)).thenReturn(Optional.of(instalacion));
        when(tipoEquipoRepository.existsById(1L)).thenReturn(true);
        when(equipoRepository.existsByClienteAndNumeroSerieNormalizado(20L, "SN123")).thenReturn(false);
        when(equipoRepository.save(any(Equipo.class))).thenAnswer(inv -> {
            Equipo e = inv.getArgument(0);
            e.setId(50L);
            return e;
        });
        when(tipoEquipoRepository.findAll()).thenReturn(List.of(tipoEquipo()));
        EquipoDTO resultado = service.crearEquipo(100L, dto, supervisor);
        assertThat(resultado.getNumeroSerie()).isEqualTo("SN123");
        verify(equipoRepository).save(any(Equipo.class));
    }

    @Test
    @DisplayName("Asegurar visita no crea una nueva si ya existe para el técnico")
    void asegurarVisitaNoDuplica() {
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(true);
        service.asegurarVisita(100L, 2L);
        verify(visitaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Asegurar visita crea una OT cuando no existe para el técnico")
    void asegurarVisitaCreaNueva() {
        when(visitaRepository.existsByIdInstalacionAndIdTecnico(100L, 2L)).thenReturn(false);
        service.asegurarVisita(100L, 2L);
        ArgumentCaptor<Visita> captor = ArgumentCaptor.forClass(Visita.class);
        verify(visitaRepository).save(captor.capture());
        Visita v = captor.getValue();
        assertThat(v.getNumeroOt()).startsWith("OT-");
        assertThat(v.getIdInstalacion()).isEqualTo(100L);
        assertThat(v.getIdTecnico()).isEqualTo(2L);
        assertThat(v.getTipoVisita()).isEqualTo("PRUEBAS_Y_MANT");
    }

    @Test
    @DisplayName("Catálogo de tipos de equipo responde con los tipos ordenados")
    void listarTiposEquipo() {
        when(tipoEquipoRepository.findAllByOrderByNombreAsc()).thenReturn(List.of(tipoEquipo()));
        List<TipoEquipo> lista = service.tiposEquipo();
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).getNombre()).isEqualTo("Transformador");
    }

    @Test
    @DisplayName("Técnico no puede listar visitas de otro técnico")
    void visitasDeOtroTecnico() {
        UsuarioToken otro = new UsuarioToken(99L, "TECNICO");
        assertThatThrownBy(() -> service.visitasDeTecnico(2L, otro))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    @DisplayName("Cliente no puede listar visitas de otro cliente")
    void visitasDeOtroCliente() {
        UsuarioToken otro = new UsuarioToken(77L, "CLIENTE");
        assertThatThrownBy(() -> service.visitasDeCliente(3L, otro))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    @DisplayName("Técnico no puede listar equipos de otro técnico")
    void equiposDeOtroTecnico() {
        UsuarioToken otro = new UsuarioToken(77L, "TECNICO");
        assertThatThrownBy(() -> service.equiposDeTecnico(2L, otro))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    private TipoEquipoCrearDTO tipoNuevo(String nombre) {
        TipoEquipoCrearDTO dto = new TipoEquipoCrearDTO();
        dto.setNombre(nombre);
        return dto;
    }

    @Test
    @DisplayName("El técnico crea un tipo de equipo nuevo con clasificación OTRO y espacios normalizados")
    void crearTipoEquipoNuevo() {
        when(tipoEquipoRepository.findFirstByNombreIgnoreCase("Reconectador trifásico")).thenReturn(Optional.empty());
        when(tipoEquipoRepository.save(any(TipoEquipo.class))).thenAnswer(inv -> {
            TipoEquipo t = inv.getArgument(0);
            t.setId(9L);
            return t;
        });
        TipoEquipo resultado = service.crearTipoEquipo(tipoNuevo("  Reconectador   trifásico "), tecnico);
        assertThat(resultado.getId()).isEqualTo(9L);
        assertThat(resultado.getNombre()).isEqualTo("Reconectador trifásico");
        assertThat(resultado.getClasificacion()).isEqualTo("OTRO");
    }

    @Test
    @DisplayName("Si el tipo ya existe con otro uso de mayúsculas se devuelve el mismo sin crear otro")
    void crearTipoEquipoExistenteDevuelveElMismo() {
        when(tipoEquipoRepository.findFirstByNombreIgnoreCase("transformador")).thenReturn(Optional.of(tipoEquipo()));
        TipoEquipo resultado = service.crearTipoEquipo(tipoNuevo("transformador"), supervisor);
        assertThat(resultado.getNombre()).isEqualTo("Transformador");
        verify(tipoEquipoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un nombre de tipo inválido responde solicitud inválida")
    void crearTipoEquipoNombreInvalido() {
        assertThatThrownBy(() -> service.crearTipoEquipo(tipoNuevo("x"), tecnico))
                .isInstanceOf(SolicitudInvalidaException.class);
        assertThatThrownBy(() -> service.crearTipoEquipo(tipoNuevo(null), tecnico))
                .isInstanceOf(SolicitudInvalidaException.class);
        verify(tipoEquipoRepository, never()).save(any());
    }

    @Test
    @DisplayName("El cliente no puede crear tipos de equipo")
    void crearTipoEquipoClienteNoPuede() {
        assertThatThrownBy(() -> service.crearTipoEquipo(tipoNuevo("Reconectador"), cliente))
                .isInstanceOf(AccesoDenegadoException.class);
    }
}
