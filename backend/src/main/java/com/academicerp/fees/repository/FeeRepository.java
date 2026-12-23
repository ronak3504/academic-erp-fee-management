package com.academicerp.fees.repository;

import com.academicerp.fees.dto.FeeDtos.FeeTotals;
import com.academicerp.fees.entity.Fee;
import com.academicerp.fees.entity.FeeCategory;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface FeeRepository extends JpaRepository<Fee, Long> {

    String FETCH = "select f from Fee f join fetch f.student s join fetch s.domain d join fetch f.createdBy e ";

    /** Every filter is optional: a null parameter matches all records. */
    String FILTER =
           "where (:studentName is null or lower(s.name) like lower(concat('%', :studentName, '%'))) " +
           "and (:rollNumber is null or lower(s.rollNumber) like lower(concat('%', :rollNumber, '%'))) " +
           "and (:domainId is null or d.id = :domainId) " +
           "and (:category is null or f.category = :category) " +
           "and (:studentId is null or s.id = :studentId) ";

    String NEWEST_FIRST = "order by f.createdAt desc, f.id desc";

    /** One page of matching records; the page's totals come from {@link #searchTotals}. */
    @Query(FETCH + FILTER + NEWEST_FIRST)
    List<Fee> search(@Param("studentName") String studentName,
                     @Param("rollNumber") String rollNumber,
                     @Param("domainId") Integer domainId,
                     @Param("category") FeeCategory category,
                     @Param("studentId") Integer studentId,
                     Pageable pageable);

    @Query("select new com.academicerp.fees.dto.FeeDtos$FeeTotals(count(f), coalesce(sum(f.amount), 0)) " +
           "from Fee f join f.student s join s.domain d " + FILTER)
    FeeTotals searchTotals(@Param("studentName") String studentName,
                           @Param("rollNumber") String rollNumber,
                           @Param("domainId") Integer domainId,
                           @Param("category") FeeCategory category,
                           @Param("studentId") Integer studentId);

    @Query(FETCH + NEWEST_FIRST)
    List<Fee> findRecent(Limit limit);

    @Query(FETCH + "where f.id = :id")
    Optional<Fee> findDetailedById(@Param("id") Long id);

    /** Duplicate check: same student + category + description (case-insensitive, like the DB collation). */
    @Query("select count(f) > 0 from Fee f where f.student.id = :studentId and f.category = :category " +
           "and lower(f.description) = lower(:description) and (:excludeId is null or f.id <> :excludeId)")
    boolean existsDuplicate(@Param("studentId") Integer studentId,
                            @Param("category") FeeCategory category,
                            @Param("description") String description,
                            @Param("excludeId") Long excludeId);

    /** Students of a domain that already carry this fee. */
    @Query("select f.student.id from Fee f where f.student.domain.id = :domainId and f.category = :category " +
           "and lower(f.description) = lower(:description)")
    List<Integer> findStudentIdsWithFee(@Param("domainId") Integer domainId,
                                        @Param("category") FeeCategory category,
                                        @Param("description") String description);

    @Query("select coalesce(sum(f.amount), 0) from Fee f")
    BigDecimal totalAmount();

    /** Each row: [domainName, count, sum] */
    @Query("select d.name, count(f), coalesce(sum(f.amount), 0) from Fee f join f.student s join s.domain d " +
           "group by d.name order by d.name")
    List<Object[]> totalsByDomain();

    /** Each row: [category, count, sum] */
    @Query("select f.category, count(f), coalesce(sum(f.amount), 0) from Fee f group by f.category order by f.category")
    List<Object[]> totalsByCategory();
}
