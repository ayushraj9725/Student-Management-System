package com.student.management.students.repository;

import com.student.management.students.entity.ParentDetails;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ParentDetailsRepository extends Repository<ParentDetails, Long> {

    ParentDetails save(ParentDetails parent);

    @Query("""
            select p from ParentDetails p where p.organizationId = :organizationId and p.studentId = :studentId
            order by p.relationship
            """)
    List<ParentDetails> findAllByOrganizationIdAndStudentIdOrderByRelationship(
            @Param("organizationId") Long organizationId, @Param("studentId") Long studentId);

    @Modifying
    @Query("""
            delete from ParentDetails p where p.organizationId = :organizationId and p.studentId = :studentId
            and p.relationship in :relationships
            """)
    void deleteContacts(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                        @Param("relationships") Collection<String> relationships);
}
