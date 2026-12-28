package com.student.management.students.mapper;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest;
import com.student.management.students.dto.response.DocumentResponse.*;
import com.student.management.students.entity.*;
import com.student.management.students.validation.DocumentRules;
import org.mapstruct.*;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR, imports = DocumentRules.class)
public interface DocumentMapper {
    Type type(StudentDocumentType type);
    Policy policy(DocumentPolicy policy, long storageBytes);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "organizationId", source = "organizationId")
    DocumentPolicy newPolicy(Long organizationId);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", expression = "java(input.name().strip())")
    @Mapping(target = "conditionCode", source = "conditionCode")
    @Mapping(target = "conditionNote", source = "conditionNote")
    @Mapping(target = "active", source = "active")
    @Mapping(target = "sensitive", source = "sensitive")
    @Mapping(target = "requirement", source = "requirement")
    @Mapping(target = "sortOrder", source = "sortOrder")
    void configure(@MappingTarget StudentDocumentType target, DocumentRequest.Type input);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "organizationId", source = "organizationId")
    @Mapping(target = "studentId", source = "studentId")
    @Mapping(target = "documentTypeId", source = "typeId")
    StudentDocument newDocument(Long organizationId, Long studentId, Long typeId);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "documentNumber", source = "documentNumber")
    @Mapping(target = "issueDate", source = "issueDate")
    @Mapping(target = "expiryDate", source = "expiryDate")
    @Mapping(target = "status", constant = "UPLOADED")
    @Mapping(target = "verifiedBy", expression = "java(null)")
    @Mapping(target = "verifiedOn", expression = "java(null)")
    @Mapping(target = "rejectionReason", expression = "java(null)")
    void replace(@MappingTarget StudentDocument target, DocumentRequest.Upload input);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "studentDocumentId", source = "doc.id")
    @Mapping(target = "uploadedBy", source = "caller.userId")
    @Mapping(target = "organizationId", source = "caller.organizationId")
    @Mapping(target = "current", constant = "true")
    @Mapping(target = "reviewedBy", ignore = true)
    @Mapping(target = "reviewedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    StudentDocumentFile newFile(Caller caller, StudentDocument doc, String storageKey, String fileName,
                                String contentType, long sizeBytes, String checksum, ZonedDateTime uploadedAt);

    @Mapping(target = "status", expression = "java(file.isCurrent() ? DocumentRules.status(file.getStatus(), file.getExpiryDate(), today) : file.getStatus())")
    FileVersion version(StudentDocumentFile file, @Context LocalDate today);

    Checklist checklist(Long version, List<Item> items);
    @Mapping(target = "type", source = "type")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "file", source = "file")
    Item item(StudentDocumentType type, boolean required, Long documentId, String status, FileVersion file);
    Change change(Long version, Long documentId, FileVersion file);
    Link link(String url, ZonedDateTime expiresAt);
    @Mapping(target = "bytes", source = "bytes")
    Download download(byte[] bytes, StudentDocumentFile file);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "ipAddress", ignore = true)
    @Mapping(target = "section", constant = "documents")
    StudentAccessLog access(Caller caller, Long studentId, String action, String fieldCode, ZonedDateTime accessedAt);
}
