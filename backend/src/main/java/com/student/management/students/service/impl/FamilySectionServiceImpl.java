package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.students.dto.request.ProfileRequest.*;
import com.student.management.students.exception.ProfileValidationException;
import com.student.management.students.entity.ParentDetails;
import com.student.management.students.entity.PickupPerson;
import com.student.management.students.entity.Student;
import com.student.management.students.enums.ParentRelationship;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.repository.EmergencyContactRepository;
import com.student.management.students.repository.ParentDetailsRepository;
import com.student.management.students.repository.PickupPersonRepository;
import com.student.management.students.service.FamilySectionService;
import com.student.management.students.validation.ProfileFields;
import com.student.management.students.validation.ProfileFields.Change;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class FamilySectionServiceImpl implements FamilySectionService {
    private final ParentDetailsRepository parents;
    private final EmergencyContactRepository emergencies;
    private final PickupPersonRepository pickups;
    private final ProfileMapper mapper;

    /** All three lists/records use the same verified tenant and student. */
    @Override
    public Household read(Student student) {
        Long org = student.getOrganizationId(), id = student.getId();
        return new Household(parents.findAllByOrganizationIdAndStudentIdOrderByRelationship(org, id),
                pickups.findAllByOrganizationIdAndStudentIdOrderById(org, id),
                emergencies.findByOrganizationIdAndStudentId(org, id));
    }

    /** Supplied lists replace membership. Omitted lists and omitted fields on retained people stay untouched. */
    @Override
    public Household edit(Student student, Family data, List<Change> changes, boolean admin) {
        var current = read(student);
        var contacts = data.parents() == null ? current.contacts()
                : updateParents(student, current.contacts(), data.parents().value(), changes, admin);
        var people = data.pickupPersons() == null ? current.pickups()
                : updatePickups(student, current.pickups(), data.pickupPersons().value(), changes);
        var emergency = current.emergency();
        if (data.emergencyContact() != null) {
            var d = data.emergencyContact().value();
            if (d == null) throw new BadRequestException("Expected emergency contact details.");
            var f = new ProfileFields("parents.emergencyContact", changes);
            f.text("name", d.name(), emergency.getName(), emergency::setName, 200);
            f.text("relation", d.relation(), emergency.getRelation(), emergency::setRelation, 50);
            f.phone("phone", d.phone(), emergency.getPhone(), emergency::setPhone);
        }
        return new Household(contacts, people, emergency);
    }

    /** Relationship is the stable contact key. Primary, fee and pickup flags are independent. */
    private List<ParentDetails> updateParents(Student s, List<ParentDetails> current, List<Contact> input,
                                              List<Change> changes, boolean admin) {
        if (input == null || input.isEmpty()) throw new ProfileValidationException("contact_required", "Enter at least one responsible contact.");
        Map<String, ParentDetails> byRole = current.stream().collect(Collectors.toMap(ParentDetails::getRelationship, Function.identity()));
        List<ParentDetails> result = new ArrayList<>();
        Set<ParentRelationship> seen = EnumSet.noneOf(ParentRelationship.class);
        for (Contact data : input) {
            var relationship = data == null || data.relationship() == null ? null : data.relationship().value();
            if (relationship == null || !seen.add(relationship)) {
                throw new ProfileValidationException("invalid_relationship", "Invalid or repeated contact relationship.");
            }
            String role = relationship.name();
            ParentDetails p = byRole.remove(role);
            if (p == null) {
                p = mapper.newContact(s.getOrganizationId(), s.getId(), role);
                changes.add(new Change("parents." + role + ".relationship", null, role));
            }
            editContact(p, data, changes, admin);
            if (p.getFullName() == null) throw new ProfileValidationException("contact_name_required", "Contact name is required.");
            if (p.isPrimary() && p.getMobile() == null) {
                throw new ProfileValidationException("primary_mobile_required", "Primary contact mobile is required.");
            }
            result.add(p);
        }
        long primary = result.stream().filter(ParentDetails::isPrimary).count();
        if (primary != 1) {
            throw new ProfileValidationException(primary == 0 ? "primary_required" : "multiple_primary_contacts",
                    "Select exactly one primary contact.");
        }
        for (ParentDetails p : byRole.values()) {
            if (!admin && p.getCustodyNote() != null) throw new ForbiddenException("An administrator must remove this contact.");
            recordRemoval(p, changes);
        }
        if (!byRole.isEmpty()) {
            parents.deleteContacts(s.getOrganizationId(), s.getId(), byRole.keySet());
        }
        result.stream().filter(p -> p.getId() == null).forEach(parents::save);
        result.sort(Comparator.comparing(ParentDetails::getRelationship));
        return result;
    }

    private void editContact(ParentDetails p, Contact d, List<Change> changes, boolean admin) {
        var f = new ProfileFields("parents." + p.getRelationship(), changes);
        if (!admin && d.custodyNote() != null) throw new ForbiddenException("Custody notes require administrator access.");
        f.text("fullName", d.fullName(), p.getFullName(), p::setFullName, 200);
        f.phone("mobile", d.mobile(), p.getMobile(), p::setMobile);
        f.email("email", d.email(), p.getEmail(), p::setEmail);
        f.flag("primary", d.primary(), p.isPrimary(), p::setPrimary, false);
        f.flag("feePayer", d.feePayer(), p.isFeePayer(), p::setFeePayer, false);
        f.text("qualification", d.qualification(), p.getQualification(), p::setQualification, 100);
        f.text("occupation", d.occupation(), p.getOccupation(), p::setOccupation, 100);
        f.text("organisationDesignation", d.organisationDesignation(), p.getOrganisationDesignation(), p::setOrganisationDesignation, 200);
        f.text("annualIncome", d.annualIncome(), p.getAnnualIncome(), p::setAnnualIncome, 100);
        f.text("governmentId", d.governmentId(), p.getGovernmentId(), p::setGovernmentId, 100);
        f.text("addressText", d.addressText(), p.getAddressText(), p::setAddressText, 500);
        f.flag("canPickup", d.canPickup(), p.isCanPickup(), p::setCanPickup, false);
        f.text("custodyNote", d.custodyNote(), p.getCustodyNote(), p::setCustodyNote, 5000);
        f.text("preferredLanguage", d.preferredLanguage(), p.getPreferredLanguage(), p::setPreferredLanguage, 30);
        f.choice("preferredChannel", d.preferredChannel(), p.getPreferredChannel(), p::setPreferredChannel, "SMS", "APP", "EMAIL", "WHATSAPP");
    }

    /** Supplied IDs must belong to this student and may only be used once. */
    private List<PickupPerson> updatePickups(Student s, List<PickupPerson> current, List<Pickup> input, List<Change> changes) {
        if (input == null) throw new BadRequestException("Expected a list of pickup people.");
        var byId = current.stream().collect(Collectors.toMap(PickupPerson::getId, Function.identity()));
        List<PickupPerson> result = new ArrayList<>();
        for (Pickup data : input) {
            if (data == null) throw new BadRequestException("Expected pickup details.");
            Long id = data.id() == null ? null : data.id().value();
            PickupPerson person;
            if (id == null) {
                String name = data.name() == null ? null : data.name().value();
                if (name == null || name.isBlank() || name.length() > 200 || name.indexOf(0) >= 0) {
                    throw new BadRequestException("Enter a pickup name of up to 200 characters.");
                }
                person = pickups.save(mapper.newPickup(s.getOrganizationId(), s.getId(), name.strip()));
                changes.add(new Change("parents.pickup." + person.getId() + ".name", null, person.getName()));
            } else {
                if ((person = byId.remove(id)) == null) {
                    throw new BadRequestException("Invalid or repeated pickup person.");
                }
            }
            var f = new ProfileFields("parents.pickup." + person.getId(), changes);
            f.text("name", data.name(), person.getName(), person::setName, 200);
            f.text("relation", data.relation(), person.getRelation(), person::setRelation, 50);
            f.phone("phone", data.phone(), person.getPhone(), person::setPhone);
            if (person.getName() == null) throw new BadRequestException("Pickup name is required.");
            result.add(person);
        }
        for (var person : byId.values()) {
            var f = new ProfileFields("parents.pickup." + person.getId(), changes);
            f.removed("name", person.getName());
            f.removed("relation", person.getRelation());
            f.removed("phone", person.getPhone());
        }
        if (!byId.isEmpty()) {
            pickups.deletePickups(s.getOrganizationId(), s.getId(), byId.keySet());
        }
        result.sort(Comparator.comparing(PickupPerson::getId));
        return result;
    }

    private void recordRemoval(ParentDetails p, List<Change> changes) {
        var f = new ProfileFields("parents." + p.getRelationship(), changes);
        f.removed("relationship", p.getRelationship());
        f.removed("fullName", p.getFullName());
        f.removed("mobile", p.getMobile());
        f.removed("email", p.getEmail());
        f.removed("primary", p.isPrimary());
        f.removed("feePayer", p.isFeePayer());
        f.removed("qualification", p.getQualification());
        f.removed("occupation", p.getOccupation());
        f.removed("organisationDesignation", p.getOrganisationDesignation());
        f.removed("annualIncome", p.getAnnualIncome());
        f.removed("governmentId", p.getGovernmentId());
        f.removed("addressText", p.getAddressText());
        f.removed("canPickup", p.isCanPickup());
        f.removed("custodyNote", p.getCustodyNote());
        f.removed("preferredLanguage", p.getPreferredLanguage());
        f.removed("preferredChannel", p.getPreferredChannel());
    }
}
