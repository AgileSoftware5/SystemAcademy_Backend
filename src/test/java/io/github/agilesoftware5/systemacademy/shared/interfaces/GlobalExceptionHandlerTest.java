package io.github.agilesoftware5.systemacademy.shared.interfaces;

import io.github.agilesoftware5.systemacademy.shared.interfaces.rest.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class Probe {
        @GetMapping("/probe/{id}")
        String byId(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping("/probe")
        String needsParam(@RequestParam String q) {
            return q;
        }

        @PostMapping(value = "/probe", consumes = "application/json")
        String json(@RequestBody java.util.Map<String, String> body) {
            return "ok";
        }

        @GetMapping("/probe/boom")
        String boom() {
            throw new IllegalStateException("fallo interno");
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe()).setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void aMalformedUuidInThePathIs400NotAServerError() throws Exception {
        mvc.perform(get("/probe/no-es-uuid")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void aMissingRequiredParameterIs400() throws Exception {
        mvc.perform(get("/probe")).andExpect(status().isBadRequest());
    }

    @Test
    void anUnsupportedMethodIs405() throws Exception {
        mvc.perform(delete("/probe/" + UUID.randomUUID())).andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void anUnsupportedMediaTypeIs415() throws Exception {
        mvc.perform(post("/probe").contentType(MediaType.TEXT_PLAIN).content("x")).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void anUnexpectedFailureIsStillA500WithoutLeakingDetails() throws Exception {
        mvc.perform(get("/probe/boom")).andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("UNEXPECTED"))
                .andExpect(jsonPath("$.message").value("Ocurrió un error inesperado"));
    }
}
