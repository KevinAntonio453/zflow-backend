package com.Miproyecto.ZFlow.workflow.infrastructure.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@Slf4j
public class CacheConfig {

    private final CacheManager cacheManager;

    public CacheConfig(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @Scheduled(fixedRate = 60000) // Clear every 1 minute
    public void evictPrioridadesCache() {
        var cache = cacheManager.getCache("prioridades");
        if (cache != null) {
            log.debug("Evicting 'prioridades' cache");
            cache.clear();
        }
    }
}
