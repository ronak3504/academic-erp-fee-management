package com.academicerp.fees;

import com.academicerp.fees.entity.Fee;
import com.academicerp.fees.repository.FeeRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 15. Transaction rollback: a failure in the middle of a domain-wide assignment must leave
 * the database exactly as it was (no partially-assigned domain).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DomainFeeRollbackTest extends TestSupport {

    @MockitoSpyBean
    FeeRepository feeRepository;

    @Test
    void t15_failureMidwayRollsBackEveryInsertedRecord() throws Exception {
        String token = accountsToken();
        int before = feeCount();
        int auditBefore = count("select count(*) from fee_audit");

        // Let the first 3 inserts really reach MySQL, then simulate a failure on the 4th student.
        // (the spy's default answer delegates to the real Spring Data repository)
        Answer<?> realRepository = Mockito.mockingDetails(feeRepository).getMockCreationSettings().getDefaultAnswer();
        AtomicInteger saves = new AtomicInteger();
        doAnswer(inv -> {
            if (saves.incrementAndGet() == 4) throw new IllegalStateException("Simulated database failure");
            return realRepository.answer(inv);
        }).when(feeRepository).save(any(Fee.class));

        postJson("/api/fees/domain", token,
                "{\"domainId\":1,\"category\":\"EXAMINATION\",\"description\":\"End Semester Exam Fee\",\"amount\":2500}")
                .andExpect(status().isInternalServerError());

        assertThat(saves.get()).isEqualTo(4);                 // 3 rows were inserted before the failure ...
        assertThat(feeCount()).isEqualTo(before);              // ... and all were rolled back
        assertThat(count("select count(*) from fees where description = 'End Semester Exam Fee'")).isZero();
        assertThat(count("select count(*) from fee_audit")).isEqualTo(auditBefore);  // audit rows roll back too

        // After the failure is gone the same request succeeds for all 6 students of M.Tech CSE.
        Mockito.reset(feeRepository);
        postJson("/api/fees/domain", token,
                "{\"domainId\":1,\"category\":\"EXAMINATION\",\"description\":\"End Semester Exam Fee\",\"amount\":2500}")
                .andExpect(status().isCreated());
        assertThat(count("select count(*) from fees where description = 'End Semester Exam Fee'")).isEqualTo(6);
    }
}
