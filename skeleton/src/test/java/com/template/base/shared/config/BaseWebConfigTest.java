package com.template.base.shared.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class BaseWebConfigTest {

  @TestConfiguration(proxyBeanMethods = false)
  @EnableWebMvc
  @RestController
  static class Example {
    @GetMapping("/sample")
    String sample() {
      return "ok";
    }
  }

  @Test
  void onlyListedOriginsCanPreflightAndReadCredentialedResponses() throws Exception {
    try (var context = server("https://web.example.test:443, http://localhost:4211")) {
      MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
      mvc.perform(options("/sample")
              .header("Origin", "http://localhost:4211")
              .header("Access-Control-Request-Method", "GET")
              .header("Access-Control-Request-Headers", "X-CSRF-Token"))
          .andExpect(status().isOk())
          .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4211"))
          .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
      mvc.perform(get("/sample").header("Origin", "https://web.example.test"))
          .andExpect(status().isOk())
          .andExpect(header().string("Access-Control-Allow-Origin", "https://web.example.test"))
          .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
      mvc.perform(get("/sample").header("Origin", "https://web.example.test.evil.test"))
          .andExpect(status().isForbidden())
          .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
  }

  @Test
  void emptyConfigurationStillAllowsSameOrigin() throws Exception {
    try (var context = server("")) {
      MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
      mvc.perform(get("/sample")).andExpect(status().isOk());
      mvc.perform(options("/sample")
              .header("Origin", "https://web.example.test")
              .header("Access-Control-Request-Method", "GET"))
          .andExpect(status().isForbidden())
          .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"*", "https://*.example.test", "null", "host", "https://name@host",
      "https://host/", "https://host/path", "https://host?val=1", "https://host#part", "ftp://host",
      "https://host:99999"})
  void rejectsNonOrigins(String origin) {
    assertThatThrownBy(() -> new BaseWebConfig(origin))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static AnnotationConfigWebApplicationContext server(String origins) {
    var context = new AnnotationConfigWebApplicationContext();
    context.setServletContext(new MockServletContext());
    TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
        "APP_WEB_ORIGINS=" + origins);
    context.register(BaseWebConfig.class, Example.class);
    context.refresh();
    return context;
  }
}
