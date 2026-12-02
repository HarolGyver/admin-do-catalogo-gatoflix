package com.fullcycle.admin.catalogo.infrastructure.configuration;

import com.fullcycle.admin.catalogo.infrastructure.configuration.properties.google.GoogleCloudProperties;
import com.fullcycle.admin.catalogo.infrastructure.configuration.properties.google.GoogleStorageProperties;
import com.google.api.gax.retrying.RetrySettings;
import com.google.auth.Credentials;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.http.HttpTransportOptions;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Base64;

@Configuration
@ConditionalOnProperty(prefix = "google.cloud.storage", name = "enabled", havingValue = "true")
public class GoogleCloudConfig {

    @Bean
    public Credentials credentials(final GoogleCloudProperties props) throws IOException {
        final var jsonBin = Base64.getDecoder().decode(props.getCredentials());
        try (final var stream = new ByteArrayInputStream(jsonBin)) {
            return GoogleCredentials.fromStream(stream);
        }
    }

    @Bean
    public Storage storage(
            final Credentials credentials,
            final GoogleCloudProperties cloudConfig,
            final GoogleStorageProperties storageConfig
    ) {
        final var transportOptions = HttpTransportOptions.newBuilder()
                .setConnectTimeout(storageConfig.getConnectTimeout())
                .setReadTimeout(storageConfig.getReadTimeout())
                .build();

        final var retry = RetrySettings.newBuilder()
                .setInitialRetryDelayDuration(Duration.ofMillis(storageConfig.getRetryDelay()))
                .setMaxRetryDelayDuration(Duration.ofMillis(storageConfig.getRetryMaxDelay()))
                .setMaxAttempts(storageConfig.getRetryMaxAttempts())
                .setRetryDelayMultiplier(storageConfig.getRetryMultiplier())
                .build();

        return StorageOptions.newBuilder()
                .setCredentials(credentials)
                .setProjectId(cloudConfig.getProjectId())
                .setTransportOptions(transportOptions)
                .setRetrySettings(retry)
                .build()
                .getService();
    }
}
