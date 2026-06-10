package com.Miproyecto.ZFlow.auth.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

/**
 * Government department that groups {@link Usuario} entities.
 *
 * <p>See: especificacion_bpm.md section 11.2 (departamentos).
 *
 * <p>Used as routing target for activities with
 * {@code responsableTipo = DEPARTAMENTO}.
 */
@Document(collection = "departamentos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Departamento {

    @Id
    private String id;

    private String nombre;
    private String descripcion;

    @Field("jefe_id")
    private String jefeId;

    private Boolean activo;

    @CreatedDate
    @Field("created_at")
    private Instant createdAt;
}
