package com.academicerp.fees.service;

import com.academicerp.fees.dto.LookupDtos.DomainDto;
import com.academicerp.fees.dto.LookupDtos.StudentDto;
import com.academicerp.fees.entity.Domain;
import com.academicerp.fees.exception.ApiException;
import com.academicerp.fees.repository.DomainRepository;
import com.academicerp.fees.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/** Read-only access to the supporting Student / Domain data. */
@Service
@Transactional(readOnly = true)
public class LookupService {

    private final DomainRepository domainRepository;
    private final StudentRepository studentRepository;

    public LookupService(DomainRepository domainRepository, StudentRepository studentRepository) {
        this.domainRepository = domainRepository;
        this.studentRepository = studentRepository;
    }

    public List<DomainDto> domains() {
        return domainRepository.findAllWithStudentCount().stream()
                .map(row -> {
                    Domain d = (Domain) row[0];
                    return new DomainDto(d.getId(), d.getName(), (Long) row[1]);
                })
                .toList();
    }

    public List<StudentDto> students(Integer domainId, String q) {
        return studentRepository.search(domainId, StringUtils.hasText(q) ? q.trim() : null)
                .stream().map(StudentDto::from).toList();
    }

    public StudentDto student(Integer id) {
        return studentRepository.findById(id).map(StudentDto::from)
                .orElseThrow(() -> ApiException.notFound("Student", id));
    }
}
