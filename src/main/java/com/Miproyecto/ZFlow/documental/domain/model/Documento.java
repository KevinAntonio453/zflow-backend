package com.Miproyecto.ZFlow.documental.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A document attached to a {@code Tramite}.
 *
 * <p>See: especificacion_bpm.md section 11.5 (documentos) and section 19.1
 * (max 50 versions, archive oldest on overflow).
 *
 * <p>The binary content lives in S3 (key in {@code s3Key} for the current
 * version, plus an entry per historical version in {@code versiones}). This
 * collection only stores metadata.
 */
@Document(collection = "documentos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Documento {

    @Id
    private String id;

    @Indexed
    @Field("tramite_id")
    private String tramiteId;

    private String nombre;

    @Field("tipo_mime")
    private String tipoMime;

    @Field("tamanio_bytes")
    private Long tamanioBytes;

    @Field("s3_key")
    private String s3Key;

    @Field("subido_por")
    private String subidoPor;

    /** List of user ids granted read access. */
    @Builder.Default
    private List<String> permisos = new ArrayList<>();

    /** Version history, newest at the end. Capped at 50 entries (see section 19.1). */
    @Builder.Default
    private List<VersionDocumento> versiones = new ArrayList<>();

    @Field("analisis_ia")
    private AnalisisIa analisisIa;

    @CreatedDate
    @Field("created_at")
    private Instant createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalisisIa {
        private Boolean valido;
        private Integer scoreDiscrepancia;
        private String resumen;
        private List<String> alertas;
        private Instant analizadoEn;
    }
}
