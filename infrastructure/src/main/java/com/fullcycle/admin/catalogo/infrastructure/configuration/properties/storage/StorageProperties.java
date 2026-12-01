package com.fullcycle.admin.catalogo.infrastructure.configuration.properties.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "storage.catalogo-videos")
public class StorageProperties {

    private String locationPattern = "videoId-{videoId}";
    private String filenamePattern = "type-{type}";

    public String getLocationPattern() {
        return locationPattern;
    }

    public void setLocationPattern(final String locationPattern) {
        this.locationPattern = locationPattern;
    }

    public String getFilenamePattern() {
        return filenamePattern;
    }

    public void setFilenamePattern(final String filenamePattern) {
        this.filenamePattern = filenamePattern;
    }
}
