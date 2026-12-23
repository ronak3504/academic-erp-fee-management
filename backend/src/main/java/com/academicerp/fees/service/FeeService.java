package com.academicerp.fees.service;

import com.academicerp.fees.dto.FeeDtos.*;
import com.academicerp.fees.entity.*;
import com.academicerp.fees.exception.ApiException;
import com.academicerp.fees.repository.*;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class FeeService {

    private static final int RECENT_FEES = 6;

    private final FeeRepository feeRepository;
    private final StudentRepository studentRepository;
    private final DomainRepository domainRepository;
    private final EmployeeRepository employeeRepository;
    private final FeeAuditRepository feeAuditRepository;

    public FeeService(FeeRepository feeRepository, StudentRepository studentRepository,
                      DomainRepository domainRepository, EmployeeRepository employeeRepository,
                      FeeAuditRepository feeAuditRepository) {
        this.feeRepository = feeRepository;
        this.studentRepository = studentRepository;
        this.domainRepository = domainRepository;
        this.employeeRepository = employeeRepository;
        this.feeAuditRepository = feeAuditRepository;
    }

    // ------------------------------------------------------------------ READ

    @Transactional(readOnly = true)
    public FeePage search(String studentName, String rollNumber, Integer domainId,
                          FeeCategory category, Integer studentId, int page, int size) {
        String name = blankToNull(studentName);
        String roll = blankToNull(rollNumber);
        FeeTotals totals = feeRepository.searchTotals(name, roll, domainId, category, studentId);
        List<FeeDto> content = feeRepository
                .search(name, roll, domainId, category, studentId, PageRequest.of(page, size))
                .stream().map(FeeDto::from).toList();
        int totalPages = (int) ((totals.count() + size - 1) / size);
        return new FeePage(content, page, size, totals.count(), totalPages, totals.amount());
    }

    @Transactional(readOnly = true)
    public FeeDto get(Long id) {
        return FeeDto.from(findFee(id));
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        List<Breakdown> byDomain = feeRepository.totalsByDomain().stream()
                .map(r -> new Breakdown((String) r[0], (Long) r[1], (BigDecimal) r[2])).toList();
        List<Breakdown> byCategory = feeRepository.totalsByCategory().stream()
                .map(r -> new Breakdown(((FeeCategory) r[0]).getLabel(), (Long) r[1], (BigDecimal) r[2])).toList();
        List<FeeDto> recent = feeRepository.findRecent(Limit.of(RECENT_FEES))
                .stream().map(FeeDto::from).toList();
        return new DashboardSummary(feeRepository.count(), feeRepository.totalAmount(),
                studentRepository.count(), domainRepository.count(), byDomain, byCategory, recent);
    }

    // ---------------------------------------------------------------- CREATE

    /** Method 1: add a fee to a single student. */
    @Transactional
    public FeeDto createForStudent(StudentFeeRequest req) {
        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> ApiException.notFound("Student", req.studentId()));
        String description = normalize(req.description());

        if (feeRepository.existsDuplicate(student.getId(), req.category(), description, null)) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate fee: " + student.getName() + " ("
                    + student.getRollNumber() + ") already has a " + req.category().getLabel()
                    + " fee named \"" + description + "\"");
        }
        Employee creator = currentEmployee();
        Fee fee = new Fee(student, req.category(), description, req.amount(),
                AssignmentScope.INDIVIDUAL, creator);
        feeRepository.saveAndFlush(fee);
        feeAuditRepository.save(FeeAudit.created(fee, creator.getEmail()));
        return FeeDto.from(fee);
    }

    /**
     * Method 2: add a fee to every student of a domain.
     * Runs in ONE transaction: one fee row is inserted per student and if any insert fails
     * the whole operation is rolled back, so either all students get the fee or none do.
     */
    @Transactional
    public DomainFeeResult createForDomain(DomainFeeRequest req) {
        Domain domain = domainRepository.findById(req.domainId())
                .orElseThrow(() -> ApiException.notFound("Domain", req.domainId()));
        String description = normalize(req.description());

        List<Student> students = studentRepository.findByDomainId(domain.getId());
        if (students.isEmpty()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Domain \"" + domain.getName() + "\" has no students. No fee records were created.");
        }

        Set<Integer> alreadyAssigned = new HashSet<>(
                feeRepository.findStudentIdsWithFee(domain.getId(), req.category(), description));
        List<String> skippedRolls = students.stream()
                .filter(s -> alreadyAssigned.contains(s.getId())).map(Student::getRollNumber).toList();

        if (!skippedRolls.isEmpty() && skippedRolls.size() == students.size()) {
            throw new ApiException(HttpStatus.CONFLICT, "All " + students.size() + " students of \""
                    + domain.getName() + "\" already have this fee. No fee records were created.", skippedRolls);
        }
        if (!skippedRolls.isEmpty() && !req.skipExisting()) {
            throw new ApiException(HttpStatus.CONFLICT, skippedRolls.size() + " of " + students.size()
                    + " students already have this fee. No fee records were created. "
                    + "Enable \"skip students who already have this fee\" to assign it to the remaining students.",
                    skippedRolls);
        }

        Employee creator = currentEmployee();
        List<FeeDto> created = new ArrayList<>();
        for (Student student : students) {
            if (alreadyAssigned.contains(student.getId())) continue;
            Fee fee = feeRepository.save(new Fee(student, req.category(), description, req.amount(),
                    AssignmentScope.DOMAIN, creator));
            feeAuditRepository.save(FeeAudit.created(fee, creator.getEmail()));
            created.add(FeeDto.from(fee));
        }
        feeRepository.flush();

        return new DomainFeeResult(domain.getId(), domain.getName(), students.size(),
                created.size(), skippedRolls.size(), skippedRolls, created);
    }

    // ---------------------------------------------------------------- UPDATE

    /**
     * Updates exactly one fee record (by primary key); other students' records are never touched.
     * Lost updates are prevented twice: the version check rejects an edit form that is already out of
     * date, and @Version rejects the loser when two requests pass that check at the same moment.
     */
    @Transactional
    public FeeDto update(Long id, FeeUpdateRequest req) {
        Fee fee = findFee(id);
        if (fee.getVersion() != req.version()) {
            throw new ObjectOptimisticLockingFailureException(Fee.class, id);
        }
        String description = normalize(req.description());
        if (feeRepository.existsDuplicate(fee.getStudent().getId(), req.category(), description, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate fee: this student already has another "
                    + req.category().getLabel() + " fee named \"" + description + "\"");
        }
        FeeSnapshot before = FeeSnapshot.of(fee);
        fee.update(req.category(), description, req.amount());
        feeRepository.saveAndFlush(fee);
        if (!before.equals(FeeSnapshot.of(fee))) {
            feeAuditRepository.save(FeeAudit.updated(fee, before, currentEmployee().getEmail()));
        }
        return FeeDto.from(fee);
    }

    // ---------------------------------------------------------------- DELETE

    @Transactional
    public void delete(Long id) {
        Fee fee = findFee(id);
        feeAuditRepository.save(FeeAudit.deleted(fee, currentEmployee().getEmail()));
        feeRepository.delete(fee);
        feeRepository.flush();
    }

    // --------------------------------------------------------------- helpers

    private Fee findFee(Long id) {
        return feeRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("Fee record", id));
    }

    private Employee currentEmployee() {
        return employeeRepository.findById(CurrentEmployee.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    /** Trims and collapses internal whitespace so "Tuition  Fee " and "Tuition Fee" count as duplicates. */
    private static String normalize(String s) {
        return s.trim().replaceAll("\\s+", " ");
    }

    private static String blankToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
