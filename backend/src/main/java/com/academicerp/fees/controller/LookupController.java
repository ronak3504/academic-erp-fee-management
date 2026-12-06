package com.academicerp.fees.controller;

import com.academicerp.fees.dto.LookupDtos.*;
import com.academicerp.fees.entity.FeeCategory;
import com.academicerp.fees.service.LookupService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('ACCOUNTS')")
public class LookupController {

    private final LookupService lookupService;

    public LookupController(LookupService lookupService) { this.lookupService = lookupService; }

    @GetMapping("/domains")
    public List<DomainDto> domains() {
        return lookupService.domains();
    }

    @GetMapping("/students")
    public List<StudentDto> students(@RequestParam(required = false) Integer domainId,
                                     @RequestParam(required = false) String q) {
        return lookupService.students(domainId, q);
    }

    @GetMapping("/students/{id}")
    public StudentDto student(@PathVariable Integer id) {
        return lookupService.student(id);
    }

    @GetMapping("/fee-categories")
    public List<CategoryDto> categories() {
        return Arrays.stream(FeeCategory.values()).map(CategoryDto::from).toList();
    }
}
