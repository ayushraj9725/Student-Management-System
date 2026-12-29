package com.student.management.students.service.impl;

import com.student.management.exception.*;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.*;
import com.student.management.students.dto.response.EntryResponse.*;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.entity.EntryDraft;
import com.student.management.students.mapper.*;
import com.student.management.students.repository.*;
import com.student.management.students.security.*;
import com.student.management.students.service.*;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.EntrySections;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class EntryServiceImpl implements EntryService {
    private final EntryDraftRepository drafts;
    private final CustomFieldRepository fields;
    private final StudentDocumentTypeRepository types;
    private final EntryMapper mapper;
    private final FieldMapper fieldMapper;
    private final DocumentMapper documentMapper;
    private final EntryFileService files;
    private final StudentService students;
    private final StudentProfileService profiles;
    private final PermissionChecker perm;
    private final EntityManager em;
    private final Validator validator;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public Options options(String slug) {
        var caller = CallerContext.require(slug, false);
        var allowed = SectionPermissionPolicy.updatableSections(SectionPermissionPolicy.heldBy(perm));
        var paths = allowed.stream().map(StudentSection::fieldSection).collect(Collectors.toSet());
        var definitions = fields.list(caller.organizationId(), CallerContext.page(0, 20)).stream()
                .filter(f -> !f.isRetired() && paths.contains(f.getSection())).map(fieldMapper::definition).toList();
        return new Options(definitions, allowed.contains(StudentSection.DOCUMENTS) ? types.list(caller.organizationId()).stream()
                .filter(t -> t.isActive() && (!t.isSensitive() || perm.has("student:reveal"))).map(documentMapper::type).toList() : List.of());
    }

    @Transactional(readOnly = true)
    public PageResponse<Summary> list(String slug, int page) {
        var caller = CallerContext.require(slug, false);
        return PageResponse.of(drafts.list(caller.organizationId(), caller.userId(), CallerContext.page(page, 20)),
                d -> mapper.summary(d, entry(d).student().firstName()));
    }

    private EntryRequest.Draft entry(EntryDraft draft) {
        return json.readValue(draft.getPayload(), EntryRequest.Draft.class);
    }

    private EntryDraft require(Caller caller, UUID ref) {
        return drafts.lock(caller.organizationId(), caller.userId(), ref).orElseThrow(EntryServiceImpl::missing);
    }

    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("Draft not found."); }

    private void check(EntryDraft draft, Long version) {
        if (draft.getPayload() == null) throw missing();
        if (!draft.getVersion().equals(version)) throw new ObjectOptimisticLockingFailureException(EntryDraft.class, draft.getId());
    }

    private Draft response(EntryDraft draft) {
        if (draft.getPayload() == null) throw missing();
        var input = entry(draft);
        EntrySections.parse(input, perm, json);
        return new Draft(draft.getReference(), draft.getVersion(), input, files.files(draft));
    }

    @Transactional(readOnly = true)
    public Draft read(String slug, UUID reference) {
        var caller = CallerContext.require(slug, false);
        return response(drafts.read(caller.organizationId(), caller.userId(), reference).orElseThrow(EntryServiceImpl::missing));
    }

    private void recordWrite(EntryDraft draft, String action) {
        StudentWriteLog.afterCommit(() -> log.info("operation=student_draft_{} outcome=success organizationId={} userId={} draftId={}",
                action, draft.getOrganizationId(), draft.getOwnerId(), draft.getId()));
    }

    private Draft saved(EntryDraft draft, String action) {
        em.flush();
        recordWrite(draft, action);
        return response(draft);
    }

    public Draft save(String slug, UUID reference, EntryRequest.Draft input) {
        var caller = CallerContext.require(slug, true);
        String payload = json.writeValueAsString(input);
        if (payload.length() > 100000) throw new BadRequestException("Draft is too large.");
        var draft = drafts.lock(caller.organizationId(), caller.userId(), reference).orElse(null);
        if (draft == null) {
            if (input.version() != null) throw missing();
            draft = mapper.newDraft(caller.organizationId(), caller.userId(), reference);
        } else if (!payload.equals(draft.getPayload())) {
            check(draft, input.version());
            EntrySections.parse(entry(draft), perm, json);
        }
        draft.setPayload(payload);
        return saved(drafts.save(draft), "save");
    }

    public Draft attach(String slug, UUID reference, Long typeId, DocumentRequest.Upload input) {
        var draft = require(CallerContext.require(slug, true), reference);
        check(draft, input.version());
        files.replace(draft, typeId, input);
        return saved(draft, "attach");
    }

    public Draft remove(String slug, UUID reference, Long typeId, Long version) {
        var draft = require(CallerContext.require(slug, true), reference);
        check(draft, version);
        files.replace(draft, typeId, null);
        return saved(draft, "remove");
    }

    public void discard(String slug, UUID reference, Long version) {
        var draft = require(CallerContext.require(slug, true), reference);
        check(draft, version);
        files.clear(draft);
        draft.setPayload(null);
        recordWrite(draft, "discard");
    }

    public StudentResponse submit(String slug, UUID reference, EntryRequest.Confirm input) {
        var caller = CallerContext.require(slug, true);
        var draft = require(caller, reference);
        if (draft.getStudentId() != null) return students.get(slug, draft.getStudentId());
        check(draft, input.version());
        var entry = entry(draft);
        var student = mapper.confirmed(entry.student(), input.duplicateOverrideReason());
        if (!validator.validate(student).isEmpty()) throw new BadRequestException("Check student details and the main contact.");
        var sections = EntrySections.parse(entry, perm, json);
        EntrySections.checkPrimary(sections.get(StudentSection.PARENTS), student.parent());
        var created = students.create(slug, student);
        Long version = created.version();
        for (var section : sections.entrySet()) {
            var custom = entry.sections().get(section.getKey().path()).customValues();
            var edit = new ProfileRequest.Edit<>(version, null, section.getValue(), custom == null ? null : new Patch<>(custom));
            version = profiles.save(slug, created.id(), edit).version();
        }
        files.publish(caller, draft, created.id());
        draft.setStudentId(created.id());
        draft.setPayload(null);
        recordWrite(draft, "submit");
        return students.get(slug, created.id());
    }
}
