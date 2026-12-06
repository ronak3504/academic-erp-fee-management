package com.academicerp.fees.repository;

import com.academicerp.fees.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    Optional<Employee> findByEmailIgnoreCase(String email);
}
