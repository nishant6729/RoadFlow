package com.roadflow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * (F) Audit is read-only over HTTP: no endpoint accepts a write to an audit
 * row. A PUT/DELETE/POST to /api/audit/** must be rejected with 405 (no
 * handler exists), while the GET trail keeps working. The repository itself
 * also exposes no delete/update methods (it extends the plain Repository
 * marker, not JpaRepository), so there is no code path that can mutate rows.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:roadflow-audit;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.globally_quoted_identifiers=true"
})
class AuditReadOnlyTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "admin@roadflow.in", roles = "ADMIN")
    void putToAuditReturnsMethodNotAllowed() throws Exception {
        mockMvc.perform(put("/api/audit/RFI/1")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithMockUser(username = "admin@roadflow.in", roles = "ADMIN")
    void deleteToAuditReturnsMethodNotAllowed() throws Exception {
        mockMvc.perform(delete("/api/audit/RFI/1"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithMockUser(username = "admin@roadflow.in", roles = "ADMIN")
    void postToAuditReturnsMethodNotAllowed() throws Exception {
        mockMvc.perform(post("/api/audit/RFI/1")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithMockUser(username = "admin@roadflow.in", roles = "ADMIN")
    void getAuditStillWorks() throws Exception {
        mockMvc.perform(get("/api/audit/RFI/1"))
                .andExpect(status().isOk());
    }
}
