package com.Miproyecto.ZFlow.workflow.domain.repository;

import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Repository for {@link Tramite}.
 *
 * <p>See: especificacion_bpm.md section 11.4.
 */
public interface TramiteRepository extends MongoRepository<Tramite, String> {

    /** Client's tramite list (paginated in the controller). */
    Page<Tramite> findByClienteId(String clienteId, Pageable pageable);

    /** All tramites running under a given policy (for analytics / impact analysis). */
    List<Tramite> findByPoliticaId(String politicaId);

    /** Filter by state (admin monitoring dashboard). */
    List<Tramite> findByEstado(EstadoTramite estado);

    /** For dashboards: tramites in any of several states (e.g. active + paused). */
    List<Tramite> findByEstadoIn(List<EstadoTramite> estados);

    /** Count for metrics. */
    long countByEstado(EstadoTramite estado);

    /**
     * RN-06 enforcement: how many tramites are still open for a given policy.
     * "Open" = any of PENDIENTE / EN_PROCESO / PAUSADO. Used by
     * {@code PoliticaService.update} to block modifications on active policies.
     */
    long countByPoliticaIdAndEstadoIn(String politicaId, List<EstadoTramite> estados);
}
