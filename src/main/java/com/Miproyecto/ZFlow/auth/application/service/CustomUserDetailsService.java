package com.Miproyecto.ZFlow.auth.application.service;

import com.Miproyecto.ZFlow.auth.domain.model.Usuario;
import com.Miproyecto.ZFlow.auth.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Spring Security {@link UserDetailsService} backed by MongoDB.
 *
 * <p>Loads a {@link Usuario} by email and converts it to a {@link User}
 * with one authority per role ({@code ROLE_ADMIN}, {@code ROLE_FUNCIONARIO},
 * etc.). Disabled users ({@code activo=false}) are still loadable so the
 * login flow can reject them with a clear message; in a future paso
 * we can short-circuit disabled accounts here.
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario u = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
        return User.withUsername(u.getEmail())
            .password(u.getPasswordHash())
            .authorities(toAuthorities(u))
            .disabled(!Boolean.TRUE.equals(u.getActivo()))
            .build();
    }

    private List<SimpleGrantedAuthority> toAuthorities(Usuario u) {
        return List.of(new SimpleGrantedAuthority("ROLE_" + u.getRol().name()));
    }
}
