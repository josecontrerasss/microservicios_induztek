package cl.induztek.instalaciones.repository;

import cl.induztek.instalaciones.model.Equipo;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipoRepository extends JpaRepository<Equipo, Long> {

    List<Equipo> findByIdInstalacionOrderByTagAsc(Long idInstalacion);

    boolean existsByIdInstalacionAndTag(Long idInstalacion, String tag);

    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM Equipo e, Instalacion i WHERE e.idInstalacion = i.id AND i.idCliente = :idCliente AND LOWER(TRIM(e.numeroSerie)) = LOWER(:serie)")
    boolean existsByClienteAndNumeroSerieNormalizado(@Param("idCliente") Long idCliente, @Param("serie") String serie);

    List<Equipo> findByIdInstalacionInOrderByTagAsc(Collection<Long> idsInstalacion);
}
