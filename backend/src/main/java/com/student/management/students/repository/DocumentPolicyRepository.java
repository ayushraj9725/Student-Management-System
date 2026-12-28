package com.student.management.students.repository;

import com.student.management.students.entity.DocumentPolicy;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DocumentPolicyRepository extends Repository<DocumentPolicy, Long> {
    DocumentPolicy save(DocumentPolicy policy);

    @Query("select p from DocumentPolicy p where p.organizationId = :organizationId")
    Optional<DocumentPolicy> find(@Param("organizationId") Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from DocumentPolicy p where p.organizationId = :organizationId")
    DocumentPolicy lock(@Param("organizationId") Long organizationId);
}
