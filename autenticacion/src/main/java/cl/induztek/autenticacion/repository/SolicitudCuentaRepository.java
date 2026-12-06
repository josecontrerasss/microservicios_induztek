package cl.induztek.autenticacion.repository;

import cl.induztek.autenticacion.model.SolicitudCuenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SolicitudCuentaRepository extends JpaRepository<SolicitudCuenta, Long> {

    boolean existsByRutAndEstado(String rut, String estado);

    boolean existsByCorreoAndEstado(String correo, String estado);

    long countByIpOrigenAndFechaSolicitudAfter(String ipOrigen, LocalDateTime desde);

    List<SolicitudCuenta> findByEstadoOrderByFechaSolicitudAsc(String estado);

    Optional<SolicitudCuenta> findByIdAndEstado(Long id, String estado);
}
