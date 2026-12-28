package com.student.management.students.service.impl;

import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.request.CreateStudentRequest.ParentContact;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.StudentProfile.*;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.util.BirthDateWords;
import com.student.management.students.service.FamilySectionService;
import com.student.management.students.service.HealthSectionService;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.service.ProfileSectionService;
import com.student.management.students.validation.ProfileFields;
import com.student.management.students.validation.ProfileRequirements;
import com.student.management.students.validation.ProfileSections;
import com.student.management.students.entity.Student;
import com.student.management.students.repository.*;
import com.student.management.students.security.StudentSection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.student.management.students.security.StudentSection.*;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class ProfileSectionServiceImpl implements ProfileSectionService {
    private final PersonalDetailsRepository personal;
    private final AddressDetailsRepository addresses;
    private final PreviousInstitutionRepository previous;
    private final EmergencyContactRepository emergency;
    private final HealthDetailsRepository health;
    private final ParentDetailsRepository parents;
    private final StudentMapper studentMapper;
    private final ProfileMapper mapper;
    private final FamilySectionService family;
    private final HealthSectionService healthSection;
    private final ProfileCompletionService completion;

    @Override
    public void initialize(Student student, ParentContact parent, String mobile) {
        Long org = student.getOrganizationId(), id = student.getId();
        var details = personal.save(mapper.newPersonal(org, id, BirthDateWords.format(student.getDateOfBirth())));
        addresses.save(mapper.newAddress(org, id));
        emergency.save(mapper.newEmergency(org, id));
        previous.save(mapper.newPrevious(org, id));
        health.save(mapper.newHealth(org, id));
        parents.save(studentMapper.primaryContact(org, id, parent, mobile));
        completion.initialize(student, details);
    }

    /** Derive authorization from the typed route, never from a section name supplied in JSON. */
    @Override
    public StudentSection section(ProfileRequest.Data request) {
        return switch (request) {
            case ProfileRequest.Personal ignored -> PERSONAL;
            case ProfileRequest.Address ignored -> ADDRESS;
            case ProfileRequest.Family ignored -> PARENTS;
            case ProfileRequest.Previous ignored -> PREVIOUS;
            case ProfileRequest.Health ignored -> HEALTH;
            case ProfileRequest.Documents ignored -> DOCUMENTS;
            case ProfileRequest.Custom ignored -> CUSTOM;
        };
    }

    /** Load only the requested section. Address needs a single phone number, not all guardian records. */
    @Override
    public Data read(Student s, StudentSection section, boolean admin) {
        Long org = s.getOrganizationId(), id = s.getId();
        return switch (section) {
            case PERSONAL -> mapper.personal(s, personal.findByOrganizationIdAndStudentId(org, id));
            case ADDRESS -> {
                var row = addresses.withPrimaryContact(org, id);
                yield mapper.address(row.address(), row.mobile());
            }
            case PARENTS -> mapper.family(family.read(s), admin);
            case HEALTH -> healthSection.read(s);
            case PREVIOUS -> mapper.previous(previous.findByOrganizationIdAndStudentId(org, id));
            case DOCUMENTS, CUSTOM -> new ExtraFields();
        };
    }

    /** Use the merged entities for both the response and completion; never re-read the edited section. */
    @Override
    public Data edit(Student s, ProfileRequest.Data request, List<ProfileFields.Change> changes, boolean admin,
                     ProfileCompletionService.Snapshot snapshot) {
        Long org = s.getOrganizationId(), id = s.getId();
        var fields = new ProfileFields(section(request).code(), changes);
        return switch (request) {
            case ProfileRequest.Personal data -> {
                var details = personal.findByOrganizationIdAndStudentId(org, id);
                ProfileSections.personal(fields, s, details, data);
                snapshot.update(PERSONAL, ProfileRequirements.personal(s, details));
                snapshot.updateHealth(details.getSpecialNeeds());
                snapshot.updateDocumentCondition(PERSONAL, details.getCategoryBenefitClaimed());
                yield mapper.personal(s, details);
            }
            case ProfileRequest.Address data -> {
                var row = addresses.withPrimaryContact(org, id);
                var address = row.address();
                ProfileSections.address(fields, address, data);
                snapshot.update(ADDRESS, ProfileRequirements.address(address));
                yield mapper.address(address, row.mobile());
            }
            case ProfileRequest.Health data -> healthSection.edit(s, data, changes, snapshot);
            case ProfileRequest.Documents ignored -> new ExtraFields();
            case ProfileRequest.Custom ignored -> new ExtraFields();
            case ProfileRequest.Family data -> {
                var household = family.edit(s, data, changes, admin);
                snapshot.update(PARENTS, ProfileRequirements.parents(household.contacts(), household.emergency()));
                yield mapper.family(household, admin);
            }
            case ProfileRequest.Previous data -> {
                var institution = previous.findByOrganizationIdAndStudentId(org, id);
                ProfileSections.previous(fields, institution, data);
                snapshot.update(PREVIOUS, completion.previousProgress(s, institution));
                snapshot.updateDocumentCondition(PREVIOUS, institution.getFirstTimeAdmission());
                yield mapper.previous(institution);
            }
        };
    }

    @Override
    public Section response(Student student, StudentSection section, boolean canUpdate, boolean college, Data data,
                            List<Answer> customFields) {
        String label = switch (section) {
            case PERSONAL -> "Personal";
            case ADDRESS -> "Address";
            case PARENTS -> "Parents & Guardians";
            case HEALTH -> "Health";
            case PREVIOUS -> college ? "Previous college" : "Previous school";
            case DOCUMENTS -> "Documents";
            case CUSTOM -> "Custom";
        };
        return mapper.section(student.getVersion(), section.path(), label, canUpdate, data, customFields);
    }
}
