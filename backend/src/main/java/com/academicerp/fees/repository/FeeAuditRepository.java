package com.academicerp.fees.repository;

import com.academicerp.fees.entity.FeeAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeAuditRepository extends JpaRepository<FeeAudit, Long> {
}
