package com.Miproyecto.ZFlow.documental.application.service;

import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import com.Miproyecto.ZFlow.documental.domain.model.VersionDocumento;
import com.Miproyecto.ZFlow.documental.domain.repository.DocumentoRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentoServiceTest {

    @Mock
    private DocumentoRepository documentoRepository;

    @Mock
    private S3Service s3Service;

    @Mock
    private S3Client s3Client;

    @Mock
    private IaServiceClient iaServiceClient;

    @InjectMocks
    private DocumentoService documentoService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(documentoService, "bucketName", "test-bucket");
    }

    @Test
    void subirDocumento_DebeGuardarMetadataYSubirAS3() {
        String tramiteId = "tramite-123";
        String nombre = "test.pdf";
        String contentType = "application/pdf";
        byte[] content = "hello".getBytes();
        String userId = "user-1";

        when(documentoRepository.save(any(Documento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Documento doc = documentoService.subirDocumento(tramiteId, nombre, contentType, content, userId);

        assertNotNull(doc);
        assertNotNull(doc.getId());
        assertEquals(tramiteId, doc.getTramiteId());
        assertEquals(nombre, doc.getNombre());
        assertEquals(contentType, doc.getTipoMime());
        assertEquals((long) content.length, doc.getTamanioBytes());
        assertTrue(doc.getS3Key().contains("tramites/" + tramiteId + "/"));
        assertEquals(userId, doc.getSubidoPor());
        assertTrue(doc.getPermisos().contains(userId));
        assertTrue(doc.getVersiones().isEmpty());

        verify(s3Service).subir(eq(doc.getS3Key()), eq(content), eq(contentType));
        verify(documentoRepository).save(any(Documento.class));
    }

    @Test
    void subirDocumento_DebeRechazarSiSupera10MB() {
        // 11 MB (11 * 1024 * 1024 bytes)
        byte[] content = new byte[11 * 1024 * 1024];

        assertThrows(BusinessRuleException.class, () -> {
            documentoService.subirDocumento("tramite-1", "big.pdf", "application/pdf", content, "user-1");
        });

        verifyNoInteractions(s3Service);
        verifyNoInteractions(documentoRepository);
    }

    @Test
    void subirNuevaVersion_DebeAgregarVersionAnterioAlHistorialYSubirNueva() {
        String docId = "doc-123";
        String tramiteId = "tramite-123";
        String initialKey = "tramites/tramite-123/doc-123_v1";

        Documento existingDoc = Documento.builder()
                .id(docId)
                .tramiteId(tramiteId)
                .nombre("test.pdf")
                .tipoMime("application/pdf")
                .tamanioBytes(100L)
                .s3Key(initialKey)
                .subidoPor("user-1")
                .createdAt(Instant.now().minusSeconds(3600))
                .versiones(new ArrayList<>())
                .build();

        when(documentoRepository.findById(docId)).thenReturn(Optional.of(existingDoc));
        when(documentoRepository.save(any(Documento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        byte[] newContent = "new content".getBytes();
        Documento updated = documentoService.subirNuevaVersion(docId, "application/pdf", newContent, "user-2");

        assertNotNull(updated);
        assertEquals(1, updated.getVersiones().size());
        VersionDocumento v1 = updated.getVersiones().get(0);
        assertEquals(1, v1.getVersion());
        assertEquals(initialKey, v1.getS3Key());
        assertEquals("user-1", v1.getSubidoPor());

        assertTrue(updated.getS3Key().endsWith("_v2"));
        assertEquals((long) newContent.length, updated.getTamanioBytes());
        assertEquals("user-2", updated.getSubidoPor());

        verify(s3Service).subir(eq(updated.getS3Key()), eq(newContent), eq("application/pdf"));
    }

    @Test
    void subirNuevaVersion_DebeAplicarFifoAlExceder50Versiones() {
        String docId = "doc-123";
        String tramiteId = "tramite-123";

        List<VersionDocumento> history = new ArrayList<>();
        // Agregar 49 versiones (versión 1 a 49)
        for (int i = 1; i <= 49; i++) {
            history.add(VersionDocumento.builder()
                    .version(i)
                    .s3Key("tramites/tramite-123/doc-123_v" + i)
                    .subidoPor("user-1")
                    .fecha(Instant.now().minusSeconds(1000 - i))
                    .build());
        }

        Documento existingDoc = Documento.builder()
                .id(docId)
                .tramiteId(tramiteId)
                .nombre("test.pdf")
                .tipoMime("application/pdf")
                .tamanioBytes(100L)
                .s3Key("tramites/tramite-123/doc-123_v50")
                .subidoPor("user-1")
                .createdAt(Instant.now())
                .versiones(history)
                .build();

        when(documentoRepository.findById(docId)).thenReturn(Optional.of(existingDoc));
        when(documentoRepository.save(any(Documento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        byte[] newContent = "v51 content".getBytes();
        Documento updated = documentoService.subirNuevaVersion(docId, "application/pdf", newContent, "user-2");

        // El historial debería seguir teniendo 49 elementos (se removió la v1 y se agregó la v50)
        assertEquals(49, updated.getVersiones().size());
        assertEquals(2, updated.getVersiones().get(0).getVersion()); // v1 eliminada, v2 es la más vieja
        assertEquals(50, updated.getVersiones().get(48).getVersion()); // v50 agregada a history
        assertTrue(updated.getS3Key().endsWith("_v51")); // v51 es la activa

        // Verificar que se eliminó de S3 el archivo de la v1
        verify(s3Service).eliminar("tramites/tramite-123/doc-123_v1");
        verify(s3Service).subir(eq(updated.getS3Key()), eq(newContent), eq("application/pdf"));
    }

    @Test
    void restaurarVersion_DebeIntercambiarActivaConVersionObjetivo() {
        String docId = "doc-123";
        String activeKey = "tramites/tramite-123/doc-123_v3";
        String targetKey = "tramites/tramite-123/doc-123_v1";

        List<VersionDocumento> history = new ArrayList<>();
        history.add(VersionDocumento.builder().version(1).s3Key(targetKey).subidoPor("user-1").fecha(Instant.now().minusSeconds(10)).build());
        history.add(VersionDocumento.builder().version(2).s3Key("v2-key").subidoPor("user-1").fecha(Instant.now().minusSeconds(5)).build());

        Documento doc = Documento.builder()
                .id(docId)
                .tramiteId("tramite-123")
                .nombre("test.pdf")
                .tipoMime("application/pdf")
                .tamanioBytes(300L)
                .s3Key(activeKey)
                .subidoPor("user-2")
                .createdAt(Instant.now())
                .versiones(history)
                .build();

        when(documentoRepository.findById(docId)).thenReturn(Optional.of(doc));
        when(documentoRepository.save(any(Documento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Mocking HeadObject of S3
        HeadObjectResponse headResponse = HeadObjectResponse.builder()
                .contentLength(150L)
                .contentType("application/pdf")
                .build();
        when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(headResponse);

        Documento restored = documentoService.restaurarVersion(docId, 1);

        assertNotNull(restored);
        assertEquals(targetKey, restored.getS3Key());
        assertEquals(150L, restored.getTamanioBytes());

        // El historial debería tener v2 y v3 (la antigua activa)
        assertEquals(2, restored.getVersiones().size());
        assertFalse(restored.getVersiones().stream().anyMatch(v -> v.getVersion().equals(1)));
        assertTrue(restored.getVersiones().stream().anyMatch(v -> v.getVersion().equals(3))); // v3 está en history ahora
    }

    @Test
    void eliminarDocumento_DebeEliminarTodosLosArchivosDeS3YBorrarMetadata() {
        String docId = "doc-123";
        List<VersionDocumento> history = new ArrayList<>();
        history.add(VersionDocumento.builder().version(1).s3Key("v1-key").build());
        history.add(VersionDocumento.builder().version(2).s3Key("v2-key").build());

        Documento doc = Documento.builder()
                .id(docId)
                .s3Key("active-key")
                .versiones(history)
                .build();

        when(documentoRepository.findById(docId)).thenReturn(Optional.of(doc));

        documentoService.eliminarDocumento(docId);

        verify(s3Service).eliminar("active-key");
        verify(s3Service).eliminar("v1-key");
        verify(s3Service).eliminar("v2-key");
        verify(documentoRepository).delete(doc);
    }

    @Test
    void analizarDocumentoConIa_DebeLlamarAlClienteYPersistirAnalisis() {
        String docId = "doc-123";
        String s3Key = "tramites/tramite-123/doc-123_v1";
        byte[] fileBytes = "mock file bytes".getBytes();
        String jsonForm = "{\"monto\": 10000}";

        Documento doc = Documento.builder()
                .id(docId)
                .tramiteId("tramite-123")
                .s3Key(s3Key)
                .tipoMime("application/pdf")
                .build();

        when(documentoRepository.findById(docId)).thenReturn(Optional.of(doc));
        when(s3Service.descargar(s3Key)).thenReturn(fileBytes);

        IaServiceClient.AnalisisDocumentoResponse response = new IaServiceClient.AnalisisDocumentoResponse(
                true,
                15,
                "Validación de sueldo correcta",
                List.of("Advertencia menor de fecha")
        );
        when(iaServiceClient.analizarDocumento(fileBytes, "application/pdf", jsonForm)).thenReturn(response);
        when(documentoRepository.save(any(Documento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Documento resultado = documentoService.analizarDocumentoConIa(docId, jsonForm);

        assertNotNull(resultado);
        assertNotNull(resultado.getAnalisisIa());
        assertTrue(resultado.getAnalisisIa().getValido());
        assertEquals(15, resultado.getAnalisisIa().getScoreDiscrepancia());
        assertEquals("Validación de sueldo correcta", resultado.getAnalisisIa().getResumen());
        assertEquals(1, resultado.getAnalisisIa().getAlertas().size());
        assertEquals("Advertencia menor de fecha", resultado.getAnalisisIa().getAlertas().get(0));

        verify(s3Service).descargar(s3Key);
        verify(iaServiceClient).analizarDocumento(fileBytes, "application/pdf", jsonForm);
        verify(documentoRepository).save(doc);
    }
}
