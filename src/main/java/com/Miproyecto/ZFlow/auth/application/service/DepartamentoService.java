package com.Miproyecto.ZFlow.auth.application.service;

import com.Miproyecto.ZFlow.auth.application.dto.CreateDepartamentoRequest;
import com.Miproyecto.ZFlow.auth.application.dto.DepartamentoResponse;
import com.Miproyecto.ZFlow.auth.application.dto.UpdateDepartamentoRequest;
import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Admin-only service for managing departments. Read operations (list/find)
 * are public to any authenticated user; mutations are admin-only and
 * enforced at the controller via {@code @PreAuthorize}.
 *
 * <p>See: planificacion.md section 6 (Usuarios y departamentos endpoints).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DepartamentoService {

    private final DepartamentoRepository departamentoRepository;
    private final UsuarioRepository usuarioRepository;

    // ---- read -----------------------------------------------------------

    public List<DepartamentoResponse> list() {
        return departamentoRepository.findAll().stream()
            .map(d -> DepartamentoResponse.from(d, usuarioRepository.countByDepartamentoId(d.getId())))
            .toList();
    }

    public DepartamentoResponse findById(String id) {
        Departamento d = getOrThrow(id);
        return DepartamentoResponse.from(d, usuarioRepository.countByDepartamentoId(id));
    }

    // ---- write ----------------------------------------------------------

    public DepartamentoResponse create(CreateDepartamentoRequest req) {
        String nombre = req.getNombre().trim();
        departamentoRepository.findByNombre(nombre).ifPresent(existing -> {
            throw new BusinessRuleException("Department name already in use: " + nombre);
        });
        Departamento d = Departamento.builder()
            .nombre(nombre)
            .descripcion(req.getDescripcion())
            .jefeId(req.getJefeId())
            .activo(true)
            .build();
        Departamento guardado = departamentoRepository.save(d);
        log.info("Created department id={} nombre={}", guardado.getId(), nombre);
        return DepartamentoResponse.from(guardado, 0L);
    }

    public DepartamentoResponse update(String id, UpdateDepartamentoRequest req) {
        Departamento d = getOrThrow(id);
        if (req.getNombre() != null && !req.getNombre().isBlank()) {
            String nuevoNombre = req.getNombre().trim();
            if (!nuevoNombre.equals(d.getNombre())) {
                departamentoRepository.findByNombre(nuevoNombre).ifPresent(other -> {
                    if (!other.getId().equals(id)) {
                        throw new BusinessRuleException("Department name already in use: " + nuevoNombre);
                    }
                });
                d.setNombre(nuevoNombre);
            }
        }
        if (req.getDescripcion() != null) d.setDescripcion(req.getDescripcion());
        if (req.getJefeId() != null) d.setJefeId(req.getJefeId());
        if (req.getActivo() != null) d.setActivo(req.getActivo());
        Departamento guardado = departamentoRepository.save(d);
        log.info("Updated department id={}", id);
        return DepartamentoResponse.from(guardado, usuarioRepository.countByDepartamentoId(id));
    }

    public void delete(String id) {
        Departamento d = getOrThrow(id);
        long count = usuarioRepository.countByDepartamentoId(id);
        if (count > 0) {
            throw new BusinessRuleException(
                "Cannot delete department " + d.getNombre()
                + " because it has " + count + " assigned user(s)");
        }
        departamentoRepository.delete(d);
        log.info("Deleted department id={} nombre={}", id, d.getNombre());
    }

    // ---- helpers --------------------------------------------------------

    private Departamento getOrThrow(String id) {
        return departamentoRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
    }
}
