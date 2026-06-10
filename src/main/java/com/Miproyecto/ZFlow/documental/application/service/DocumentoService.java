package com.Miproyecto.ZFlow.documental.application.service;

import com.Miproyecto.ZFlow.documental.domain.model.Documento;
import com.Miproyecto.ZFlow.documental.domain.model.VersionDocumento;
import com.Miproyecto.ZFlow.documental.domain.repository.DocumentoRepository;
import com.Miproyecto.ZFlow.shared.exception.BusinessRuleException;
import com.Miproyecto.ZFlow.shared.exception.ResourceNotFoundException;
import com.Miproyecto.ZFlow.workflow.infrastructure.client.IaServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentoService {

    private final DocumentoRepository documentoRepository;
    private final S3Service s3Service;
    private final S3Client s3Client; // Inyectado para HeadObject al restaurar
    private final IaServiceClient iaServiceClient;

    @Value("${zflow.aws.s3.bucket}")
    private String bucketName;

    private static final long MAX_SIZE_BYTES = 10L * 1024 * 1024; // 10 MB

    /**
     * Sube el primer archivo de un documento y crea su metadato en MongoDB.
     */
    public Documento subirDocumento(String tramiteId, String nombre, String contentType, byte[] content, String userId) {
        log.info("Subiendo nuevo documento para tramiteId={}, nombre={}, size={}", tramiteId, nombre, content.length);
        validarTamanio(content.length);

        String documentoId = UUID.randomUUID().toString();
        // Generar key S3 con la versión 1
        String s3Key = String.format("tramites/%s/%s_v1", tramiteId, documentoId);

        // Subir binario a S3
        s3Service.subir(s3Key, content, contentType);

        // Crear metadatos en MongoDB
        Documento documento = Documento.builder()
                .id(documentoId)
                .tramiteId(tramiteId)
                .nombre(nombre)
                .tipoMime(contentType)
                .tamanioBytes((long) content.length)
                .s3Key(s3Key)
                .subidoPor(userId)
                .permisos(new ArrayList<>(List.of(userId)))
                .versiones(new ArrayList<>())
                .createdAt(Instant.now())
                .build();

        return documentoRepository.save(documento);
    }

    /**
     * Sube una nueva versión de un documento existente.
     * Gestiona el límite FIFO de 50 versiones en total (RN-05).
     */
    public Documento subirNuevaVersion(String documentoId, String contentType, byte[] content, String userId) {
        log.info("Subiendo nueva versión para documentoId={}, size={}", documentoId, content.length);
        validarTamanio(content.length);

        Documento documento = documentoRepository.findById(documentoId)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado: " + documentoId));

        // Calcular número de versión actual y de la nueva versión
        int maxHistorial = documento.getVersiones().stream()
                .mapToInt(VersionDocumento::getVersion)
                .max()
                .orElse(0);
        // Si no hay historial, la versión actual es 1 (puesto que el primer upload no crea historial).
        // Si hay historial, la versión actual es maxHistorial + 1.
        int versionActualNum = maxHistorial == 0 ? 1 : maxHistorial + 1;
        int versionNuevaNum = versionActualNum + 1;

        // Subir nuevo archivo a S3
        String nuevaS3Key = String.format("tramites/%s/%s_v%d", documento.getTramiteId(), documentoId, versionNuevaNum);
        s3Service.subir(nuevaS3Key, content, contentType);

        // Crear registro en el historial para la versión que deja de ser activa
        VersionDocumento versionAnterioHistorial = VersionDocumento.builder()
                .version(versionActualNum)
                .s3Key(documento.getS3Key())
                .subidoPor(documento.getSubidoPor())
                .fecha(documento.getCreatedAt() != null ? documento.getCreatedAt() : Instant.now())
                .build();

        // Control FIFO si se excede el límite de 50 versiones totales.
        // Total versiones = historial (getVersiones().size()) + activa (1) = getVersiones().size() + 1.
        // Si ya hay 50 versiones en total (49 en historial + 1 activa) y vamos a agregar una más:
        if (documento.getVersiones().size() >= 49) {
            VersionDocumento oldest = documento.getVersiones().remove(0);
            log.info("Excedido límite de 50 versiones. Eliminando versión más antigua (v{}) de S3: {}", oldest.getVersion(), oldest.getS3Key());
            try {
                s3Service.eliminar(oldest.getS3Key());
            } catch (Exception e) {
                log.warn("No se pudo eliminar de S3 la versión más antigua en FIFO: {}", oldest.getS3Key(), e);
            }
        }

        // Agregar la versión previa al historial
        documento.getVersiones().add(versionAnterioHistorial);

        // Actualizar el documento principal con la nueva versión
        documento.setS3Key(nuevaS3Key);
        documento.setTamanioBytes((long) content.length);
        documento.setTipoMime(contentType);
        documento.setSubidoPor(userId);
        documento.setCreatedAt(Instant.now());

        return documentoRepository.save(documento);
    }

    /**
     * Descarga los bytes del archivo actual de un documento.
     */
    public byte[] descargarBytes(String s3Key) {
        return s3Service.descargar(s3Key);
    }

    /**
     * Obtiene los metadatos de un documento.
     */
    public Documento obtenerPorId(String id) {
        return documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado: " + id));
    }

    /**
     * Lista todos los documentos de un trámite.
     */
    public List<Documento> obtenerPorTramiteId(String tramiteId) {
        return documentoRepository.findByTramiteId(tramiteId);
    }

    /**
     * Restaura una versión histórica como la versión actual.
     * Intercambia la versión actual por la versión a restaurar en el historial.
     */
    public Documento restaurarVersion(String id, Integer versionNumber) {
        log.info("Restaurando versión {} para documentoId={}", versionNumber, id);
        Documento documento = documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado: " + id));

        VersionDocumento target = documento.getVersiones().stream()
                .filter(v -> v.getVersion().equals(versionNumber))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Versión " + versionNumber + " no encontrada en el historial"));

        // Calcular número de la versión activa antes del swap
        int maxHistorial = documento.getVersiones().stream()
                .mapToInt(VersionDocumento::getVersion)
                .max()
                .orElse(0);
        int versionActualNum = maxHistorial == 0 ? 1 : maxHistorial + 1;

        // Remover del historial la versión que se va a restaurar
        documento.getVersiones().remove(target);

        // Mover la versión actual activa al historial
        VersionDocumento currentAsHistory = VersionDocumento.builder()
                .version(versionActualNum)
                .s3Key(documento.getS3Key())
                .subidoPor(documento.getSubidoPor())
                .fecha(documento.getCreatedAt() != null ? documento.getCreatedAt() : Instant.now())
                .build();
        documento.getVersiones().add(currentAsHistory);

        // Establecer los metadatos de la versión restaurada en la versión activa
        documento.setS3Key(target.getS3Key());
        documento.setSubidoPor(target.getSubidoPor());
        documento.setCreatedAt(target.getFecha());

        // Consultar S3 para obtener el tamaño y content type exactos de la versión restaurada
        try {
            HeadObjectResponse head = s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(bucketName)
                    .key(target.getS3Key())
                    .build());
            documento.setTamanioBytes(head.contentLength());
            documento.setTipoMime(head.contentType());
        } catch (Exception e) {
            log.warn("No se pudo obtener metadatos de S3 para el objeto restaurado {}. Se mantendrán los actuales.", target.getS3Key(), e);
        }

        return documentoRepository.save(documento);
    }

    /**
     * Elimina el documento y todos sus archivos asociados en S3.
     */
    public void eliminarDocumento(String id) {
        log.info("Eliminando por completo documentoId={}", id);
        Documento documento = documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado: " + id));

        // 1. Eliminar archivo activo de S3
        try {
            s3Service.eliminar(documento.getS3Key());
        } catch (Exception e) {
            log.warn("No se pudo eliminar el archivo activo de S3 (key={}): {}", documento.getS3Key(), e.getMessage());
        }

        // 2. Eliminar todos los archivos históricos de S3
        for (VersionDocumento version : documento.getVersiones()) {
            try {
                s3Service.eliminar(version.getS3Key());
            } catch (Exception e) {
                log.warn("No se pudo eliminar versión histórica de S3 (key={}): {}", version.getS3Key(), e.getMessage());
            }
        }

        // 3. Eliminar de MongoDB
        documentoRepository.delete(documento);
        log.info("Documento {} y sus recursos en S3 eliminados con éxito", id);
    }

    private void validarTamanio(long sizeBytes) {
        if (sizeBytes > MAX_SIZE_BYTES) {
            throw new BusinessRuleException(String.format(
                    "El archivo excede el tamaño límite permitido de %d MB. Tamaño intentado: %.2f MB",
                    MAX_SIZE_BYTES / (1024 * 1024),
                    (double) sizeBytes / (1024 * 1024)
            ));
        }
    }

    /**
     * Analiza el documento con inteligencia artificial contrastándolo con datos del formulario.
     */
    public Documento analizarDocumentoConIa(String documentoId, String datosFormularioJson) {
        log.info("Iniciando análisis de IA para documentoId={}", documentoId);
        Documento documento = documentoRepository.findById(documentoId)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado: " + documentoId));

        // 1. Descargar los bytes de S3
        byte[] fileBytes = descargarBytes(documento.getS3Key());

        // 2. Invocar al servicio de IA
        IaServiceClient.AnalisisDocumentoResponse response = iaServiceClient.analizarDocumento(
                fileBytes,
                documento.getTipoMime(),
                datosFormularioJson
        );

        // 3. Persistir el análisis
        Documento.AnalisisIa analisis = Documento.AnalisisIa.builder()
                .valido(response.getValido())
                .scoreDiscrepancia(response.getScoreDiscrepancia())
                .resumen(response.getResumen())
                .alertas(response.getAlertas())
                .analizadoEn(Instant.now())
                .build();

        documento.setAnalisisIa(analisis);
        return documentoRepository.save(documento);
    }
}
