package com.Miproyecto.ZFlow.auth.domain.model;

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
 * Application user.
 *
 * <p>See: especificacion_bpm.md section 11.1 (usuarios).
 *
 * <p>The {@code id} is stored as a Mongo ObjectId in the database and exposed
 * as a String in the Java API. {@code passwordHash} holds the bcrypt hash
 * (see {@code planificacion.md} 3.2 — auth application service).
 */
@Document(collection = "usuarios")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Usuario {

    @Id
    private String id;

    private String nombre;

    @Indexed(unique = true)
    private String email;

    @Field("password_hash")
    private String passwordHash;

    private Rol rol;

    @Field("departamento_id")
    private String departamentoId;

    private Boolean activo;

    @CreatedDate
    @Field("created_at")
    private Instant createdAt;
}
