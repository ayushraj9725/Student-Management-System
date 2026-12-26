package com.student.management.platform.api;

import com.student.management.platform.enums.InstitutionType;

public record OrganizationCreated(Long organizationId, InstitutionType type) {
    public boolean isSchool() {
        return type == InstitutionType.SCHOOL;
    }
}
