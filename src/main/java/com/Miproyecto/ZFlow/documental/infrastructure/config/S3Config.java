package com.Miproyecto.ZFlow.documental.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

@Configuration
@Slf4j
public class S3Config {

    @Value("${zflow.aws.region:us-east-1}")
    private String region;

    @Value("${zflow.aws.access-key:}")
    private String accessKey;

    @Value("${zflow.aws.secret-key:}")
    private String secretKey;

    @Value("${zflow.aws.s3.endpoint:}")
    private String endpoint;

    @Value("${zflow.aws.s3.path-style-access:false}")
    private boolean pathStyleAccess;

    @Bean
    public S3Client s3Client() {
        log.info("Inicializando S3Client en región: {}", region);
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(region));

        // Configurar credenciales explícitas si están presentes
        if (accessKey != null && !accessKey.trim().isEmpty() &&
            secretKey != null && !secretKey.trim().isEmpty()) {
            log.info("Usando credenciales estáticas de AWS configuradas.");
            builder.credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKey, secretKey)
            ));
        } else {
            log.info("No se especificaron credenciales estáticas. Se usará el DefaultCredentialsProviderChain.");
        }

        // Configurar endpoint override si está presente (para LocalStack o MinIO)
        if (endpoint != null && !endpoint.trim().isEmpty()) {
            log.info("Configurando endpoint override para S3: {}", endpoint);
            builder.endpointOverride(URI.create(endpoint));
        }

        // Configurar Path-Style Access si se requiere (LocalStack/MinIO)
        if (pathStyleAccess) {
            log.info("Habilitando Path-Style Access para S3Client.");
            builder.serviceConfiguration(S3Configuration.builder()
                    .pathStyleAccessEnabled(true)
                    .build());
        }

        return builder.build();
    }
}
