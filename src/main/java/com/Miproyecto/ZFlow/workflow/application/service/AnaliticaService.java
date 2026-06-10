package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.workflow.application.dto.TramiteResponse;
import com.Miproyecto.ZFlow.workflow.domain.model.*;
import com.Miproyecto.ZFlow.workflow.domain.repository.PoliticaRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnaliticaService {

    private final TramiteRepository tramiteRepository;
    private final PoliticaRepository politicaRepository;
    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final TramiteService tramiteService;
    private final IaServiceClient iaServiceClient;

    // ── Admin Dashboard DTOs ──────────────────────────────────────────────────

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AdminMetricasResponse {
        private long tramitesActivos;
        private long politicasActivas;
        private long funcionarios;
        private long tramitesCompletadosHoy;
        private List<TramiteResponse> ultimosTramites;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PolicyMetric {
        private String politicaNombre;
        private long cantidad;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DateMetric {
        private String fecha;
        private double valor;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AdminGraficasResponse {
        private List<PolicyMetric> tramitesPorPolitica;
        private List<DateMetric> tiemposAtencionPromedio;
    }

    // ── Jefe Dashboard DTOs ───────────────────────────────────────────────────

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FuncionarioMetric {
        private String nombre;
        private long tareasPendientes;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class JefeMetricasResponse {
        private long tareasPendientes;
        private long tareasEnRiesgo;
        private long tareasCompletadasHoy;
        private List<FuncionarioMetric> cargaTrabajoFuncionario;
        private List<TramiteResponse> tramitesPausados;
    }

    // ── Funcionario Dashboard DTOs ────────────────────────────────────────────

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FuncionarioMetricasResponse {
        private long tareasPendientes;
        private long tareasCompletadasHoy;
        private long tareasCompletadasSemana;
        private double tiempoResolucionPromedio;
        private long cargaTrabajoDepartamento;
        private List<TramiteResponse> tareasPrioritarias;
    }

    // ── Bottlenecks DTOs ──────────────────────────────────────────────────────

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CuelloBotellaResponse {
        private String politicaNombre;
        private int totalTramitesAnalizados;
        private List<String> sugerencias;
    }

    // ── Implementation — Admin Dashboard ──────────────────────────────────────

    public AdminMetricasResponse getAdminMetricas() {
        long activos = tramiteRepository.countByEstado(EstadoTramite.EN_PROCESO);
        long politicas = politicaRepository.findAll().stream()
                .filter(p -> p.getEstado() == EstadoPolitica.ACTIVA)
                .count();
        long funcs = usuarioRepository.findByRol(Rol.FUNCIONARIO).size();

        Instant startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();
        long completadosHoy = tramiteRepository.findAll().stream()
                .filter(t -> t.getEstado() == EstadoTramite.COMPLETADO)
                .filter(t -> t.getUpdatedAt() != null && t.getUpdatedAt().isAfter(startOfToday))
                .count();

        // Get last 10 unique tramites sorted by createdAt desc
        List<TramiteResponse> ultimos = tramiteRepository.findAll().stream()
                .sorted(Comparator.comparing(Tramite::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .flatMap(t -> {
                    // Mapped using tramiteService flat mapping
                    try {
                        return tramiteService.getById(t.getId()) != null ? List.of(tramiteService.getById(t.getId())).stream() : List.<TramiteResponse>of().stream();
                    } catch (Exception e) {
                        return List.<TramiteResponse>of().stream();
                    }
                })
                .toList();

        return AdminMetricasResponse.builder()
                .tramitesActivos(activos)
                .politicasActivas(politicas)
                .funcionarios(funcs)
                .tramitesCompletadosHoy(completadosHoy)
                .ultimosTramites(ultimos)
                .build();
    }

    public AdminGraficasResponse getAdminGraficas() {
        Instant sevenDaysAgo = Instant.now().minus(7, ChronoUnit.DAYS);

        // Group tramites created in the last 7 days by policy name
        Map<String, Long> policyCounts = tramiteRepository.findAll().stream()
                .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().isAfter(sevenDaysAgo))
                .collect(Collectors.groupingBy(t -> {
                    Politica p = politicaRepository.findById(t.getPoliticaId()).orElse(null);
                    return p != null ? p.getNombre() : "Política eliminada";
                }, Collectors.counting()));

        List<PolicyMetric> policyMetrics = policyCounts.entrySet().stream()
                .map(e -> new PolicyMetric(e.getKey(), e.getValue()))
                .toList();

        // Calculate average resolution time for steps completed in the last 7 days
        List<DateMetric> timeMetrics = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            Instant start = date.atStartOfDay(ZoneId.systemDefault()).toInstant();
            Instant end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

            double avgHours = tramiteRepository.findAll().stream()
                    .flatMap(t -> t.getHistorial().stream())
                    .filter(h -> h.getFin() != null && h.getFin().isAfter(start) && h.getFin().isBefore(end))
                    .mapToLong(h -> Duration.between(h.getInicio(), h.getFin()).toHours())
                    .average()
                    .orElse(0.0);

            // Round to 1 decimal
            avgHours = Math.round(avgHours * 10.0) / 10.0;
            timeMetrics.add(new DateMetric(date.toString(), avgHours));
        }

        return AdminGraficasResponse.builder()
                .tramitesPorPolitica(policyMetrics)
                .tiemposAtencionPromedio(timeMetrics)
                .build();
    }

    // ── Implementation — Jefe Dashboard ───────────────────────────────────────

    public JefeMetricasResponse getJefeMetricas(String jefeId) {
        Usuario jefe = usuarioRepository.findById(jefeId)
                .orElseThrow(() -> new ResourceNotFoundException("Jefe no encontrado"));
        String deptId = jefe.getDepartamentoId();
        if (deptId == null) {
            throw new BusinessRuleException("El jefe no pertenece a ningún departamento.");
        }

        Departamento dept = departamentoRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Departamento no encontrado"));

        long pendientes = tramiteRepository.findAll().stream()
                .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                .filter(t -> t.getHistorial().stream().anyMatch(h -> h.getFin() == null && deptId.equals(h.getDepartamentoId())))
                .count();

        Instant riskThreshold = Instant.now().minus(18, ChronoUnit.HOURS);
        long enRiesgo = tramiteRepository.findAll().stream()
                .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() == null && deptId.equals(h.getDepartamentoId()))
                .filter(h -> h.getInicio().isBefore(riskThreshold))
                .count();

        Instant startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();
        long completadosHoy = tramiteRepository.findAll().stream()
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() != null && deptId.equals(h.getDepartamentoId()))
                .filter(h -> h.getFin().isAfter(startOfToday))
                .count();

        // Calculate workload per funcionario in this department
        List<Usuario> funcionarios = usuarioRepository.findByRol(Rol.FUNCIONARIO).stream()
                .filter(u -> deptId.equals(u.getDepartamentoId()))
                .toList();

        List<FuncionarioMetric> carga = funcionarios.stream()
                .map(f -> {
                    long count = tramiteRepository.findAll().stream()
                            .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                            .flatMap(t -> t.getHistorial().stream())
                            .filter(h -> h.getFin() == null && f.getId().equals(h.getFuncionarioId()))
                            .count();
                    return new FuncionarioMetric(f.getNombre(), count);
                })
                .toList();

        // Paused tramites (active steps belonging to this department)
        List<TramiteResponse> pausados = tramiteRepository.findAll().stream()
                .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                .filter(t -> t.getHistorial().stream().anyMatch(h -> h.getFin() == null && deptId.equals(h.getDepartamentoId())))
                .flatMap(t -> {
                    try {
                        return tramiteService.listForUser(jefeId, false, false).stream()
                                .filter(tr -> tr.getId().equals(t.getId()));
                    } catch (Exception e) {
                        return List.<TramiteResponse>of().stream();
                    }
                })
                .toList();

        return JefeMetricasResponse.builder()
                .tareasPendientes(pendientes)
                .tareasEnRiesgo(enRiesgo)
                .tareasCompletadasHoy(completadosHoy)
                .cargaTrabajoFuncionario(carga)
                .tramitesPausados(pausados)
                .build();
    }

    // ── Implementation — Funcionario Dashboard ────────────────────────────────

    public FuncionarioMetricasResponse getFuncionarioMetricas(String funcionarioId) {
        Usuario func = usuarioRepository.findById(funcionarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Funcionario no encontrado"));
        String deptId = func.getDepartamentoId();

        // 1. Tareas pendientes del funcionario
        long pendientes = tramiteRepository.findAll().stream()
                .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                .filter(t -> t.getHistorial().stream().anyMatch(h -> h.getFin() == null && funcionarioId.equals(h.getFuncionarioId())))
                .count();

        // 2. Tareas completadas hoy por el funcionario
        Instant startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();
        long completadasHoy = tramiteRepository.findAll().stream()
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() != null && funcionarioId.equals(h.getFuncionarioId()))
                .filter(h -> h.getFin().isAfter(startOfToday))
                .count();

        // 3. Tareas completadas esta semana por el funcionario (últimos 7 días)
        Instant startOfWeek = Instant.now().minus(7, ChronoUnit.DAYS);
        long completadasSemana = tramiteRepository.findAll().stream()
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() != null && funcionarioId.equals(h.getFuncionarioId()))
                .filter(h -> h.getFin().isAfter(startOfWeek))
                .count();

        // 4. Tiempo promedio de resolución del funcionario (en horas)
        double avgHours = tramiteRepository.findAll().stream()
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() != null && funcionarioId.equals(h.getFuncionarioId()))
                .mapToLong(h -> Duration.between(h.getInicio(), h.getFin()).toHours())
                .average()
                .orElse(0.0);
        // Redondear a 1 decimal
        avgHours = Math.round(avgHours * 10.0) / 10.0;

        // 5. Carga de trabajo de su departamento
        long cargaDept = 0;
        if (deptId != null) {
            cargaDept = tramiteRepository.findAll().stream()
                    .filter(t -> t.getEstado() == EstadoTramite.EN_PROCESO)
                    .filter(t -> t.getHistorial().stream().anyMatch(h -> h.getFin() == null && deptId.equals(h.getDepartamentoId())))
                    .count();
        }

        // 6. Tareas prioritarias del funcionario (limitado a 5, ordenadas por prioridad score desc)
        List<TramiteResponse> prioritarias = new ArrayList<>();
        try {
            prioritarias = tramiteService.listForUser(funcionarioId, false, false).stream()
                    .filter(tr -> tr.getEstado() == EstadoTramite.EN_PROCESO)
                    .sorted((a, b) -> Double.compare(b.getPrioridadScore(), a.getPrioridadScore()))
                    .limit(5)
                    .toList();
        } catch (Exception e) {
            log.error("Error al obtener tareas prioritarias del funcionario", e);
        }

        return FuncionarioMetricasResponse.builder()
                .tareasPendientes(pendientes)
                .tareasCompletadasHoy(completadasHoy)
                .tareasCompletadasSemana(completadasSemana)
                .tiempoResolucionPromedio(avgHours)
                .cargaTrabajoDepartamento(cargaDept)
                .tareasPrioritarias(prioritarias)
                .build();
    }

    // ── Implementation — Bottleneck Detection ──────────────────────────────────

    public CuelloBotellaResponse getCuellosBotella(String politicaId) {
        Politica p = politicaRepository.findById(politicaId)
                .orElseThrow(() -> new ResourceNotFoundException("Política no encontrada"));

        List<Tramite> tramites = tramiteRepository.findByPoliticaId(politicaId);
        List<String> sugerencias = new ArrayList<>();

        if (tramites.isEmpty()) {
            sugerencias.add("No se registran trámites para esta política. Se requieren ejecuciones para analizar cuellos de botella.");
            return CuelloBotellaResponse.builder()
                    .politicaNombre(p.getNombre())
                    .totalTramitesAnalizados(0)
                    .sugerencias(sugerencias)
                    .build();
        }

        // Calculate average time per activity
        Map<String, List<Long>> activityTimes = new HashMap<>();
        for (Tramite t : tramites) {
            for (HistorialPaso h : t.getHistorial()) {
                if (h.getFin() != null) {
                    long hours = Duration.between(h.getInicio(), h.getFin()).toHours();
                    activityTimes.computeIfAbsent(h.getActividadId(), k -> new ArrayList<>()).add(hours);
                }
            }
        }

        Map<String, Double> tiemposPromedio = new HashMap<>();
        for (var entry : activityTimes.entrySet()) {
            double avgHours = entry.getValue().stream().mapToLong(Long::longValue).average().orElse(0.0);
            avgHours = Math.round(avgHours * 10.0) / 10.0;
            tiemposPromedio.put(entry.getKey(), avgHours);
        }

        // Find completed counts per funcionario
        Map<String, Long> completedCountsRaw = tramites.stream()
                .flatMap(t -> t.getHistorial().stream())
                .filter(h -> h.getFin() != null && h.getFuncionarioId() != null)
                .collect(Collectors.groupingBy(HistorialPaso::getFuncionarioId, Collectors.counting()));

        Map<String, Long> cargaFuncionarios = new HashMap<>();
        for (var entry : completedCountsRaw.entrySet()) {
            String funcId = entry.getKey();
            Usuario user = usuarioRepository.findById(funcId).orElse(null);
            String name = user != null ? user.getNombre() : funcId;
            cargaFuncionarios.put(name, entry.getValue());
        }

        // Map activities to raw maps
        List<Map<String, Object>> actividadesList = new ArrayList<>();
        for (Actividad act : p.getActividades()) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", act.getActividadId());
            map.put("nombre", act.getNombre());
            map.put("lane", act.getLaneName());
            actividadesList.add(map);
        }

        // Call AI Service Client
        List<String> aiSuggestions = iaServiceClient.analizarCuellosBotellaIa(
                p.getNombre(),
                actividadesList,
                tiemposPromedio,
                cargaFuncionarios
        );

        if (aiSuggestions != null && !aiSuggestions.isEmpty()) {
            sugerencias = aiSuggestions;
        } else {
            // Fallback to local Java calculations
            log.warn("Using local fallback calculations for bottlenecks on policy {}", p.getNombre());
            for (var entry : tiemposPromedio.entrySet()) {
                String actId = entry.getKey();
                double avgHours = entry.getValue();
                String actNombre = p.getActividades().stream()
                        .filter(a -> a.getActividadId().equals(actId))
                        .map(Actividad::getNombre)
                        .findFirst()
                        .orElse(actId);

                if (avgHours > 12.0) {
                    sugerencias.add(String.format("CRÍTICO: El paso '%s' tarda en promedio %.1f horas en completarse. Se sugiere simplificar el formulario o reevaluar la carga de trabajo.", actNombre, avgHours));
                } else if (avgHours > 6.0) {
                    sugerencias.add(String.format("ADVERTENCIA: El paso '%s' tiene un tiempo de atención de %.1f horas. Considere reasignar personal de apoyo.", actNombre, avgHours));
                }
            }

            for (var entry : cargaFuncionarios.entrySet()) {
                String name = entry.getKey();
                long count = entry.getValue();
                if (count > 20) {
                    sugerencias.add(String.format("SUGERENCIA: El funcionario '%s' ha completado %d tareas en esta política. Se recomienda distribuir tareas a otros funcionarios para evitar sobrecarga.", name, count));
                }
            }

            if (sugerencias.isEmpty()) {
                sugerencias.add("No se detectaron cuellos de botella significativos. El flujo de trabajo se encuentra optimizado.");
            }
        }

        return CuelloBotellaResponse.builder()
                .politicaNombre(p.getNombre())
                .totalTramitesAnalizados(tramites.size())
                .sugerencias(sugerencias)
                .build();
    }
}
