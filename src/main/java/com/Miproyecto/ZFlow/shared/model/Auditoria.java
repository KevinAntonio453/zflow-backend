package com.Miproyecto.ZFlow.shared.model;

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
import java.util.Map;

/**
 * Audit log entry.
 *
 * <p>See: especificacion_bpm.md section 19.6 (auditoria collection) and
 * RNF-06 (auditability requirement).
 *
 * <p>Recommended indexes per spec: {@code usuarioId}, {@code entidadId},
 * {@code createdAt}, {@code accion}. The application also creates
 * indexes for the lookup patterns it uses.
 */
@Document(collection = "auditoria")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Auditoria {

    @Id
    private String id;

    @Indexed
    @Field("usuario_id")
    private String usuarioId;

    @Indexed
    private AccionAuditoria accion;

    @Field("entidad_tipo")
    private TipoEntidadAuditoria entidadTipo;

    @Indexed
    @Field("entidad_id")
    private String entidadId;

    /** Free-form extra context depending on the action type. */
    private Map<String, Object> detalle;

    private String ip;

    @Indexed
    @CreatedDate
    @Field("created_at")
    private Instant createdAt;
}
