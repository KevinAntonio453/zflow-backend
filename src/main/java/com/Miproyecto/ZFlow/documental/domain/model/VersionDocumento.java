package com.Miproyecto.ZFlow.documental.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

/**
 * One version of a {@code Documento} embedded in the document itself.
 *
 * <p>See: especificacion_bpm.md section 11.5 (documentos.versiones[]) and
 * section 19.1 (max 50 versions, archive oldest on overflow).
 *
 * <p>The binary content lives in S3; this entry only stores metadata.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionDocumento {

    /** Version number, starts at 1. */
    private Integer version;

    @Field("s3_key")
    private String s3Key;

    @Field("subido_por")
    private String subidoPor;

    private Instant fecha;
}
