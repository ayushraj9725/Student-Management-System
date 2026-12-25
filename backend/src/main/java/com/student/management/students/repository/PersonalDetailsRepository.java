package com.student.management.students.repository;

import com.student.management.students.entity.PersonalDetails;
import org.springframework.data.repository.Repository;

public interface PersonalDetailsRepository extends Repository<PersonalDetails, Long> {

    PersonalDetails save(PersonalDetails personal);
}
