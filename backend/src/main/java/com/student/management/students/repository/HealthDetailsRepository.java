package com.student.management.students.repository;

import com.student.management.students.entity.HealthDetails;
import org.springframework.data.repository.Repository;

public interface HealthDetailsRepository extends Repository<HealthDetails, Long> {

    HealthDetails save(HealthDetails health);
}
