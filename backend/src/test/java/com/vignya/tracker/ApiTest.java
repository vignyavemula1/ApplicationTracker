package com.vignya.tracker;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/** Full-stack API tests (real security, real database: in-memory H2). */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private static final String VALID = """
            {"company":"Apple","role":"Junior Fullstack Engineer","location":"Hyderabad",
             "status":"APPLIED","resumeUsed":"Apple ETS"}
            """;

    private String register(String name, String email) throws Exception {
        String body = json.writeValueAsString(java.util.Map.of("name", name, "email", email, "password", "secret-pass-1"));
        String res = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(res).get("token").asText();
    }

    @Test
    void apiNeedsLogin() throws Exception {
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void registerLoginAndMe() throws Exception {
        register("Asha", "Asha@Example.com");

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" asha@example.com \",\"password\":\"secret-pass-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("Asha"));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is incorrect."));
    }

    @Test
    void duplicateEmailIs409AndShortPasswordIs400() throws Exception {
        register("Asha", "asha@example.com");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other\",\"email\":\"ASHA@example.com\",\"password\":\"another-pass\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ravi\",\"email\":\"ravi@example.com\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").value("Password must be 8 to 72 characters"));
    }

    @Test
    void createListUpdateDelete() throws Exception {
        String token = register("Asha", "asha@example.com");

        String location = mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company").value("Apple"))
                .andExpect(jsonPath("$.appliedDate").isNotEmpty())
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(patch(location + "/status").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"INTERVIEW\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INTERVIEW"));

        mvc.perform(get("/api/applications/stats").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.byStatus.INTERVIEW").value(1));

        mvc.perform(delete(location).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isNoContent());
        mvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isNotFound());
    }

    @Test
    void usersCannotSeeOrTouchEachOthersApplications() throws Exception {
        String asha = register("Asha", "asha@example.com");
        String ravi = register("Ravi", "ravi@example.com");

        String location = mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, asha)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, ravi))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, ravi)).andExpect(status().isNotFound());
        mvc.perform(put(location).header(HttpHeaders.AUTHORIZATION, ravi)
                .contentType(MediaType.APPLICATION_JSON).content(VALID)).andExpect(status().isNotFound());
        mvc.perform(delete(location).header(HttpHeaders.AUTHORIZATION, ravi)).andExpect(status().isNotFound());

        mvc.perform(get(location).header(HttpHeaders.AUTHORIZATION, asha)).andExpect(status().isOk());
    }

    @Test
    void validationErrors() throws Exception {
        String token = register("Asha", "asha@example.com");
        mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"Java Developer\",\"status\":\"TODO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.company").value("Company is required"));
        mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"X\",\"role\":\"Y\",\"status\":\"APPLIED\",\"appliedDate\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.appliedDate").value("Applied date cannot be in the future"));
    }

    @Test
    void importIsAllOrNothing() throws Exception {
        String token = register("Asha", "asha@example.com");
        String good = """
                [{"id":7,"company":"Optum","role":"Software Engineer","status":"APPLIED","appliedDate":"2026-11-20",
                  "createdAt":"2026-11-20T10:00:00"},
                 {"company":"Cisco","role":"Intern","status":"TODO","deadline":"2026-12-20"}]
                """;
        mvc.perform(post("/api/applications/import").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imported").value(2));

        String bad = """
                [{"company":"Ok","role":"Ok","status":"TODO"},{"role":"No company","status":"TODO"}]
                """;
        mvc.perform(post("/api/applications/import").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Row 2: Company is required"));

        mvc.perform(get("/api/applications").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void deleteAccountRemovesEverything() throws Exception {
        String token = register("Asha", "asha@example.com");
        mvc.perform(post("/api/applications").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(VALID)).andExpect(status().isCreated());

        mvc.perform(delete("/api/auth/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@example.com\",\"password\":\"secret-pass-1\"}"))
                .andExpect(status().isUnauthorized());
        // The email can be used again.
        register("Asha", "asha@example.com");
    }

    @Test
    void repeatedWrongPasswordsAreBlocked() throws Exception {
        register("Asha", "asha@example.com");
        String wrong = "{\"email\":\"asha@example.com\",\"password\":\"wrong-password\"}";
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@example.com\",\"password\":\"secret-pass-1\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
