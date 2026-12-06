package com.academicerp.fees.dto;

import com.academicerp.fees.entity.FeeCategory;
import com.academicerp.fees.entity.Student;

public final class LookupDtos {
    private LookupDtos() { }

    public record DomainDto(Integer id, String name, long studentCount) { }

    public record StudentDto(Integer id, String rollNumber, String name, Integer domainId, String domainName) {
        public static StudentDto from(Student s) {
            return new StudentDto(s.getId(), s.getRollNumber(), s.getName(), s.getDomain().getId(), s.getDomain().getName());
        }
    }

    public record CategoryDto(String code, String label) {
        public static CategoryDto from(FeeCategory c) { return new CategoryDto(c.name(), c.getLabel()); }
    }
}
