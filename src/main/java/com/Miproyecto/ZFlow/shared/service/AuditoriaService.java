package com.Miproyecto.ZFlow.shared.service;

import com.Miproyecto.ZFlow.shared.model.AccionAuditoria;
import com.Miproyecto.ZFlow.shared.model.Auditoria;
import com.Miproyecto.ZFlow.shared.model.TipoEntidadAuditoria;
import com.Miproyecto.ZFlow.shared.repository.AuditoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;

    public void registrar(AccionAuditoria accion, TipoEntidadAuditoria entidadTipo, String entidadId) {
        registrar(accion, entidadTipo, entidadId, null);
    }

    public void registrar(AccionAuditoria accion, TipoEntidadAuditoria entidadTipo, String entidadId, Map<String, Object> detalle) {
        String usuarioId = getUsuarioIdActual();
        String ip = getIpActual();

        Auditoria auditoria = Auditoria.builder()
                .usuarioId(usuarioId)
                .accion(accion)
                .entidadTipo(entidadTipo)
                .entidadId(entidadId)
                .detalle(detalle)
                .ip(ip)
                .createdAt(Instant.now())
                .build();

        auditoriaRepository.save(auditoria);
    }

    private String getUsuarioIdActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getPrincipal() instanceof String) ? (String) auth.getPrincipal() : "SYSTEM";
    }

    private String getIpActual() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs != null ? attrs.getRequest().getRemoteAddr() : "127.0.0.1";
    }
}
