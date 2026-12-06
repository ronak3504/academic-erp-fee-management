package com.academicerp.fees.repository;

import com.academicerp.fees.entity.Domain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DomainRepository extends JpaRepository<Domain, Integer> {

    /** Each row: [Domain, studentCount] */
    @Query("select d, count(s) from Domain d left join Student s on s.domain = d " +
           "group by d order by d.name")
    List<Object[]> findAllWithStudentCount();
}
