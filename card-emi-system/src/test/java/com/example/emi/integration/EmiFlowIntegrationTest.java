package com.example.emi.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Whole application, real security, real (in-memory H2) database, real JWTs.
 * One scenario, run in order, using the seeded dev users (admin, customer1, customer2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class EmiFlowIntegrationTest {

    @Autowired MockMvc mvc;

    private String login(String user, String password) throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void fullFlowWithSecurityPaymentsOverdueReportsAndForeclosure() throws Exception {
        // health is public, everything else needs a token
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/emi/plans/1/schedule")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"customer1\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());

        String customer1 = login("customer1", "customer123");
        String customer2 = login("customer2", "customer123");
        String admin = login("admin", "admin123");

        // customer1 creates a plan on their own account
        String plan = mvc.perform(post("/emi/plans").header("Authorization", bearer(customer1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":1,\"amount\":12000.00,\"tenureMonths\":6}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.installments.length()").value(6))
                .andReturn().getResponse().getContentAsString();
        long planId = ((Number) JsonPath.read(plan, "$.planId")).longValue();
        long inst1 = ((Number) JsonPath.read(plan, "$.installments[0].installmentId")).longValue();
        long inst2 = ((Number) JsonPath.read(plan, "$.installments[1].installmentId")).longValue();
        long inst3 = ((Number) JsonPath.read(plan, "$.installments[2].installmentId")).longValue();

        // ownership: owner yes, other customer no
        mvc.perform(get("/emi/plans/" + planId + "/schedule").header("Authorization", bearer(customer1)))
                .andExpect(status().isOk());
        mvc.perform(get("/emi/plans/" + planId + "/schedule").header("Authorization", bearer(customer2)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/emi/plans").header("Authorization", bearer(customer2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":1,\"amount\":5000.00,\"tenureMonths\":6}"))
                .andExpect(status().isForbidden());

        // pay instalment 1; the same key again is a replay, not a second payment
        mvc.perform(post("/emi/installments/" + inst1 + "/pay").header("Authorization", bearer(customer1))
                        .header("Idempotency-Key", "it-pay-1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replayed").value(false))
                .andExpect(jsonPath("$.installmentStatus").value("PAID"));
        mvc.perform(post("/emi/installments/" + inst1 + "/pay").header("Authorization", bearer(customer1))
                        .header("Idempotency-Key", "it-pay-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true));

        // out of order is refused
        mvc.perform(post("/emi/installments/" + inst3 + "/pay").header("Authorization", bearer(customer1))
                        .header("Idempotency-Key", "it-pay-3"))
                .andExpect(status().isConflict());

        // reports and jobs are ADMIN only
        mvc.perform(get("/admin/reports/outstanding").header("Authorization", bearer(customer1)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports/outstanding").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());

        // overdue job (far-future date) marks the remaining instalments overdue
        mvc.perform(post("/admin/jobs/overdue?asOf=2099-01-01").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedOverdue").value(greaterThanOrEqualTo(5)));
        mvc.perform(get("/admin/reports/overdue").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerName").value("Test Customer"));
        mvc.perform(get("/admin/reports/top-defaulters").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rank").value(1));

        // pay the (now overdue) instalment 2, then foreclose the rest
        mvc.perform(post("/emi/installments/" + inst2 + "/pay").header("Authorization", bearer(customer1))
                        .header("Idempotency-Key", "it-pay-2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.installmentStatus").value("PAID"));
        mvc.perform(get("/emi/plans/" + planId + "/foreclosure-quote").header("Authorization", bearer(customer1)))
                .andExpect(status().isOk());
        mvc.perform(post("/emi/plans/" + planId + "/foreclose").header("Authorization", bearer(customer1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planStatus").value("FORECLOSED"));
        mvc.perform(post("/emi/plans/" + planId + "/foreclose").header("Authorization", bearer(customer1)))
                .andExpect(status().isConflict());

        mvc.perform(get("/admin/reports/monthly-collections").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].payments").value(greaterThanOrEqualTo(2)));
    }
}
