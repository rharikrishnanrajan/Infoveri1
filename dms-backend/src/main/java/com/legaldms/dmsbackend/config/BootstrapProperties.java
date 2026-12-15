package com.legaldms.dmsbackend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.bootstrap")
public record BootstrapProperties(@DefaultValue("") String adminEmail, @DefaultValue("") String adminPassword) {
}
