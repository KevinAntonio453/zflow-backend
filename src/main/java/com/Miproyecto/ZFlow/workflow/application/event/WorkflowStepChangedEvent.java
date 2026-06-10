package com.Miproyecto.ZFlow.workflow.application.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

/**
 * Event published when a workflow step is instantiated, completes, or advances.
 * Dispatched from TramiteService to decouple other contexts like notifications.
 */
@Getter
@Builder
@AllArgsConstructor
@ToString
public class WorkflowStepChangedEvent {
    private final String tramiteId;
    private final String clienteId;
    private final String actividadId;
    private final String laneName;
    private final String departamentoId;
    private final String responsableId;
    private final boolean esFinalizado;
}
