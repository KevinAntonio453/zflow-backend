package com.Miproyecto.ZFlow.workflow.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.workflow.application.dto.CompletarPasoRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.CreateTramiteRequest;
import com.Miproyecto.ZFlow.workflow.application.dto.TramiteResponse;
import com.Miproyecto.ZFlow.workflow.domain.model.*;
import com.Miproyecto.ZFlow.workflow.domain.repository.PoliticaRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.Miproyecto.ZFlow.shared.service.AuditoriaService;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;
import org.springframework.context.ApplicationEventPublisher;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests the parallel workflow lifecycle:
 * Start → Activity_1 (Cliente) → ParallelGateway (Fork) → Activity_A + Activity_B → ParallelGateway (Join) → Activity_Final → End
 *
 * <p>BPMN XML structure:
 * <pre>
 *   StartEvent ──▶ Activity_1 ──▶ Gateway_Fork ──┬──▶ Activity_A ──┬──▶ Gateway_Join ──▶ Activity_Final ──▶ EndEvent
 *                                                 └──▶ Activity_B ──┘
 * </pre>
 */
@ExtendWith(MockitoExtension.class)
class TramiteServiceParallelTest {

    @Mock private TramiteRepository tramiteRepository;
    @Mock private PoliticaRepository politicaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private DepartamentoRepository departamentoRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private IaServiceClient iaServiceClient;
    @Mock private AuditoriaService auditoriaService;

    @InjectMocks
    private TramiteService tramiteService;

    private Politica politica;
    private static final String POLITICA_ID = "pol-1";
    private static final String CLIENTE_ID = "cliente-1";
    private static final String FUNC_A_ID = "func-a";
    private static final String FUNC_B_ID = "func-b";
    private static final String FUNC_FINAL_ID = "func-final";
    private static final String DEPT_A_ID = "dept-a";
    private static final String DEPT_B_ID = "dept-b";
    private static final String DEPT_FINAL_ID = "dept-final";

    // BPMN XML with parallel gateway fork and join
    private static final String BPMN_XML = """
        <?xml version="1.0" encoding="UTF-8"?>
        <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                          xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                          id="Definitions_1" targetNamespace="http://bpmn.io/schema/bpmn">
          <bpmn:process id="Process_1" isExecutable="true">
            <bpmn:laneSet id="LaneSet_1">
              <bpmn:lane id="Lane_Cliente" name="Cliente">
                <bpmn:flowNodeRef>StartEvent_1</bpmn:flowNodeRef>
                <bpmn:flowNodeRef>Activity_1</bpmn:flowNodeRef>
              </bpmn:lane>
              <bpmn:lane id="Lane_DeptA" name="Departamento A">
                <bpmn:flowNodeRef>Gateway_Fork</bpmn:flowNodeRef>
                <bpmn:flowNodeRef>Activity_A</bpmn:flowNodeRef>
              </bpmn:lane>
              <bpmn:lane id="Lane_DeptB" name="Departamento B">
                <bpmn:flowNodeRef>Activity_B</bpmn:flowNodeRef>
              </bpmn:lane>
              <bpmn:lane id="Lane_DeptFinal" name="Departamento Final">
                <bpmn:flowNodeRef>Gateway_Join</bpmn:flowNodeRef>
                <bpmn:flowNodeRef>Activity_Final</bpmn:flowNodeRef>
                <bpmn:flowNodeRef>EndEvent_1</bpmn:flowNodeRef>
              </bpmn:lane>
            </bpmn:laneSet>
            <bpmn:startEvent id="StartEvent_1">
              <bpmn:outgoing>Flow_Start_Act1</bpmn:outgoing>
            </bpmn:startEvent>
            <bpmn:task id="Activity_1" name="Solicitud Inicial">
              <bpmn:incoming>Flow_Start_Act1</bpmn:incoming>
              <bpmn:outgoing>Flow_Act1_Fork</bpmn:outgoing>
            </bpmn:task>
            <bpmn:parallelGateway id="Gateway_Fork">
              <bpmn:incoming>Flow_Act1_Fork</bpmn:incoming>
              <bpmn:outgoing>Flow_Fork_A</bpmn:outgoing>
              <bpmn:outgoing>Flow_Fork_B</bpmn:outgoing>
            </bpmn:parallelGateway>
            <bpmn:task id="Activity_A" name="Revisión Técnica">
              <bpmn:incoming>Flow_Fork_A</bpmn:incoming>
              <bpmn:outgoing>Flow_A_Join</bpmn:outgoing>
            </bpmn:task>
            <bpmn:task id="Activity_B" name="Revisión Legal">
              <bpmn:incoming>Flow_Fork_B</bpmn:incoming>
              <bpmn:outgoing>Flow_B_Join</bpmn:outgoing>
            </bpmn:task>
            <bpmn:parallelGateway id="Gateway_Join">
              <bpmn:incoming>Flow_A_Join</bpmn:incoming>
              <bpmn:incoming>Flow_B_Join</bpmn:incoming>
              <bpmn:outgoing>Flow_Join_Final</bpmn:outgoing>
            </bpmn:parallelGateway>
            <bpmn:task id="Activity_Final" name="Aprobación Final">
              <bpmn:incoming>Flow_Join_Final</bpmn:incoming>
              <bpmn:outgoing>Flow_Final_End</bpmn:outgoing>
            </bpmn:task>
            <bpmn:endEvent id="EndEvent_1">
              <bpmn:incoming>Flow_Final_End</bpmn:incoming>
            </bpmn:endEvent>
            <bpmn:sequenceFlow id="Flow_Start_Act1" sourceRef="StartEvent_1" targetRef="Activity_1"/>
            <bpmn:sequenceFlow id="Flow_Act1_Fork" sourceRef="Activity_1" targetRef="Gateway_Fork"/>
            <bpmn:sequenceFlow id="Flow_Fork_A" sourceRef="Gateway_Fork" targetRef="Activity_A"/>
            <bpmn:sequenceFlow id="Flow_Fork_B" sourceRef="Gateway_Fork" targetRef="Activity_B"/>
            <bpmn:sequenceFlow id="Flow_A_Join" sourceRef="Activity_A" targetRef="Gateway_Join"/>
            <bpmn:sequenceFlow id="Flow_B_Join" sourceRef="Activity_B" targetRef="Gateway_Join"/>
            <bpmn:sequenceFlow id="Flow_Join_Final" sourceRef="Gateway_Join" targetRef="Activity_Final"/>
            <bpmn:sequenceFlow id="Flow_Final_End" sourceRef="Activity_Final" targetRef="EndEvent_1"/>
          </bpmn:process>
        </bpmn:definitions>
        """;

