package com.academicerp.fees.dto;

import com.academicerp.fees.entity.Fee;
import com.academicerp.fees.entity.FeeCategory;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class FeeDtos {
    private FeeDtos() { }

    private static final String AMOUNT_MIN = "Fee amount must be greater than 0";
    private static final String AMOUNT_MAX = "Fee amount cannot exceed 10,00,000";
    private static final String AMOUNT_DIGITS = "Fee amount can have at most 2 decimal places";

    /** Method 1: fee for a single student. */
    public record StudentFeeRequest(
            @NotNull(message = "Student is required") Integer studentId,
            @NotNull(message = "Fee category is required") FeeCategory category,
            @NotBlank(message = "Fee description is required")
            @Size(max = 150, message = "Description must be at most 150 characters") String description,
            @NotNull(message = "Fee amount is required")
            @DecimalMin(value = "0.01", message = AMOUNT_MIN)
            @DecimalMax(value = "1000000.00", message = AMOUNT_MAX)
            @Digits(integer = 8, fraction = 2, message = AMOUNT_DIGITS) BigDecimal amount) { }

    /** Method 2: fee for every student of a domain. */
    public record DomainFeeRequest(
            @NotNull(message = "Domain is required") Integer domainId,
            @NotNull(message = "Fee category is required") FeeCategory category,
            @NotBlank(message = "Fee description is required")
            @Size(max = 150, message = "Description must be at most 150 characters") String description,
            @NotNull(message = "Fee amount is required")
            @DecimalMin(value = "0.01", message = AMOUNT_MIN)
            @DecimalMax(value = "1000000.00", message = AMOUNT_MAX)
            @Digits(integer = 8, fraction = 2, message = AMOUNT_DIGITS) BigDecimal amount,
            /* if true, students who already have this fee are skipped instead of failing the request */
            boolean skipExisting) { }

    public record FeeUpdateRequest(
            @NotNull(message = "Fee category is required") FeeCategory category,
            @NotBlank(message = "Fee description is required")
            @Size(max = 150, message = "Description must be at most 150 characters") String description,
            @NotNull(message = "Fee amount is required")
            @DecimalMin(value = "0.01", message = AMOUNT_MIN)
            @DecimalMax(value = "1000000.00", message = AMOUNT_MAX)
            @Digits(integer = 8, fraction = 2, message = AMOUNT_DIGITS) BigDecimal amount,
            /* version of the record the user was editing; an older one is rejected with 409 */
            @NotNull(message = "Fee version is required") Long version) { }

    public record FeeDto(Long id, Integer studentId, String studentName, String rollNumber,
                         Integer domainId, String domainName, String category, String categoryLabel,
                         String description, BigDecimal amount, String assignmentScope,
                         String createdBy, LocalDateTime createdAt, LocalDateTime updatedAt, long version) {
        public static FeeDto from(Fee f) {
            var s = f.getStudent();
            return new FeeDto(f.getId(), s.getId(), s.getName(), s.getRollNumber(),
                    s.getDomain().getId(), s.getDomain().getName(),
                    f.getCategory().name(), f.getCategory().getLabel(),
                    f.getDescription(), f.getAmount(), f.getAssignmentScope().name(),
                    f.getCreatedBy().getFullName(), f.getCreatedAt(), f.getUpdatedAt(), f.getVersion());
        }
    }

    /** Count and sum over every record matching a search, not just the current page. */
    public record FeeTotals(long count, BigDecimal amount) { }

    /** One page of fee records; "page" is zero-based. */
    public record FeePage(List<FeeDto> content, int page, int size, long totalElements, int totalPages,
                          BigDecimal totalAmount) { }

    public record DomainFeeResult(Integer domainId, String domainName, int totalStudents,
                                  int createdCount, int skippedCount,
                                  List<String> skippedRollNumbers, List<FeeDto> createdFees) { }

    public record Breakdown(String label, long count, BigDecimal amount) { }

    public record DashboardSummary(long totalRecords, BigDecimal totalAmount, long totalStudents, long totalDomains,
                                   List<Breakdown> byDomain, List<Breakdown> byCategory, List<FeeDto> recentFees) { }
}
