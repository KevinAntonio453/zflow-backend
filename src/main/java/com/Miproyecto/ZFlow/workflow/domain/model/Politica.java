package com.Miproyecto.ZFlow.workflow.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A workflow policy: a BPMN diagram plus its embedded activities.
 *
 * <p>See: especificacion_bpm.md section 11.3 (politicas) and section 15.3
 * (versionado de políticas — handled at the activity level for now).
 *
 * <p>Per section 19.2, when a policy is active it cannot be modified while
 * tramites are in progress.
 */
@Document(collection = "politicas")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Politica {

    @Id
    private String id;

    @Indexed
    private String nombre;

    private String descripcion;

    private EstadoPolitica estado;

    @Field("diagrama_bpmn")
    private String diagramaBpmn;

    @Field("creado_por")
    private String creadoPor;

    @Builder.Default
    private List<Actividad> actividades = new ArrayList<>();

    @CreatedDate
    @Field("created_at")
    private Instant createdAt;

    @LastModifiedDate
    @Field("updated_at")
    private Instant updatedAt;
}