    @BeforeEach
    void setUp() {
        politica = Politica.builder()
            .id(POLITICA_ID)
            .nombre("Política de Prueba Paralela")
            .estado(EstadoPolitica.ACTIVA)
            .diagramaBpmn(BPMN_XML)
            .actividades(List.of(
                Actividad.builder().actividadId("Activity_1").nombre("Solicitud Inicial").laneName("Cliente").build(),
                Actividad.builder().actividadId("Activity_A").nombre("Revisión Técnica").laneName("Departamento A").build(),
                Actividad.builder().actividadId("Activity_B").nombre("Revisión Legal").laneName("Departamento B").build(),
                Actividad.builder().actividadId("Activity_Final").nombre("Aprobación Final").laneName("Departamento Final").build()
            ))
            .build();

        lenient().when(politicaRepository.findById(POLITICA_ID)).thenReturn(Optional.of(politica));
        lenient().when(departamentoRepository.findByNombre("Departamento A")).thenReturn(Optional.of(Departamento.builder().id(DEPT_A_ID).nombre("Departamento A").build()));
        lenient().when(departamentoRepository.findByNombre("Departamento B")).thenReturn(Optional.of(Departamento.builder().id(DEPT_B_ID).nombre("Departamento B").build()));
        lenient().when(departamentoRepository.findByNombre("Departamento Final")).thenReturn(Optional.of(Departamento.builder().id(DEPT_FINAL_ID).nombre("Departamento Final").build()));
        lenient().when(iaServiceClient.getPrioridad(any(), any(), any(), any(), any()))
            .thenReturn(new IaServiceClient.PrioridadResponse("baja", 10));
    }

    // ── Test 1: instanciar detects Fork and activates both branches ──────────

    @Test
    @DisplayName("instanciar: Cliente completes first step → Fork activates Activity_A and Activity_B in parallel")
    void instanciar_ConFork_DebeActivarAmbasRamas() {
        // Arrange
        CreateTramiteRequest req = new CreateTramiteRequest();
        req.setPoliticaId(POLITICA_ID);
        req.setDatosFormulario(Map.of("nombre", "Test"));

        // Mock save to capture and return the tramite
        when(tramiteRepository.save(any(Tramite.class))).thenAnswer(inv -> {
            Tramite t = inv.getArgument(0);
            t.setId("tramite-nuevo");
            return t;
        });

        // Act
        TramiteResponse response = tramiteService.instanciar(req, CLIENTE_ID);

        // Assert
        assertThat(response.getEstado()).isEqualTo(EstadoTramite.EN_PROCESO);

        // Capture the saved tramite to verify pasoActual contains both branches
        ArgumentCaptor<Tramite> captor = ArgumentCaptor.forClass(Tramite.class);
        verify(tramiteRepository).save(captor.capture());
        Tramite saved = captor.getValue();

        assertThat(saved.getPasoActual())
            .hasSize(2)
            .containsExactlyInAnyOrder("Activity_A", "Activity_B");

        // History should have: Activity_1 (completed), Activity_A (active), Activity_B (active)
        assertThat(saved.getHistorial()).hasSize(3);
        assertThat(saved.getHistorial().get(0).getActividadId()).isEqualTo("Activity_1");
        assertThat(saved.getHistorial().get(0).getEstado()).isEqualTo(EstadoPaso.COMPLETADO);
        assertThat(saved.getHistorial().stream()
            .filter(h -> h.getEstado() == EstadoPaso.PAUSADO)
            .map(HistorialPaso::getActividadId)
            .toList())
            .containsExactlyInAnyOrder("Activity_A", "Activity_B");
    }

