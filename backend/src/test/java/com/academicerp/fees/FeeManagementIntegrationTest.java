package com.academicerp.fees;

import com.academicerp.fees.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of Use Case 6.2 through the REST API against a real MySQL test database
 * (academic_erp_fees_test, rebuilt from database/01_schema.sql + 02_sample_data.sql).
 *
 * Sample data: domain 1 = M.Tech CSE (6 students), 2 = M.Tech ECE (5), 3 = iM.Tech CSE (7),
 * 4 = iM.Tech ECE (5), 5 = M.Sc Digital Society (0 students). 9 seed fee records.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FeeManagementIntegrationTest extends TestSupport {

    @Autowired JwtService jwtService;

    static String token;

    @BeforeEach
    void setUp() throws Exception {
        if (token == null) token = accountsToken();
    }

    // ---------------------------------------------------------------- 1. login
    @Test @Order(1)
    void t01_accountsEmployeeCanLogin() throws Exception {
        login(ACCOUNTS_EMAIL, ACCOUNTS_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.employee.department").value("ACCOUNTS"))
                .andExpect(jsonPath("$.employee.fullName").value("Suresh Kumar"));
        // case-insensitive email, and /me works with the token
        login("SURESH.KUMAR@erp.local", ACCOUNTS_PASSWORD).andExpect(status().isOk());
        get("/api/auth/me", token).andExpect(status().isOk()).andExpect(jsonPath("$.employeeCode").value("ACC001"));
    }

    @Test @Order(1)
    void t01b_wrongCredentialsRejected() throws Exception {
        login(ACCOUNTS_EMAIL, "wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        login("nobody@erp.local", "whatever").andExpect(status().isUnauthorized());
        login("not-an-email", "").andExpect(status().isBadRequest());
    }

    // ------------------------------------------------- 2. unauthorized employees
    @Test @Order(2)
    void t02_nonAccountsEmployeeCannotLogin() throws Exception {
        login(FACULTY_EMAIL, FACULTY_PASSWORD).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.token").doesNotExist());
        login("farah.khan@erp.local", FACULTY_PASSWORD).andExpect(status().isForbidden());
    }

    @Test @Order(2)
    void t02b_backendRejectsRequestsWithoutValidAccountsToken() throws Exception {
        int before = feeCount();
        // no token / garbage token -> 401
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/fees"))
                .andExpect(status().isUnauthorized());
        get("/api/fees", "not.a.jwt").andExpect(status().isUnauthorized());

        // A correctly signed token for a NON-accounts employee (id 3, ACADEMICS) is still refused (403):
        // authorization is enforced on the server, not only by the login screen.
        String facultyToken = jwtService.generateToken(3, FACULTY_EMAIL);
        get("/api/fees", facultyToken).andExpect(status().isForbidden());
        get("/api/students", facultyToken).andExpect(status().isForbidden());
        postJson("/api/fees/student", facultyToken,
                "{\"studentId\":1,\"category\":\"MESS\",\"description\":\"Sneaky\",\"amount\":10}")
                .andExpect(status().isForbidden());
        deleteReq("/api/fees/1", facultyToken).andExpect(status().isForbidden());
        assertThat(feeCount()).isEqualTo(before);
    }

    // -------------------------------------------------- 3. individual student fee
    @Test @Order(3)
    void t03_addFeeToIndividualStudent() throws Exception {
        int before = feeCount();
        JsonNode created = body(postJson("/api/fees/student", token,
                "{\"studentId\":7,\"category\":\"HOSTEL\",\"description\":\"Hostel Rent Semester 2\",\"amount\":32000.50}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentName").value("Karthik Nair"))
                .andExpect(jsonPath("$.rollNumber").value("ME2025001"))
                .andExpect(jsonPath("$.domainName").value("M.Tech ECE"))
                .andExpect(jsonPath("$.amount").value(32000.50))
                .andExpect(jsonPath("$.assignmentScope").value("INDIVIDUAL")));

        assertThat(feeCount()).isEqualTo(before + 1);
        // exactly one new row, and it belongs to student 7 only
        assertThat(count("select count(*) from fees where description = 'Hostel Rent Semester 2'")).isEqualTo(1);
        assertThat(count("select count(*) from fees where fee_id = ? and student_id = 7",
                created.get("id").asLong())).isEqualTo(1);
        // unknown student -> 404
        postJson("/api/fees/student", token,
                "{\"studentId\":9999,\"category\":\"HOSTEL\",\"description\":\"X\",\"amount\":10}")
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------- 4 + 5. domain-wide fee assignment
    @Test @Order(4)
    void t04_addFeeToEntireDomain_everyStudentGetsOneRecord() throws Exception {
        int before = feeCount();
        int domainStudents = count("select count(*) from students where domain_id = 3");
        assertThat(domainStudents).isEqualTo(7);

        postJson("/api/fees/domain", token,
                "{\"domainId\":3,\"category\":\"TUITION\",\"description\":\"Semester 2 Tuition Fee 2025-26\",\"amount\":110000}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.domainName").value("iM.Tech CSE"))
                .andExpect(jsonPath("$.totalStudents").value(7))
                .andExpect(jsonPath("$.createdCount").value(7))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andExpect(jsonPath("$.createdFees.length()").value(7));

        assertThat(feeCount()).isEqualTo(before + 7);
        // 5. every student in the domain has exactly one record of this fee ...
        List<Map<String, Object>> perStudent = jdbc.queryForList(
                "select s.student_id, count(f.fee_id) c from students s left join fees f " +
                "on f.student_id = s.student_id and f.description = 'Semester 2 Tuition Fee 2025-26' " +
                "and f.fee_category = 'TUITION' where s.domain_id = 3 group by s.student_id");
        assertThat(perStudent).hasSize(7).allSatisfy(r -> assertThat(((Number) r.get("c")).intValue()).isEqualTo(1));
        // ... with the right amount and scope, and no student of any other domain received it
        assertThat(count("select count(*) from fees where description = 'Semester 2 Tuition Fee 2025-26' " +
                "and amount = 110000.00 and assignment_scope = 'DOMAIN'")).isEqualTo(7);
        assertThat(count("select count(*) from fees f join students s on s.student_id = f.student_id " +
                "where f.description = 'Semester 2 Tuition Fee 2025-26' and s.domain_id <> 3")).isZero();
    }

    // --------------------------------------------------------- 6. view records
    @Test @Order(6)
    void t06_viewFeeRecords() throws Exception {
        JsonNode all = body(get("/api/fees", token).andExpect(status().isOk()));
        assertThat(all.size()).isEqualTo(feeCount());
        JsonNode first = all.get(0);
        for (String field : List.of("studentName", "rollNumber", "domainName", "description", "amount", "createdAt", "category"))
            assertThat(first.has(field)).as(field).isTrue();

        // single record + per-student view
        long id = first.get("id").asLong();
        get("/api/fees/" + id, token).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        get("/api/fees/999999", token).andExpect(status().isNotFound());
        JsonNode student2 = body(get("/api/fees?studentId=2", token).andExpect(status().isOk()));
        assertThat(student2.size()).isEqualTo(count("select count(*) from fees where student_id = 2"));
        student2.forEach(f -> assertThat(f.get("studentId").asInt()).isEqualTo(2));

        // supporting lookups
        get("/api/domains", token).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5));
        get("/api/students?domainId=1", token).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(6));
        get("/api/fees/summary", token).andExpect(status().isOk()).andExpect(jsonPath("$.totalRecords").value(feeCount()));
    }

    // ---------------------------------------------------- 7. search by name
    @Test @Order(7)
    void t07_searchByStudentName() throws Exception {
        JsonNode res = body(get("/api/fees?studentName=aarav", token).andExpect(status().isOk()));
        assertThat(res.size()).isEqualTo(count("select count(*) from fees f join students s using(student_id) " +
                "where s.student_name like '%Aarav%'")).isPositive();
        res.forEach(f -> assertThat(f.get("studentName").asText()).containsIgnoringCase("aarav"));
        assertThat(body(get("/api/fees?studentName=zzzz-nobody", token)).size()).isZero();
    }

    // ---------------------------------------------- 8. search by roll number
    @Test @Order(8)
    void t08_searchByRollNumber() throws Exception {
        JsonNode res = body(get("/api/fees?rollNumber=IMT2025004", token).andExpect(status().isOk()));
        assertThat(res.size()).isEqualTo(count("select count(*) from fees f join students s using(student_id) " +
                "where s.roll_number = 'IMT2025004'")).isPositive();
        res.forEach(f -> assertThat(f.get("rollNumber").asText()).isEqualTo("IMT2025004"));
    }

    // ------------------------------------------- 9. filter by domain & category
    @Test @Order(9)
    void t09_filterByDomainAndCategory() throws Exception {
        JsonNode byDomain = body(get("/api/fees?domainId=1", token).andExpect(status().isOk()));
        assertThat(byDomain.size()).isEqualTo(count("select count(*) from fees f join students s using(student_id) " +
                "where s.domain_id = 1")).isPositive();
        byDomain.forEach(f -> assertThat(f.get("domainName").asText()).isEqualTo("M.Tech CSE"));

        JsonNode byCat = body(get("/api/fees?category=TUITION", token).andExpect(status().isOk()));
        assertThat(byCat.size()).isEqualTo(count("select count(*) from fees where fee_category = 'TUITION'"));
        byCat.forEach(f -> assertThat(f.get("category").asText()).isEqualTo("TUITION"));

        JsonNode combined = body(get("/api/fees?domainId=3&category=TUITION", token));
        assertThat(combined.size()).isEqualTo(7);
        get("/api/fees?category=NOT_A_CATEGORY", token).andExpect(status().isBadRequest());
    }

    // --------------------------------------------------------------- 10. update
    @Test @Order(10)
    void t10_updateOnlyTheSelectedRecord() throws Exception {
        // pick one record created by the domain-wide assignment (7 siblings share the same description)
        long id = jdbc.queryForObject("select min(fee_id) from fees where description = 'Semester 2 Tuition Fee 2025-26'", Long.class);
        List<Map<String, Object>> othersBefore = jdbc.queryForList("select * from fees where fee_id <> ? order by fee_id", id);

        putJson("/api/fees/" + id, token,
                "{\"category\":\"TUITION\",\"description\":\"Semester 2 Tuition Fee 2025-26 (scholarship)\",\"amount\":55000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(55000))
                .andExpect(jsonPath("$.description").value("Semester 2 Tuition Fee 2025-26 (scholarship)"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        assertThat(jdbc.queryForObject("select amount from fees where fee_id = ?", java.math.BigDecimal.class, id))
                .isEqualByComparingTo("55000");
        // every other row in the table is byte-for-byte unchanged
        assertThat(jdbc.queryForList("select * from fees where fee_id <> ? order by fee_id", id)).isEqualTo(othersBefore);
        assertThat(count("select count(*) from fees where description = 'Semester 2 Tuition Fee 2025-26' and amount = 110000")).isEqualTo(6);

        putJson("/api/fees/999999", token, "{\"category\":\"TUITION\",\"description\":\"x\",\"amount\":1}")
                .andExpect(status().isNotFound());
    }

    // --------------------------------------------------------------- 11. delete
    @Test @Order(11)
    void t11_deleteOnlyTheSelectedRecord() throws Exception {
        long id = jdbc.queryForObject("select max(fee_id) from fees where description = 'Semester 2 Tuition Fee 2025-26'", Long.class);
        int before = feeCount();
        List<Map<String, Object>> othersBefore = jdbc.queryForList("select * from fees where fee_id <> ? order by fee_id", id);

        deleteReq("/api/fees/" + id, token).andExpect(status().isNoContent());

        assertThat(feeCount()).isEqualTo(before - 1);
        assertThat(jdbc.queryForList("select * from fees where fee_id <> ? order by fee_id", id)).isEqualTo(othersBefore);
        get("/api/fees/" + id, token).andExpect(status().isNotFound());
        deleteReq("/api/fees/" + id, token).andExpect(status().isNotFound());
        // the student and domain are untouched
        assertThat(count("select count(*) from students where domain_id = 3")).isEqualTo(7);
    }

    // ------------------------------------------------------- 12. invalid amounts
    @Test @Order(12)
    void t12_invalidAmountsAreRejected() throws Exception {
        int before = feeCount();
        for (String amount : List.of("0", "-500", "12.345", "1000000.01", "\"abc\"", "null")) {
            postJson("/api/fees/student", token,
                    "{\"studentId\":1,\"category\":\"MESS\",\"description\":\"Mess Fee\",\"amount\":" + amount + "}")
                    .andExpect(status().isBadRequest());
            postJson("/api/fees/domain", token,
                    "{\"domainId\":1,\"category\":\"MESS\",\"description\":\"Mess Fee\",\"amount\":" + amount + "}")
                    .andExpect(status().isBadRequest());
        }
        long anyId = jdbc.queryForObject("select min(fee_id) from fees", Long.class);
        putJson("/api/fees/" + anyId, token, "{\"category\":\"TUITION\",\"description\":\"x\",\"amount\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Fee amount must be greater than 0"));
        // other validation: blank description, missing category
        postJson("/api/fees/student", token, "{\"studentId\":1,\"category\":\"MESS\",\"description\":\"  \",\"amount\":5}")
                .andExpect(status().isBadRequest());
        postJson("/api/fees/student", token, "{\"studentId\":1,\"description\":\"Mess\",\"amount\":5}")
                .andExpect(status().isBadRequest());
        assertThat(feeCount()).isEqualTo(before);
    }

    // ------------------------------------------------- 13. duplicate assignments
    @Test @Order(13)
    void t13_duplicateFeeAssignmentsArePrevented() throws Exception {
        int before = feeCount();
        // individual duplicate of a seed record (student 2 already has this hostel fee) - also with
        // different case / extra spaces
        postJson("/api/fees/student", token,
                "{\"studentId\":2,\"category\":\"HOSTEL\",\"description\":\"Hostel Room Rent Semester 1 2025-26\",\"amount\":30000}")
                .andExpect(status().isConflict());
        postJson("/api/fees/student", token,
                "{\"studentId\":2,\"category\":\"HOSTEL\",\"description\":\"  hostel room rent   semester 1 2025-26 \",\"amount\":1}")
                .andExpect(status().isConflict());

        // whole domain already has it -> 409, nothing created
        postJson("/api/fees/domain", token,
                "{\"domainId\":1,\"category\":\"TUITION\",\"description\":\"Semester 1 Tuition Fee 2025-26\",\"amount\":125000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.length()").value(6));
        assertThat(feeCount()).isEqualTo(before);

        // partial overlap: student 8 (ME2025002) gets a fee individually, then a domain-wide fee with the same
        // category+description for M.Tech ECE is refused as a whole (all-or-nothing) ...
        postJson("/api/fees/student", token,
                "{\"studentId\":8,\"category\":\"LABORATORY\",\"description\":\"VLSI Lab Fee\",\"amount\":4000}")
                .andExpect(status().isCreated());
        postJson("/api/fees/domain", token,
                "{\"domainId\":2,\"category\":\"LABORATORY\",\"description\":\"VLSI Lab Fee\",\"amount\":4000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details[0]").value("ME2025002"));
        assertThat(count("select count(*) from fees where description = 'VLSI Lab Fee'")).isEqualTo(1);

        // ... unless the employee explicitly chooses to skip students who already have it
        postJson("/api/fees/domain", token,
                "{\"domainId\":2,\"category\":\"LABORATORY\",\"description\":\"VLSI Lab Fee\",\"amount\":4000,\"skipExisting\":true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdCount").value(4))
                .andExpect(jsonPath("$.skippedCount").value(1))
                .andExpect(jsonPath("$.skippedRollNumbers[0]").value("ME2025002"));
        assertThat(count("select count(*) from fees f join students s using(student_id) " +
                "where f.description = 'VLSI Lab Fee' and s.domain_id = 2")).isEqualTo(5);

        // update that would collide with another record of the same student -> 409
        long hostelId = jdbc.queryForObject("select fee_id from fees where student_id = 2 and fee_category = 'TUITION'", Long.class);
        putJson("/api/fees/" + hostelId, token,
                "{\"category\":\"HOSTEL\",\"description\":\"Hostel Room Rent Semester 1 2025-26\",\"amount\":1}")
                .andExpect(status().isConflict());
        // same category is allowed with a different description
        postJson("/api/fees/student", token,
                "{\"studentId\":2,\"category\":\"HOSTEL\",\"description\":\"Hostel Room Rent Semester 2 2025-26\",\"amount\":30000}")
                .andExpect(status().isCreated());
    }

    // --------------------------------------------------- 14. domain with no students
    @Test @Order(14)
    void t14_domainWithNoStudents() throws Exception {
        int before = feeCount();
        postJson("/api/fees/domain", token,
                "{\"domainId\":5,\"category\":\"TUITION\",\"description\":\"Semester 1 Tuition\",\"amount\":90000}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("has no students")));
        postJson("/api/fees/domain", token,
                "{\"domainId\":999,\"category\":\"TUITION\",\"description\":\"Semester 1 Tuition\",\"amount\":90000}")
                .andExpect(status().isNotFound());
        assertThat(feeCount()).isEqualTo(before);
    }
}
