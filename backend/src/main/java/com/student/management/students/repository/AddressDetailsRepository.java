package com.student.management.students.repository;

import com.student.management.students.entity.AddressDetails;
import org.springframework.data.repository.Repository;

public interface AddressDetailsRepository extends Repository<AddressDetails, Long> {

    AddressDetails save(AddressDetails address);
}
