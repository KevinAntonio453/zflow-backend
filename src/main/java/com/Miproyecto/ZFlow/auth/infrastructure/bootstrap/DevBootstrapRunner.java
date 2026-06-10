package com.Miproyecto.ZFlow.auth.infrastructure.bootstrap;

import com.Miproyecto.ZFlow.auth.domain.model.Departamento;
import com.Miproyecto.ZFlow.auth.domain.model.Rol;
import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.DepartamentoRepository;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Dev-only bootstrap that seeds a default admin user and demo users/departments on first run.
 */
@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DevBootstrapRunner implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${zflow.bootstrap.admin.enabled:true}")
    private boolean enabled;

    @Value("${zflow.bootstrap.admin.email}")
    private String email;

    @Value("${zflow.bootstrap.admin.password}")
    private String password;

    @Override
    public void run(String... args) {
        if (!enabled) {
            log.debug("Dev bootstrap admin disabled by property");
            return;
        }

        // 1. Seed Department "Crédito"
        Departamento creditoDept = departamentoRepository.findById("dpto-credito")
            .orElseGet(() -> departamentoRepository.findByNombre("Crédito")
                .orElseGet(() -> {
                    Departamento d = Departamento.builder()
                        .id("dpto-credito")
                        .nombre("Crédito")
                        .descripcion("Departamento de análisis y aprobación de crédito")
                        .activo(true)
                        .build();
                    log.info("Dev bootstrap: creating department 'Crédito'");
                    return departamentoRepository.save(d);
                }));

        // 2. Seed Admin
        if (usuarioRepository.findByRol(Rol.ADMIN).stream()
                .noneMatch(u -> Boolean.TRUE.equals(u.getActivo()))) {
            String normalizedEmail = email.trim().toLowerCase();
            Usuario admin = usuarioRepository.findByEmail(normalizedEmail)
                .orElseGet(() -> Usuario.builder()
                    .nombre("Admin")
                    .email(normalizedEmail)
                    .rol(Rol.ADMIN)
                    .activo(true)
                    .build());
            admin.setPasswordHash(passwordEncoder.encode(password));
            admin.setRol(Rol.ADMIN);
            admin.setActivo(true);
            usuarioRepository.save(admin);
            log.warn("Dev bootstrap: created/reset admin user {} (change password in production!)", normalizedEmail);
        }

        // 3. Seed Cliente (cliente@zflow.com / Cliente1234!)
        String clienteEmail = "cliente@zflow.com";
        if (usuarioRepository.findByEmail(clienteEmail).isEmpty()) {
            Usuario cliente = Usuario.builder()
                .nombre("Cliente")
                .email(clienteEmail)
                .passwordHash(passwordEncoder.encode("Cliente1234!"))
                .rol(Rol.CLIENTE)
                .activo(true)
                .build();
            usuarioRepository.save(cliente);
            log.warn("Dev bootstrap: created client user {}", clienteEmail);
        }

        // 4. Seed Analista (analista@zflow.com / Analista1234!)
        String analistaEmail = "analista@zflow.com";
        if (usuarioRepository.findByEmail(analistaEmail).isEmpty()) {
            Usuario analista = Usuario.builder()
                .nombre("Analista")
                .email(analistaEmail)
                .passwordHash(passwordEncoder.encode("Analista1234!"))
                .rol(Rol.FUNCIONARIO)
                .departamentoId(creditoDept.getId())
                .activo(true)
                .build();
            usuarioRepository.save(analista);
            log.warn("Dev bootstrap: created analista user {}", analistaEmail);
        }

        // 5. Seed Directora (directora@zflow.com / Directora1234!)
        String directoraEmail = "directora@zflow.com";
        if (usuarioRepository.findByEmail(directoraEmail).isEmpty()) {
            Usuario directora = Usuario.builder()
                .nombre("Directora")
                .email(directoraEmail)
                .passwordHash(passwordEncoder.encode("Directora1234!"))
                .rol(Rol.JEFE)
                .departamentoId(creditoDept.getId())
                .activo(true)
                .build();
            usuarioRepository.save(directora);
            log.warn("Dev bootstrap: created directora user {}", directoraEmail);
        }
    }
}
