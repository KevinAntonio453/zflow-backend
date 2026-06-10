package com.Miproyecto.ZFlow.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Enables Spring Data MongoDB auditing.
 *
 * <p>With this on, fields annotated with {@code @CreatedDate} and
 * {@code @LastModifiedDate} in any {@code @Document} class are populated
 * automatically on save (the default {@code DateTimeProvider} returns
 * the current instant). A separate
 * {@link org.springframework.data.domain.AuditorAware} bean can be added
 * in Paso 6 to populate the {@code @CreatedBy}/{@code @LastModifiedBy}
 * fields from the security context.
 *
 * @see <a href="planificacion.md">planificacion.md</a> section 3.2 (shared/config)
 */
@Configuration
@EnableMongoAuditing
public class MongoConfig {
}
