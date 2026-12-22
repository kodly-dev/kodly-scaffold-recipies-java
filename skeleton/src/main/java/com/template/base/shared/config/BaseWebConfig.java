package com.template.base.shared.config;

import java.net.URI;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Only exact configured browser origins may send credentials. Include public proxy origins. */
@Configuration
public class BaseWebConfig implements WebMvcConfigurer {

  public static final String REQUEST_ID_HEADER = "X-Request-Id";

  private final String[] webOrigins;

  /** Reads a comma-separated allowlist supplied by the runtime. */
  public BaseWebConfig(@Value("${APP_WEB_ORIGINS:}") String origins) {
    webOrigins = Arrays.stream(origins.split(","))
        .map(String::strip)
        .filter(origin -> !origin.isEmpty())
        .map(BaseWebConfig::webOrigin)
        .distinct()
        .toArray(String[]::new);
  }

  private static String webOrigin(String value) {
    try {
      URI uri = URI.create(value);
      if (("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
          && uri.getHost() != null && uri.getRawUserInfo() == null && uri.getRawPath()
              .isEmpty()
          && uri.getRawQuery() == null && uri.getRawFragment() == null
          && uri.getPort() != 0 && uri.getPort() <= 65535 && !value.endsWith(":")) {
        int defaultPort = "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        return uri.getPort() == defaultPort ? uri.getScheme() + "://" + uri.getHost() : value;
      }
    } catch (IllegalArgumentException ignored) {
      // Never echo a malformed setting that could contain credentials.
    }
    throw new IllegalArgumentException(
        "APP_WEB_ORIGINS requires exact HTTP(S) origins without paths");
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry.addMapping("/**")
        .allowedOrigins(webOrigins)
        .allowedMethods("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        .allowedHeaders("*")
        .exposedHeaders(REQUEST_ID_HEADER)
        .allowCredentials(true)
        .maxAge(3600);
  }
}
