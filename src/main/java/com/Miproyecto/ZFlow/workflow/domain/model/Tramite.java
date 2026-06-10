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
 * An instance of a workflow running for a client.
 *
 * <p>See: especificacion_bpm.md section 11.4 (tramites).
 *
 * <p>Per RN-15 a tramite's {@code politicaId} always points to the same
 * policy without snapshotting; an active policy cannot be modified while
 * tramites reference it.
 */
@Document(collection = "tramites")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tramite {

    @Id
    private String id;

    @Indexed
    @Field("politica_id")
    private String politicaId;

    @Indexed
    @Field("cliente_id")
    private String clienteId;

    private EstadoTramite estado;

    @Field("paso_actual")
    @Builder.Default
    private List<String> pasoActual = new ArrayList<>();

    @Field("s3_bucket")
    private String s3Bucket;

    @Builder.Default
    private List<HistorialPaso> historial = new ArrayList<>();

    @CreatedDate
    @Field("created_at")
    private Instant createdAt;

    @LastModifiedDate
    @Field("updated_at")
    private Instant updatedAt;
}
