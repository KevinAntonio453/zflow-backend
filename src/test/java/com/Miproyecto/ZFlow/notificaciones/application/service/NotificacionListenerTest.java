package com.Miproyecto.ZFlow.notificaciones.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.notificaciones.domain.model.TipoNotificacion;
import com.Miproyecto.ZFlow.workflow.application.event.WorkflowStepChangedEvent;
import com.Miproyecto.ZFlow.workflow.domain.model.HistorialPaso;
import com.Miproyecto.ZFlow.workflow.domain.model.Tramite;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificacionListenerTest {

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private TramiteRepository tramiteRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private NotificacionListener notificacionListener;

    @Test
    void handleWorkflowStepChanged_EsFinalizado_DebeNotificarAlCliente() {
        WorkflowStepChangedEvent event = WorkflowStepChangedEvent.builder()
                .tramiteId("tramite-1")
                .clienteId("cliente-123")
                .esFinalizado(true)
                .build();

        notificacionListener.handleWorkflowStepChanged(event);

        verify(notificacionService).crearNotificacion(
                eq("cliente-123"),
                eq(TipoNotificacion.TRAMITE_AVANCE),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
        verifyNoInteractions(tramiteRepository, usuarioRepository);
    }

    @Test
    void handleWorkflowStepChanged_ConResponsableId_DebeNotificarAResponsable() {
        WorkflowStepChangedEvent event = WorkflowStepChangedEvent.builder()
                .tramiteId("tramite-1")
                .clienteId("cliente-1")
                .responsableId("user-999")
                .esFinalizado(false)
                .build();

        notificacionListener.handleWorkflowStepChanged(event);

        verify(notificacionService).crearNotificacion(
                eq("user-999"),
                eq(TipoNotificacion.TAREA_ASIGNADA),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
        verifyNoInteractions(tramiteRepository, usuarioRepository);
    }

    @Test
    void handleWorkflowStepChanged_ConLaneCliente_DebeNotificarAlCliente() {
        WorkflowStepChangedEvent event = WorkflowStepChangedEvent.builder()
                .tramiteId("tramite-1")
                .clienteId("cliente-123")
                .laneName("Cliente")
                .esFinalizado(false)
                .build();

        notificacionListener.handleWorkflowStepChanged(event);

        verify(notificacionService).crearNotificacion(
                eq("cliente-123"),
                eq(TipoNotificacion.TAREA_ASIGNADA),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
        verifyNoInteractions(tramiteRepository, usuarioRepository);
    }

    @Test
    void handleWorkflowStepChanged_ConLaneJefe_DebeNotificarAlJefeDelDepartamentoAnterior() {
        WorkflowStepChangedEvent event = WorkflowStepChangedEvent.builder()
                .tramiteId("tramite-1")
                .clienteId("cliente-1")
                .laneName("Jefe")
                .esFinalizado(false)
                .build();

        List<HistorialPaso> hist = new ArrayList<>();
        // Paso completado anterior en el departamento "dept-55"
        hist.add(HistorialPaso.builder()
                .actividadId("act-1")
                .estado(com.Miproyecto.ZFlow.workflow.domain.model.EstadoPaso.COMPLETADO)
                .departamentoId("dept-55")
                .fin(java.time.Instant.now())
                .build());

        Tramite tramite = Tramite.builder()
                .id("tramite-1")
                .clienteId("cliente-1")
                .historial(hist)
                .build();

        Usuario jefe = Usuario.builder()
                .id("jefe-1")
                .rol(Rol.JEFE)
                .departamentoId("dept-55")
                .activo(true)
                .build();

        when(tramiteRepository.findById("tramite-1")).thenReturn(Optional.of(tramite));
        when(usuarioRepository.findByDepartamentoIdAndActivoTrue("dept-55")).thenReturn(List.of(jefe));

        notificacionListener.handleWorkflowStepChanged(event);

        verify(notificacionService).crearNotificacion(
                eq("jefe-1"),
                eq(TipoNotificacion.TAREA_ASIGNADA),
                eq("Aprobación requerida por Jefe"),
                anyString(),
                eq("tramite-1")
        );
    }

    @Test
    void handleWorkflowStepChanged_ConDepartamento_DebeNotificarAMiembrosDelDepartamento() {
        WorkflowStepChangedEvent event = WorkflowStepChangedEvent.builder()
                .tramiteId("tramite-1")
                .clienteId("cliente-1")
                .laneName("Registro Civil")
                .departamentoId("dept-77")
                .esFinalizado(false)
                .build();

        Usuario u1 = Usuario.builder().id("usr-1").rol(Rol.FUNCIONARIO).departamentoId("dept-77").activo(true).build();
        Usuario u2 = Usuario.builder().id("usr-2").rol(Rol.FUNCIONARIO).departamentoId("dept-77").activo(true).build();

        when(usuarioRepository.findByDepartamentoIdAndActivoTrue("dept-77")).thenReturn(List.of(u1, u2));

        notificacionListener.handleWorkflowStepChanged(event);

        verify(notificacionService).crearNotificacion(
                eq("usr-1"),
                eq(TipoNotificacion.TAREA_ASIGNADA),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
        verify(notificacionService).crearNotificacion(
                eq("usr-2"),
                eq(TipoNotificacion.TAREA_ASIGNADA),
                anyString(),
                anyString(),
                eq("tramite-1")
        );
    }
}
