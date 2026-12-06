package com.academicerp.fees.service;

import com.academicerp.fees.dto.AuthDtos.EmployeeDto;
import com.academicerp.fees.dto.AuthDtos.LoginRequest;
import com.academicerp.fees.dto.AuthDtos.LoginResponse;
import com.academicerp.fees.entity.Employee;
import com.academicerp.fees.exception.ApiException;
import com.academicerp.fees.repository.EmployeeRepository;
import com.academicerp.fees.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Employee employee = employeeRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(e -> passwordEncoder.matches(request.password(), e.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!employee.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This employee account is inactive");
        }
        if (!employee.isAccountsEmployee()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Access denied: only Accounts department employees can use Fee Management");
        }
        String token = jwtService.generateToken(employee.getId(), employee.getEmail());
        return new LoginResponse(token, jwtService.getExpirationMinutes(), EmployeeDto.from(employee));
    }

    @Transactional(readOnly = true)
    public EmployeeDto me() {
        return employeeRepository.findById(CurrentEmployee.id())
                .map(EmployeeDto::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required. Please log in."));
    }
}
