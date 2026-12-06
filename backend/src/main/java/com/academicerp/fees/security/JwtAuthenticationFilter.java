package com.academicerp.fees.security;

import com.academicerp.fees.repository.EmployeeRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Reads "Authorization: Bearer <jwt>", re-loads the employee from the database on every request
 * and grants ROLE_ACCOUNTS only if the employee is active and belongs to the Accounts department.
 * (Department changes / deactivation therefore take effect immediately, even for issued tokens.)
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final EmployeeRepository employeeRepository;

    public JwtAuthenticationFilter(JwtService jwtService, EmployeeRepository employeeRepository) {
        this.jwtService = jwtService;
        this.employeeRepository = employeeRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            jwtService.parseEmployeeId(header.substring(7))
                    .flatMap(employeeRepository::findById)
                    .filter(e -> e.isActive())
                    .ifPresent(employee -> {
                        String role = employee.isAccountsEmployee() ? "ROLE_ACCOUNTS" : "ROLE_EMPLOYEE";
                        var auth = new UsernamePasswordAuthenticationToken(
                                new AuthenticatedEmployee(employee.getId(), employee.getEmail(),
                                        employee.getDepartment().name()),
                                null, List.of(new SimpleGrantedAuthority(role)));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    });
        }
        chain.doFilter(request, response);
    }
}
