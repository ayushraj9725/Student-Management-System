package com.student.management.students.repository;

import com.student.management.students.entity.EmergencyContact;
import org.springframework.data.repository.Repository;

public interface EmergencyContactRepository extends Repository<EmergencyContact, Long> {

    EmergencyContact save(EmergencyContact contact);
}
