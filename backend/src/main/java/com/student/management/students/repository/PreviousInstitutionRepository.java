package com.student.management.students.repository;

import com.student.management.students.entity.PreviousInstitution;
import org.springframework.data.repository.Repository;

public interface PreviousInstitutionRepository extends Repository<PreviousInstitution, Long> {

    PreviousInstitution save(PreviousInstitution previous);
}
