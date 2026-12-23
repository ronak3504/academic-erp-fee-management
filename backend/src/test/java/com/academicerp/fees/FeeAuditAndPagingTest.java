package com.academicerp.fees;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Audit trail, server-side paging and unsupported media types. Sample data is reloaded before each test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql({"file:../database/01_schema.sql", "file:../database/02_sample_data.sql"})
class FeeAuditAndPagingTest extends TestSupport {

    String token;

    @BeforeEach
    void setUp() throws Exception { token = accountsToken(); }

    // ------------------------------------------------------------------ audit

    @Test
    void createUpdateAndDeleteAreAuditedWithActorAndSnapshots() throws Exception {
        long id = body(postJson("/api/fees/student", token,
                "{\"studentId\":7,\"category\":\"MESS\",\"description\":\"Mess Fee\",\"amount\":4000.10}")
                .andExpect(status().isCreated())).get("id").asLong();
        putJson("/api/fees/" + id, token, updateJson("MESS", "Mess Fee (revised)", "3500", 0)).andExpect(status().isOk());
        deleteReq("/api/fees/" + id, token).andExpect(status().isNoContent());

        List<Map<String, Object>> audit = auditOf(id);
        assertThat(audit).extracting(r -> r.get("action")).containsExactly("CREATE", "UPDATE", "DELETE");
        assertThat(audit).allSatisfy(r -> {
            assertThat(r.get("actor_email")).isEqualTo(ACCOUNTS_EMAIL);
            assertThat(r.get("created_at")).isNotNull();
        });

        assertThat(audit.get(0).get("before_snapshot")).isNull();
        JsonNode created = snapshot(audit.get(0), "after_snapshot");
        assertThat(created.get("rollNumber").asText()).isEqualTo("ME2025001");
        assertThat(created.get("amount").isTextual()).isTrue();          // exact decimal, not a JSON double
        assertThat(created.get("amount").asText()).isEqualTo("4000.10");

        assertThat(snapshot(audit.get(1), "before_snapshot")).isEqualTo(created);
        JsonNode updated = snapshot(audit.get(1), "after_snapshot");
        assertThat(updated.get("description").asText()).isEqualTo("Mess Fee (revised)");
        assertThat(updated.get("amount").asText()).isEqualTo("3500.00");

        assertThat(snapshot(audit.get(2), "before_snapshot")).isEqualTo(updated);
        assertThat(audit.get(2).get("after_snapshot")).isNull();
    }

    @Test
    void domainFeeWritesOneAuditRowPerStudent() throws Exception {
        postJson("/api/fees/domain", token,
                "{\"domainId\":3,\"category\":\"MESS\",\"description\":\"Mess Fee\",\"amount\":4000}")
                .andExpect(status().isCreated());
        assertThat(count("select count(*) from fee_audit a join fees f on f.fee_id = a.fee_id " +
                "where a.action = 'CREATE' and f.description = 'Mess Fee'")).isEqualTo(7);
    }

    @Test
    void rejectedAndUnchangedRequestsAreNotAudited() throws Exception {
        long id = 9;
        putJson("/api/fees/" + id, token, updateJson("EXAMINATION", "Supplementary Exam Fee", "2000", 0))
                .andExpect(status().isOk());                             // same values
        putJson("/api/fees/" + id, token, updateJson("EXAMINATION", "Supplementary Exam Fee", "-1", 0))
                .andExpect(status().isBadRequest());
        deleteReq("/api/fees/999999", token).andExpect(status().isNotFound());
        assertThat(count("select count(*) from fee_audit")).isZero();
    }

    // ----------------------------------------------------------------- paging

    @Test
    void feesArePagedOnTheServerWithTotalsOverAllMatches() throws Exception {
        BigDecimal total = jdbc.queryForObject("select sum(amount) from fees", BigDecimal.class);   // 9 seed records
        List<Long> ids = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode p = body(get("/api/fees?size=4&page=" + page, token).andExpect(status().isOk()));
            assertThat(p.get("content").size()).isEqualTo(page < 2 ? 4 : 1);
            assertThat(p.get("totalElements").asInt()).isEqualTo(9);
            assertThat(p.get("totalPages").asInt()).isEqualTo(3);
            assertThat(p.get("totalAmount").decimalValue()).isEqualByComparingTo(total);
            p.get("content").forEach(f -> ids.add(f.get("id").asLong()));
        }
        // no record is repeated or lost between pages, newest first
        assertThat(ids).isEqualTo(jdbc.queryForList(
                "select fee_id from fees order by created_at desc, fee_id desc", Long.class));

        // totals follow the filter; a page past the end is empty, as is a search without matches
        get("/api/fees?domainId=1&category=TUITION&size=2", token)
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalAmount").value(750000.00));
        get("/api/fees?page=50", token).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        get("/api/fees?studentName=nobody", token).andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    @Test
    void defaultPageSizeIs15AndInvalidPagingIsRejected() throws Exception {
        for (int domain : new int[]{1, 2, 3})
            postJson("/api/fees/domain", token, "{\"domainId\":" + domain
                    + ",\"category\":\"LIBRARY\",\"description\":\"Library Membership\",\"amount\":100}")
                    .andExpect(status().isCreated());
        get("/api/fees", token).andExpect(jsonPath("$.content.length()").value(15))
                .andExpect(jsonPath("$.totalElements").value(27)).andExpect(jsonPath("$.totalPages").value(2));
        for (String bad : List.of("page=-1", "size=0", "size=101", "size=abc"))
            get("/api/fees?" + bad, token).andExpect(status().isBadRequest());
        get("/api/fees?size=101", token)
                .andExpect(jsonPath("$.message").value("Page size must be between 1 and 100"));
    }

    @Test
    void dashboardReturnsTheSixNewestFees() throws Exception {
        JsonNode recent = body(get("/api/fees/summary", token).andExpect(status().isOk())).get("recentFees");
        List<Long> ids = new ArrayList<>();
        recent.forEach(f -> ids.add(f.get("id").asLong()));
        assertThat(ids).isEqualTo(jdbc.queryForList(
                "select fee_id from fees order by created_at desc, fee_id desc limit 6", Long.class));
    }

    // -------------------------------------------------------------------- 415

    @Test
    void unsupportedContentTypeReturns415() throws Exception {
        mvc.perform(post("/api/fees/student").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).content("studentId=1"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.message").value("Send the request body as application/json"));
    }

    private List<Map<String, Object>> auditOf(long feeId) {
        return jdbc.queryForList("select * from fee_audit where fee_id = ? order by audit_id", feeId);
    }

    private JsonNode snapshot(Map<String, Object> auditRow, String column) {
        return read((String) auditRow.get(column));
    }
}
