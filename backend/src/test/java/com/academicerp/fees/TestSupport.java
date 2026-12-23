package com.academicerp.fees;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Shared helpers for the integration tests. Every test class starts from a freshly loaded sample database. */
@Sql(scripts = {"file:../database/01_schema.sql", "file:../database/02_sample_data.sql"},
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
abstract class TestSupport {

    static final String ACCOUNTS_EMAIL = "suresh.kumar@erp.local";
    static final String ACCOUNTS_PASSWORD = "Accounts@123";
    static final String FACULTY_EMAIL = "ramesh.iyer@erp.local";
    static final String FACULTY_PASSWORD = "Faculty@123";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired JdbcTemplate jdbc;

    String accountsToken() throws Exception {
        return login(ACCOUNTS_EMAIL, ACCOUNTS_PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString().transform(this::read).get("token").asText();
    }

    ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    ResultActions get(String url, String token) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
                .header("Authorization", "Bearer " + token));
    }

    ResultActions postJson(String url, String token, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions putJson(String url, String token, String json) throws Exception {
        return mvc.perform(put(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions deleteReq(String url, String token) throws Exception {
        return mvc.perform(delete(url).header("Authorization", "Bearer " + token));
    }

    JsonNode body(ResultActions r) throws Exception {
        return read(r.andReturn().getResponse().getContentAsString());
    }

    JsonNode read(String s) {
        try { return om.readTree(s); } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** PUT body for a fee update based on the given version. */
    static String updateJson(String category, String description, String amount, long version) {
        return "{\"category\":\"" + category + "\",\"description\":\"" + description + "\",\"amount\":" + amount
                + ",\"version\":" + version + "}";
    }

    long version(long feeId) {
        return jdbc.queryForObject("select version from fees where fee_id = ?", Long.class, feeId);
    }

    int feeCount() {
        return jdbc.queryForObject("select count(*) from fees", Integer.class);
    }

    int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }
}
