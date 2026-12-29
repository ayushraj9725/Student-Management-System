package com.student.management.students.mapper;

import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.response.EntryResponse.Summary;
import com.student.management.students.entity.EntryDraft;
import org.mapstruct.*;
import java.util.UUID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface EntryMapper {
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EntryDraft newDraft(Long organizationId, Long ownerId, UUID reference);
    Summary summary(EntryDraft draft, String name);
    @Mapping(target = "duplicateOverrideReason", source = "reason")
    CreateStudentRequest confirmed(CreateStudentRequest student, String reason);
}
