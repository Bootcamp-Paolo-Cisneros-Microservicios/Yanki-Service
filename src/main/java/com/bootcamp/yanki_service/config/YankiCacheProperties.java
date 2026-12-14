package com.bootcamp.yanki_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "yanki.cache")
public record YankiCacheProperties(
        @DefaultValue("10m") Duration walletTtl
) {
}
