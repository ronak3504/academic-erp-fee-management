package com.academicerp.fees.dto;

import com.academicerp.fees.entity.Employee;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {
    private AuthDtos() { }

    public record LoginRequest(
            @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") String email,
            @NotBlank(message = "Password is required") String password) { }

    public record EmployeeDto(Integer id, String employeeCode, String fullName, String email, String department) {
        public static EmployeeDto from(Employee e) {
            return new EmployeeDto(e.getId(), e.getEmployeeCode(), e.getFullName(), e.getEmail(), e.getDepartment().name());
        }
    }

    public record LoginResponse(String token, long expiresInMinutes, EmployeeDto employee) { }
}
