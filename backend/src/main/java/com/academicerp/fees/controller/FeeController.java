package com.academicerp.fees.controller;

import com.academicerp.fees.dto.FeeDtos.*;
import com.academicerp.fees.entity.FeeCategory;
import com.academicerp.fees.service.FeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fees")
@PreAuthorize("hasRole('ACCOUNTS')")
public class FeeController {

    private final FeeService feeService;

    public FeeController(FeeService feeService) { this.feeService = feeService; }

    /** List / search / filter fee records. All parameters are optional and combinable. */
    @GetMapping
    public List<FeeDto> search(@RequestParam(required = false) String studentName,
                               @RequestParam(required = false) String rollNumber,
                               @RequestParam(required = false) Integer domainId,
                               @RequestParam(required = false) FeeCategory category,
                               @RequestParam(required = false) Integer studentId) {
        return feeService.search(studentName, rollNumber, domainId, category, studentId);
    }

    @GetMapping("/summary")
    public DashboardSummary summary() {
        return feeService.summary();
    }

    @GetMapping("/{id}")
    public FeeDto get(@PathVariable Long id) {
        return feeService.get(id);
    }

    /** Method 1: fee for one student. */
    @PostMapping("/student")
    public ResponseEntity<FeeDto> createForStudent(@Valid @RequestBody StudentFeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feeService.createForStudent(request));
    }

    /** Method 2: fee for every student in a domain (all-or-nothing). */
    @PostMapping("/domain")
    public ResponseEntity<DomainFeeResult> createForDomain(@Valid @RequestBody DomainFeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feeService.createForDomain(request));
    }

    @PutMapping("/{id}")
    public FeeDto update(@PathVariable Long id, @Valid @RequestBody FeeUpdateRequest request) {
        return feeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        feeService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
