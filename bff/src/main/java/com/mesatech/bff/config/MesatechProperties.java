package com.mesatech.bff.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "mesatech")
public record MesatechProperties(Security security, Services services) {

    public record Security(String tenantId, String issuer, String jwkSetUri,
                           List<String> audiences, String rolPorDefecto) {}

    public record Services(String solicitudesUrl, String catalogoUrl) {}
}
