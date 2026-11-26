package com.parking_service.parking_service.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

class FlexiblePayloadArgumentResolverTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        FlexiblePayloadArgumentResolver resolver =
                new FlexiblePayloadArgumentResolver(new ObjectMapper(), validator);
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setCustomArgumentResolvers(resolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void bindsJsonAndFormEncodedAcrossPostAndPut() throws Exception {
        mockMvc.perform(post("/test/payload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice\",\"role\":\"admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.role").value("admin"));

        mockMvc.perform(put("/test/payload")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("name=Bob+Builder&role=manager"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bob Builder"))
                .andExpect(jsonPath("$.role").value("manager"));
    }

    @Test
    void enforcesBeanValidationOnFlexiblePayload() throws Exception {
        mockMvc.perform(post("/test/payload")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("name=&role=staff"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("name is required"));
    }

    @RestController
    static class DummyController {
        @PostMapping("/test/payload")
        public Map<String, Object> postPayload(@Valid @FlexiblePayload DummyReq req) {
            return Map.of("name", req.name(), "role", req.role());
        }

        @PutMapping("/test/payload")
        public Map<String, Object> putPayload(@Valid @FlexiblePayload DummyReq req) {
            return Map.of("name", req.name(), "role", req.role());
        }
    }

    record DummyReq(@NotBlank(message = "name is required") String name, String role) {
    }
}
