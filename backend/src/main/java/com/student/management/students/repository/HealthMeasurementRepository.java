package com.student.management.students.repository;

import com.student.management.students.entity.HealthMeasurement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface HealthMeasurementRepository extends Repository<HealthMeasurement, Long> {
    HealthMeasurement save(HealthMeasurement measurement);

    @Query("""
            select m from HealthMeasurement m where m.organizationId = :organizationId and m.studentId = :studentId
            order by m.measuredOn desc, m.id desc
            """)
    Page<HealthMeasurement> history(@Param("organizationId") Long organizationId,
                                    @Param("studentId") Long studentId, Pageable pageable);
}
