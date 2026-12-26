package com.student.management.students.repository;

import com.student.management.students.entity.PickupPerson;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PickupPersonRepository extends Repository<PickupPerson, Long> {
    PickupPerson save(PickupPerson person);

    @Query("""
            select p from PickupPerson p where p.organizationId = :organizationId and p.studentId = :studentId
            order by p.id
            """)
    List<PickupPerson> findAllByOrganizationIdAndStudentIdOrderById(
            @Param("organizationId") Long organizationId, @Param("studentId") Long studentId);

    @Modifying
    @Query("""
            delete from PickupPerson p where p.organizationId = :organizationId and p.studentId = :studentId
            and p.id in :ids
            """)
    void deletePickups(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                       @Param("ids") Collection<Long> ids);
}
