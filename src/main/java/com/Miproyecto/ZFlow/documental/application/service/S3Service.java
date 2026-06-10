package com.Miproyecto.ZFlow.documental.application.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class S3Service {

    private final S3Client s3Client;

    @Value("${zflow.aws.s3.bucket}")
    private String bucketName;

    @PostConstruct
    public void init() {
        log.info("Verificando existencia del bucket S3: {}", bucketName);
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
            log.info("El bucket S3 {} ya existe y es accesible.", bucketName);
        } catch (NoSuchBucketException e) {
            log.info("El bucket S3 {} no existe. Intentando crearlo...", bucketName);
            try {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
                log.info("Bucket S3 {} creado exitosamente.", bucketName);
            } catch (Exception ex) {
                log.error("No se pudo crear el bucket {} de forma automática. " +
                        "Asegúrese de tener los permisos necesarios o crearlo manualmente.", bucketName, ex);
            }
        } catch (Exception e) {
            log.warn("No se pudo verificar el estado del bucket {} (puede ser falta de permisos headBucket). Error: {}", bucketName, e.getMessage());
        }
    }

    /**
     * Sube un archivo a S3.
     */
    public void subir(String key, byte[] content, String contentType) {
        log.info("Subiendo objeto a S3: bucket={}, key={}, size={}", bucketName, key, content.length);
        try {
            PutObjectRequest putOb = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .contentType(contentType)
                    .build();

            s3Client.putObject(putOb, RequestBody.fromBytes(content));
            log.debug("Objeto subido exitosamente a S3: {}", key);
        } catch (S3Exception e) {
            log.error("Error al subir archivo a S3 key: {}", key, e);
            throw new RuntimeException("Error al subir archivo a S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Descarga un archivo de S3.
     */
    public byte[] descargar(String key) {
        log.info("Descargando objeto de S3: bucket={}, key={}", bucketName, key);
        try {
            GetObjectRequest getOb = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(getOb);
            return objectBytes.asByteArray();
        } catch (NoSuchKeyException e) {
            log.error("El objeto con la clave {} no existe en S3", key, e);
            throw new RuntimeException("Archivo no encontrado en S3: " + key, e);
        } catch (S3Exception e) {
            log.error("Error al descargar archivo de S3 key: {}", key, e);
            throw new RuntimeException("Error al descargar archivo de S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    /**
     * Elimina un archivo de S3.
     */
    public void eliminar(String key) {
        log.info("Eliminando objeto de S3: bucket={}, key={}", bucketName, key);
        try {
            DeleteObjectRequest delOb = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            s3Client.deleteObject(delOb);
            log.debug("Objeto eliminado exitosamente de S3: {}", key);
        } catch (S3Exception e) {
            log.error("Error al eliminar archivo de S3 key: {}", key, e);
            throw new RuntimeException("Error al eliminar archivo de S3: " + e.awsErrorDetails().errorMessage(), e);
        }
    }
}
