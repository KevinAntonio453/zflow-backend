package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.notificaciones.application.service.NotificacionService;
import com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion;
import com.Miproyecto.ZFlow.notificaciones.domain.repository.NotificacionRepository;
import com.Miproyecto.ZFlow.workflow.domain.model.EstadoTramite;
import com.Miproyecto.ZFlow.workflow.domain.model.HistorialPaso;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WorkflowSchedulerServiceTest {

    @Mock
    private TramiteRepository tramiteRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private NotificacionRepository notificacionRepository;

    private WorkflowSchedulerService schedulerService;

    @BeforeEach
    void setUp() {
        schedulerService = new WorkflowSchedulerService(
                tramiteRepository,
                usuarioRepository,
                notificacionService,
                notificacionRepository
        );
    }

    @Test
    void testVerificarVencimientoSla_Breach() {
        // Arrange: A tramite in progress with a step started 25 hours ago
        Instant inicioVencido = Instant.now().minus(25, ChronoUnit.HOURS);
        HistorialPaso pasoVencido = HistorialPaso.builder()
                .actividadId("act-1")
                .inicio(inicioVencido)
                .fin(null)
                .build();

        List<HistorialPaso> historial = new ArrayList<>();
        historial.add(pasoVencido);

        Tramite tramite = Tramite.builder()
                .id("tramite-1")
                .estado(EstadoTramite.EN_PROCESO)
                .historial(historial)
                .build();

        when(tramiteRepository.findByEstado(EstadoTramite.EN_PROCESO)).thenReturn(Arrays.asList(tramite));

        // Setup mock admins
        Usuario admin = Usuario.builder()
                .id("admin-1")
                .nombre("Admin Name")
                .rol(Rol.ADMIN)
                .build();
        when(usuarioRepository.findByRol(Rol.ADMIN)).thenReturn(Arrays.asList(admin));
        
        // Mock not notified yet
        when(notificacionRepository.existsByTramiteIdAndTipoAndUsuarioId(
                "tramite-1",
                TipoNotificacion.TRAMITE_PAUSADO,
                "admin-1"
        )).thenReturn(false);

        // Act
        schedulerService.verificarVencimientoSla();

        // Assert
        assertEquals(EstadoTramite.PAUSADO, tramite.getEstado());
        verify(tramiteRepository).save(tramite);
        verify(notificacionService).crearNotificacion(
                eq("admin-1"),
                eq(TipoNotificacion.TRAMITE_PAUSADO),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
    }

    @Test
    void testVerificarVencimientoSla_NoBreach() {
        // Arrange: A tramite in progress with a step started 5 hours ago
        Instant inicioReciente = Instant.now().minus(5, ChronoUnit.HOURS);
        HistorialPaso pasoReciente = HistorialPaso.builder()
                .actividadId("act-1")
                .inicio(inicioReciente)
                .fin(null)
                .build();

        List<HistorialPaso> historial = new ArrayList<>();
        historial.add(pasoReciente);

        Tramite tramite = Tramite.builder()
                .id("tramite-2")
                .estado(EstadoTramite.EN_PROCESO)
                .historial(historial)
                .build();

        when(tramiteRepository.findByEstado(EstadoTramite.EN_PROCESO)).thenReturn(Arrays.asList(tramite));

        // Act
        schedulerService.verificarVencimientoSla();

        // Assert: State should still be EN_PROCESO, no save, no notifications
        assertEquals(EstadoTramite.EN_PROCESO, tramite.getEstado());
        verify(tramiteRepository, never()).save(any(Tramite.class));
        verify(notificacionService, never()).crearNotificacion(anyString(), any(TipoNotificacion.class), anyString(), anyString(), anyString());
    }
}
