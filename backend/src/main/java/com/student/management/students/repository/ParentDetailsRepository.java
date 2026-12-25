package com.student.management.students.repository;

import com.student.management.students.entity.ParentDetails;
import org.springframework.data.repository.Repository;

public interface ParentDetailsRepository extends Repository<ParentDetails, Long> {

    ParentDetails save(ParentDetails parent);
}
