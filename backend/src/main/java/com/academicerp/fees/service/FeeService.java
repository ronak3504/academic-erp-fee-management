package com.academicerp.fees.service;

import com.academicerp.fees.dto.FeeDtos.*;
import com.academicerp.fees.entity.*;
import com.academicerp.fees.exception.ApiException;
import com.academicerp.fees.repository.*;
import org.springframework.http.HttpStatus;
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

    private final FeeRepository feeRepository;
    private final StudentRepository studentRepository;
    private final DomainRepository domainRepository;
    private final EmployeeRepository employeeRepository;

    public FeeService(FeeRepository feeRepository, StudentRepository studentRepository,
                      DomainRepository domainRepository, EmployeeRepository employeeRepository) {
        this.feeRepository = feeRepository;
        this.studentRepository = studentRepository;
        this.domainRepository = domainRepository;
        this.employeeRepository = employeeRepository;
    }

    // ------------------------------------------------------------------ READ

    @Transactional(readOnly = true)
    public List<FeeDto> search(String studentName, String rollNumber, Integer domainId,
                               FeeCategory category, Integer studentId) {
        return feeRepository.search(blankToNull(studentName), blankToNull(rollNumber), domainId, category, studentId)
                .stream().map(FeeDto::from).toList();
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
        List<FeeDto> recent = feeRepository.search(null, null, null, null, null)
                .stream().limit(6).map(FeeDto::from).toList();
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
        Fee fee = new Fee(student, req.category(), description, req.amount(),
                AssignmentScope.INDIVIDUAL, currentEmployee());
        feeRepository.saveAndFlush(fee);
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
            created.add(FeeDto.from(fee));
        }
        feeRepository.flush();

        return new DomainFeeResult(domain.getId(), domain.getName(), students.size(),
                created.size(), skippedRolls.size(), skippedRolls, created);
    }

    // ---------------------------------------------------------------- UPDATE

    /** Updates exactly one fee record (by primary key); other students' records are never touched. */
    @Transactional
    public FeeDto update(Long id, FeeUpdateRequest req) {
        Fee fee = findFee(id);
        String description = normalize(req.description());
        if (feeRepository.existsDuplicate(fee.getStudent().getId(), req.category(), description, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate fee: this student already has another "
                    + req.category().getLabel() + " fee named \"" + description + "\"");
        }
        fee.update(req.category(), description, req.amount());
        feeRepository.saveAndFlush(fee);
        return FeeDto.from(fee);
    }

    // ---------------------------------------------------------------- DELETE

    @Transactional
    public void delete(Long id) {
        Fee fee = feeRepository.findById(id).orElseThrow(() -> ApiException.notFound("Fee record", id));
        feeRepository.delete(fee);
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