    // ── Test 2: completarPaso on first branch — Join waits ───────────────────

    @Test
    @DisplayName("completarPaso: Completing Activity_A while Activity_B is still active → Join waits, tramite stays EN_PROCESO")
    void completarPaso_PrimeraRama_JoinEspera() {
        // Arrange: tramite already forked with both branches active
        Tramite tramite = buildTramiteWithFork();

        when(tramiteRepository.findById("tramite-1")).thenReturn(Optional.of(tramite));
        when(tramiteRepository.save(any(Tramite.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario funcA = Usuario.builder().id(FUNC_A_ID).departamentoId(DEPT_A_ID).rol(Rol.FUNCIONARIO).build();
        when(usuarioRepository.findById(FUNC_A_ID)).thenReturn(Optional.of(funcA));

        CompletarPasoRequest req = new CompletarPasoRequest();
        req.setActividadId("Activity_A");
        req.setDatosFormulario(Map.of("resultado", "aprobado"));

        // Act
        TramiteResponse response = tramiteService.completarPaso("tramite-1", req, FUNC_A_ID);

        // Assert: tramite still in process, only Activity_B remains active
        assertThat(response.getEstado()).isEqualTo(EstadoTramite.EN_PROCESO);

        ArgumentCaptor<Tramite> captor = ArgumentCaptor.forClass(Tramite.class);
        verify(tramiteRepository).save(captor.capture());
        Tramite saved = captor.getValue();

        assertThat(saved.getPasoActual())
            .hasSize(1)
            .containsExactly("Activity_B");

        // Activity_A should be COMPLETADO in history
        assertThat(saved.getHistorial().stream()
            .filter(h -> h.getActividadId().equals("Activity_A") && h.getEstado() == EstadoPaso.COMPLETADO)
            .count()).isEqualTo(1);
    }

    // ── Test 3: completarPaso on second branch — Join fires, advances ────────

    @Test
    @DisplayName("completarPaso: Completing Activity_B after Activity_A is done → Join fires → Activity_Final activated")
    void completarPaso_SegundaRama_JoinAvanza() {
        // Arrange: tramite with Activity_A already completed, only Activity_B active
        Tramite tramite = buildTramiteAfterFirstBranch();

        when(tramiteRepository.findById("tramite-1")).thenReturn(Optional.of(tramite));
        when(tramiteRepository.save(any(Tramite.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario funcB = Usuario.builder().id(FUNC_B_ID).departamentoId(DEPT_B_ID).rol(Rol.FUNCIONARIO).build();
        when(usuarioRepository.findById(FUNC_B_ID)).thenReturn(Optional.of(funcB));

        CompletarPasoRequest req = new CompletarPasoRequest();
        req.setActividadId("Activity_B");
        req.setDatosFormulario(Map.of("dictamen", "favorable"));

        // Act
        TramiteResponse response = tramiteService.completarPaso("tramite-1", req, FUNC_B_ID);

        // Assert: Join fired → Activity_Final is now active
        assertThat(response.getEstado()).isEqualTo(EstadoTramite.EN_PROCESO);

        ArgumentCaptor<Tramite> captor = ArgumentCaptor.forClass(Tramite.class);
        verify(tramiteRepository).save(captor.capture());
        Tramite saved = captor.getValue();

        assertThat(saved.getPasoActual())
            .hasSize(1)
            .containsExactly("Activity_Final");
    }

    // ── Test 4: completarPaso on Activity_Final → workflow completes ─────────

    @Test
    @DisplayName("completarPaso: Completing Activity_Final → EndEvent → tramite COMPLETADO")
    void completarPaso_PasoFinal_TramiteCompletado() {
        // Arrange: tramite with only Activity_Final active
        Tramite tramite = buildTramiteAtFinalStep();

        when(tramiteRepository.findById("tramite-1")).thenReturn(Optional.of(tramite));
        when(tramiteRepository.save(any(Tramite.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario funcFinal = Usuario.builder().id(FUNC_FINAL_ID).departamentoId(DEPT_FINAL_ID).rol(Rol.FUNCIONARIO).build();
        when(usuarioRepository.findById(FUNC_FINAL_ID)).thenReturn(Optional.of(funcFinal));

        CompletarPasoRequest req = new CompletarPasoRequest();
        req.setActividadId("Activity_Final");
        req.setDatosFormulario(Map.of("aprobado", true));

        // Act
        TramiteResponse response = tramiteService.completarPaso("tramite-1", req, FUNC_FINAL_ID);

        // Assert
        assertThat(response.getEstado()).isEqualTo(EstadoTramite.COMPLETADO);
        assertThat(response.getPasoActual()).isNull();
    }

    // ── Test 5: flat-mapping returns separate responses per parallel task ────

    @Test
    @DisplayName("listForUser: Funcionario in Dept A sees only Activity_A, not Activity_B")
    void listForUser_FlatMapping_FiltraPorDepartamento() {
        // Arrange
        Tramite tramite = buildTramiteWithFork();
        when(tramiteRepository.findAll()).thenReturn(List.of(tramite));

        Usuario funcA = Usuario.builder()
            .id(FUNC_A_ID).departamentoId(DEPT_A_ID).rol(Rol.FUNCIONARIO).build();
        when(usuarioRepository.findById(FUNC_A_ID)).thenReturn(Optional.of(funcA));
        when(departamentoRepository.findById(DEPT_A_ID))
            .thenReturn(Optional.of(Departamento.builder().id(DEPT_A_ID).nombre("Departamento A").build()));

        // Act
        List<TramiteResponse> responses = tramiteService.listForUser(FUNC_A_ID, false, false);

        // Assert: only Activity_A should appear (flat-mapped and filtered)
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getPasoActual()).isEqualTo("Activity_A");
        assertThat(responses.get(0).getPasoActualNombre()).isEqualTo("Revisión Técnica");
    }

    // ── Builders ─────────────────────────────────────────────────────────────

    private Tramite buildTramiteWithFork() {
        List<HistorialPaso> hist = new ArrayList<>();
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_1").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Cliente").funcionarioId(CLIENTE_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_A").estado(EstadoPaso.PAUSADO)
            .inicio(java.time.Instant.now()).laneName("Departamento A").departamentoId(DEPT_A_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_B").estado(EstadoPaso.PAUSADO)
            .inicio(java.time.Instant.now()).laneName("Departamento B").departamentoId(DEPT_B_ID)
            .build());

        List<String> pasosActivos = new ArrayList<>(List.of("Activity_A", "Activity_B"));

        return Tramite.builder()
            .id("tramite-1").politicaId(POLITICA_ID).clienteId(CLIENTE_ID)
            .estado(EstadoTramite.EN_PROCESO)
            .pasoActual(pasosActivos)
            .historial(hist)
            .build();
    }

    private Tramite buildTramiteAfterFirstBranch() {
        List<HistorialPaso> hist = new ArrayList<>();
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_1").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Cliente").funcionarioId(CLIENTE_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_A").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Departamento A").departamentoId(DEPT_A_ID).funcionarioId(FUNC_A_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_B").estado(EstadoPaso.PAUSADO)
            .inicio(java.time.Instant.now()).laneName("Departamento B").departamentoId(DEPT_B_ID)
            .build());

        List<String> pasosActivos = new ArrayList<>(List.of("Activity_B"));

        return Tramite.builder()
            .id("tramite-1").politicaId(POLITICA_ID).clienteId(CLIENTE_ID)
            .estado(EstadoTramite.EN_PROCESO)
            .pasoActual(pasosActivos)
            .historial(hist)
            .build();
    }

    private Tramite buildTramiteAtFinalStep() {
        List<HistorialPaso> hist = new ArrayList<>();
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_1").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Cliente").funcionarioId(CLIENTE_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_A").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Departamento A").departamentoId(DEPT_A_ID).funcionarioId(FUNC_A_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_B").estado(EstadoPaso.COMPLETADO)
            .inicio(java.time.Instant.now()).fin(java.time.Instant.now())
            .laneName("Departamento B").departamentoId(DEPT_B_ID).funcionarioId(FUNC_B_ID)
            .build());
        hist.add(HistorialPaso.builder()
            .actividadId("Activity_Final").estado(EstadoPaso.PAUSADO)
            .inicio(java.time.Instant.now()).laneName("Departamento Final").departamentoId(DEPT_FINAL_ID)
            .build());

        List<String> pasosActivos = new ArrayList<>(List.of("Activity_Final"));

        return Tramite.builder()
            .id("tramite-1").politicaId(POLITICA_ID).clienteId(CLIENTE_ID)
            .estado(EstadoTramite.EN_PROCESO)
            .pasoActual(pasosActivos)
            .historial(hist)
            .build();
    }
}
