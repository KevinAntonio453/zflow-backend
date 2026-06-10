package com.Miproyecto.ZFlow.shared.service;

import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.Auditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import com.Miproyecto.ZFlow.shared.repository.AuditoriaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    @Mock
    private AuditoriaRepository auditoriaRepository;

    @InjectMocks
    private AuditoriaService auditoriaService;

    @Test
    @DisplayName("registrar: Debe crear y persistir un registro de auditoría con la información correspondiente")
    void registrar_DebeGuardarEnRepositorio() {
        // Arrange
        AccionAuditoria accion = AccionAuditoria.CREAR_POLITICA;
        TipoEntidadAuditoria entidadTipo = TipoEntidadAuditoria.POLITICA;
        String entidadId = "pol-1";
        Map<String, Object> detalle = Map.of("key", "val");

        // Act
        auditoriaService.registrar(accion, entidadTipo, entidadId, detalle);

        // Assert
        ArgumentCaptor<Auditoria> captor = ArgumentCaptor.forClass(Auditoria.class);
        verify(auditoriaRepository).save(captor.capture());
        Auditoria saved = captor.getValue();

        assertThat(saved.getAccion()).isEqualTo(accion);
        assertThat(saved.getEntidadTipo()).isEqualTo(entidadTipo);
        assertThat(saved.getEntidadId()).isEqualTo(entidadId);
        assertThat(saved.getDetalle()).isEqualTo(detalle);
        assertThat(saved.getCreatedAt()).isNotNull();
    }
}
