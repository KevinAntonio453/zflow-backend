package com.Miproyecto.ZFlow.workflow.infrastructure.client;

import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import com.Miproyecto.ZFlow.workflow.domain.repository.TramiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IaServiceClientTest {

    @Mock private TramiteRepository tramiteRepository;
    @Mock private UsuarioRepository usuarioRepository;

    private IaServiceClient client;

    @BeforeEach
    void setUp() {
        // Instantiate with an invalid URL so it always falls back
        client = new IaServiceClient("http://invalid-url:8001", tramiteRepository, usuarioRepository);
    }

    @Test
    @DisplayName("getPrioridad: when FastAPI is offline, fallback calculates priority correctly")
    void getPrioridad_FastApiOffline_FallbackCalculaPrioridad() {
        // Arrange
        Instant assignmentTime = Instant.now().minus(21, ChronoUnit.HOURS); // > 20 hours -> 40 points
        String funcId = "func-1";
        String actNombre = "Aprobación de crédito"; // contains "aprobacion" -> critical -> 30 points
        
        // Mock user not found to simplify workload check (0 points)
        when(usuarioRepository.findById(funcId)).thenReturn(Optional.empty());

        // Act
        IaServiceClient.PrioridadResponse response = client.getPrioridad(assignmentTime, funcId, null, actNombre, "step-1");

        // Assert: 40 (age) + 0 (workload) + 30 (critical) = 70 -> alta
        assertThat(response.getPrioridad()).isEqualTo("alta");
        assertThat(response.getScore()).isEqualTo(70);
    }

    @Test
    @DisplayName("sugerirPolitica: when FastAPI is offline, fallback returns list of active policies parsed from JSON")
    void sugerirPolitica_FastApiOffline_ReturnsOfflineFallbackWithParsedCandidates() {
        // Arrange
        byte[] audioBytes = new byte[]{1, 2, 3};
        String contentType = "audio/wav";
        String politicasJson = """
                [
                  {"id": "pol-1", "nombre": "Vacaciones", "descripcion": "Solicitud de vacaciones"},
                  {"id": "pol-2", "nombre": "Crédito", "descripcion": "Solicitud de crédito"}
                ]
                """;

        // Act
        IaServiceClient.SugerenciaPoliticaResponse response = client.sugerirPolitica(audioBytes, contentType, politicasJson);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getTranscripcion()).isEqualTo("Reconocimiento de voz fuera de línea. Mostrando todos los trámites disponibles.");
        assertThat(response.getSugerenciaConfianza()).isFalse();
        assertThat(response.getPoliticaSugeridaId()).isNull();
        assertThat(response.getPoliticasCandidatasIds()).containsExactly("pol-1", "pol-2");
    }
}
