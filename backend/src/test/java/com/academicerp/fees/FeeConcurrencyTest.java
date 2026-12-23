package com.academicerp.fees;

import com.academicerp.fees.repository.FeeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Conflicting changes to the same data, using real concurrent MySQL transactions. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql({"file:../database/01_schema.sql", "file:../database/02_sample_data.sql"})
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class FeeConcurrencyTest extends TestSupport {

    static final long FEE_ID = 9;                       // seed record: Supplementary Exam Fee, 2000.00
    static final String STALE = "This fee record was changed by someone else since you opened it. Reload it and try again.";

    @MockitoSpyBean FeeRepository feeRepository;
    @Autowired DataSource dataSource;

    final ExecutorService pool = Executors.newFixedThreadPool(2);
    String token;

    @BeforeEach
    void setUp() throws Exception { token = accountsToken(); }

    @AfterEach
    void tearDown() { pool.shutdownNow(); }

    @Test
    void secondEditBasedOnAnOldVersionIsRejected() throws Exception {
        long opened = version(FEE_ID);                  // both employees open the edit form
        putJson("/api/fees/" + FEE_ID, token, edit(2500, opened)).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(opened + 1));
        putJson("/api/fees/" + FEE_ID, token, edit(9999, opened)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(STALE));

        assertThat(amount()).isEqualTo("2500.00");      // the first edit was not overwritten
        // after reloading the record the edit goes through
        putJson("/api/fees/" + FEE_ID, token, edit(9999, opened + 1)).andExpect(status().isOk());
        // an update without a version is not accepted
        putJson("/api/fees/" + FEE_ID, token, "{\"category\":\"EXAMINATION\",\"description\":\"x\",\"amount\":1}")
                .andExpect(status().isBadRequest());
    }

    /**
     * Both requests are held until each has read version 0, so both pass the explicit version check
     * and only the @Version condition in the UPDATE statement can stop the second write.
     */
    @Test
    void simultaneousEditsOfTheSameVersionLetExactlyOneWin() throws Exception {
        Answer<?> realRepository = Mockito.mockingDetails(feeRepository).getMockCreationSettings().getDefaultAnswer();
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        doAnswer(inv -> {
            Object fee = realRepository.answer(inv);
            bothHaveRead.await(20, TimeUnit.SECONDS);
            return fee;
        }).when(feeRepository).findDetailedById(FEE_ID);

        Future<MockHttpServletResponse> a = pool.submit(() -> put(edit(3000, 0)));
        Future<MockHttpServletResponse> b = pool.submit(() -> put(edit(4000, 0)));
        MockHttpServletResponse ra = a.get(), rb = b.get();

        assertThat(List.of(ra.getStatus(), rb.getStatus())).containsExactlyInAnyOrder(200, 409);
        assertThat((ra.getStatus() == 409 ? ra : rb).getContentAsString()).contains(STALE);
        assertThat(amount()).isEqualTo(ra.getStatus() == 200 ? "3000.00" : "4000.00");
        assertThat(version(FEE_ID)).isEqualTo(1);
        // the loser's transaction left no audit row behind
        assertThat(count("select count(*) from fee_audit where fee_id = ?", FEE_ID)).isEqualTo(1);
    }

    /**
     * A domain-wide insert share-locks students 1, 2, ... in order. Another transaction holds student 2
     * and then asks for student 1, which is a deadlock. InnoDB rolls back the transaction that changed
     * fewer rows; the 500 extra rows written by the other transaction make that the API request.
     */
    @Test
    void deadlockVictimGets503AndNothingIsSaved() throws Exception {
        int before = feeCount();
        try (Connection other = dataSource.getConnection(); Statement st = other.createStatement()) {
            other.setAutoCommit(false);
            try {
                for (int i = 0; i < 500; i++) {
                    st.addBatch("insert into fee_audit (fee_id, action, actor_email, created_at) values (0, 'CREATE', 'x', now(6))");
                }
                st.executeBatch();
                st.executeQuery("select * from students where student_id = 2 for update").close();

                Future<MockHttpServletResponse> request = pool.submit(() -> postJson("/api/fees/domain", token,
                        "{\"domainId\":1,\"category\":\"MESS\",\"description\":\"Mess Fee\",\"amount\":4000}")
                        .andReturn().getResponse());
                awaitLockOnStudent(1);
                st.executeQuery("select * from students where student_id = 1 for update").close();

                MockHttpServletResponse response = request.get();
                assertThat(response.getStatus()).isEqualTo(503);
                assertThat(response.getHeader("Retry-After")).isEqualTo("1");
                assertThat(response.getContentAsString()).contains("No changes were saved");
            } finally {
                other.rollback();
                other.setAutoCommit(true);
            }
        }
        assertThat(feeCount()).isEqualTo(before);
        assertThat(count("select count(*) from fee_audit")).isZero();
    }

    /** Waits until another transaction holds a lock on the student row. */
    private void awaitLockOnStudent(int studentId) throws Exception {
        try (Connection probe = dataSource.getConnection(); Statement st = probe.createStatement()) {
            while (true) {
                try {
                    st.executeQuery("select * from students where student_id = " + studentId + " for update nowait").close();
                } catch (SQLException e) {
                    if (e.getErrorCode() == 3572) return;   // ER_LOCK_NOWAIT
                    throw e;
                }
                Thread.sleep(50);
            }
        }
    }

    private static String edit(int amount, long version) {
        return updateJson("EXAMINATION", "Supplementary Exam Fee", String.valueOf(amount), version);
    }

    private MockHttpServletResponse put(String json) throws Exception {
        return putJson("/api/fees/" + FEE_ID, token, json).andReturn().getResponse();
    }

    private String amount() {
        return jdbc.queryForObject("select amount from fees where fee_id = ?", String.class, FEE_ID);
    }
}
