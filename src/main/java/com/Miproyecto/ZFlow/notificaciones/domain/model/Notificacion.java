package com.Miproyecto.ZFlow.notificaciones.domain.model;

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

/**
 * In-app notification for a user.
 *
 * <p>See: especificacion_bpm.md section 11.6 (notificaciones) and
 * section 19.8 (in-app web only for the MVP — push to mobile is out of scope).
 */
@Document(collection = "notificaciones")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notificacion {

    @Id
    private String id;

    @Indexed
    @Field("usuario_id")
    private String usuarioId;

    private TipoNotificacion tipo;
    private String titulo;
    private String mensaje;

    @Field("tramite_id")
    private String tramiteId;

    private Boolean leida;

    @Indexed
    @CreatedDate
    @Field("created_at")
    private Instant createdAt;
}
