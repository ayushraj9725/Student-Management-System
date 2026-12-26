package com.student.management.students.repository;

import com.student.management.students.entity.AddressDetails;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface AddressDetailsRepository extends Repository<AddressDetails, Long> {

    AddressDetails save(AddressDetails address);

    @Query("select a from AddressDetails a where a.organizationId = :organizationId and a.studentId = :studentId")
    AddressDetails findByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);

    record AddressWithContact(AddressDetails address, String mobile) {}

    @Query("""
            select a, p.mobile from AddressDetails a
            left join ParentDetails p on p.organizationId = a.organizationId and p.studentId = a.studentId and p.primary = true
            where a.organizationId = :organizationId and a.studentId = :studentId
            """)
    AddressWithContact withPrimaryContact(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
