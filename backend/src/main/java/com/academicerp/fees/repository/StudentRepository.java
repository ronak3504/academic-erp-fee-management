package com.academicerp.fees.repository;

import com.academicerp.fees.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Integer> {

    @Query("select s from Student s join fetch s.domain d " +
           "where (:domainId is null or d.id = :domainId) " +
           "and (:q is null or lower(s.name) like lower(concat('%', :q, '%')) " +
           "     or lower(s.rollNumber) like lower(concat('%', :q, '%'))) " +
           "order by s.rollNumber")
    List<Student> search(@Param("domainId") Integer domainId, @Param("q") String q);

    @Query("select s from Student s join fetch s.domain d where d.id = :domainId order by s.rollNumber")
    List<Student> findByDomainId(@Param("domainId") Integer domainId);
}
