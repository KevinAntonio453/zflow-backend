package com.Miproyecto.ZFlow.notificaciones.infrastructure.controller;

import com.Miproyecto.ZFlow.notificaciones.application.service.NotificacionService;
import com.Miproyecto.ZFlow.notificaciones.domain.model.Notificacion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notificaciones")
@RequiredArgsConstructor
@Slf4j
public class NotificacionController {

    private final NotificacionService notificacionService;

    /**
     * Retorna el historial de notificaciones paginado del usuario autenticado.
     */
    @GetMapping
    public ResponseEntity<Page<Notificacion>> list(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication auth
    ) {
        String userId = (String) auth.getPrincipal();
        log.info("Listando notificaciones paginadas para usuarioId={}", userId);
        return ResponseEntity.ok(notificacionService.obtenerPaginadas(userId, pageable));
    }

    /**
     * Retorna el número de notificaciones no leídas para el badge del usuario autenticado.
     */
    @GetMapping("/no-leidas/count")
    public ResponseEntity<Long> countNoLeidas(Authentication auth) {
        String userId = (String) auth.getPrincipal();
        log.info("Obteniendo conteo de no leídas para usuarioId={}", userId);
        return ResponseEntity.ok(notificacionService.obtenerNoLeidasCount(userId));
    }

    /**
     * Marca una notificación específica como leída.
     */
    @PatchMapping("/{id}/leer")
    public ResponseEntity<Notificacion> leer(
            @PathVariable String id,
            Authentication auth
    ) {
        String userId = (String) auth.getPrincipal();
        log.info("Request para marcar como leída notificación id={} por usuarioId={}", id, userId);
        return ResponseEntity.ok(notificacionService.marcarComoLeida(id, userId));
    }

    /**
     * Marca todas las notificaciones del usuario como leídas.
     */
    @PatchMapping("/leer-todas")
    public ResponseEntity<Void> leerTodas(Authentication auth) {
        String userId = (String) auth.getPrincipal();
        log.info("Request para marcar todas como leídas para usuarioId={}", userId);
        notificacionService.marcarTodasComoLeidas(userId);
        return ResponseEntity.noContent().build();
    }
}
