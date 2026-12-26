package com.student.management.students.service;

import com.student.management.students.dto.request.ProfileRequest.Family;
import com.student.management.students.entity.EmergencyContact;
import com.student.management.students.entity.ParentDetails;
import com.student.management.students.entity.PickupPerson;
import com.student.management.students.entity.Student;
import com.student.management.students.validation.ProfileFields.Change;

import java.util.List;

public interface FamilySectionService {
    record Household(List<ParentDetails> contacts, List<PickupPerson> pickups, EmergencyContact emergency) {}

    /** Load contacts for one authorized student. */
    Household read(Student student);

    /** Merge supplied fields and track changes, including removals. */
    Household edit(Student student, Family data, List<Change> changes, boolean admin);
}
