/*
  Paradigm sample · Backend layers · Configuration layer (*Props / *Config)
  Related design: spec-libci-arch + architecture
  Nature: real reference code snippet (app.xxx is a placeholder configuration name)
  Key points:
  - Typed configuration = record + @ConfigurationProperties(prefix, ignoreUnknownFields = false); defaults go in .yml,
    no scattered @Value injection (red line 6)
  - @Validated validates the configuration; constructor injection; @Value is forbidden
*/
package

{{basePackage}}.{{appModule}}.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties(prefix = "app.xxx", ignoreUnknownFields = false)
public record XxxProps(
        @NotNull Integer tokenExpireSeconds,
        @NotNull String defaultVisibility
) {
}
