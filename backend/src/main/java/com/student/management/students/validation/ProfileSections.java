package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.util.BirthDateWords;
import com.student.management.students.util.StudentNames;
import com.student.management.students.entity.AddressDetails;
import com.student.management.students.entity.PersonalDetails;
import com.student.management.students.entity.PreviousInstitution;
import com.student.management.students.entity.Student;
import com.student.management.students.enums.Gender;

import java.util.Arrays;
import java.util.Objects;

public final class ProfileSections {
    private ProfileSections() {}

    /** Validate the merged identity, not just the fields supplied in this request. */
    public static void personal(ProfileFields f, Student s, PersonalDetails p, ProfileRequest.Personal d) {
        f.text("firstName", d.firstName(), s.getFirstName(), s::setFirstName, 100, ProfileSections::name);
        f.text("middleName", d.middleName(), s.getMiddleName(), s::setMiddleName, 100, ProfileSections::name);
        f.text("lastName", d.lastName(), s.getLastName(), s::setLastName, 100, ProfileSections::name);
        f.flag("singleName", d.singleName(), s.isSingleName(), s::setSingleName, false);
        f.date("dateOfBirth", d.dateOfBirth(), s.getDateOfBirth(), s::setDateOfBirth);
        f.choice("gender", d.gender(), s.getGender(), s::setGender, Arrays.stream(Gender.values()).map(Enum::name).toArray(String[]::new));
        if (s.getFirstName() == null || (!s.isSingleName() && s.getLastName() == null)) {
            throw new BadRequestException("First name and, unless single name is selected, last name are required.");
        }
        if (s.getDateOfBirth() == null || s.getDateOfBirth().getYear() < 1 || s.getGender() == null) {
            throw new BadRequestException("Date of birth and gender are required.");
        }
        String fullName = StudentNames.fullName(s);
        if (fullName.length() > 300) throw new BadRequestException("Full name cannot exceed 300 characters.");
        s.setFullName(fullName);
        p.setDobInWords(BirthDateWords.format(s.getDateOfBirth()));
        f.text("nameAsPerGovtId", d.nameAsPerGovtId(), p.getNameAsPerGovtId(), p::setNameAsPerGovtId, 300);
        f.text("nickname", d.nickname(), p.getNickname(), p::setNickname, 100);
        f.text("nameLocalScript", d.nameLocalScript(), p.getNameLocalScript(), p::setNameLocalScript, 300);
        f.lookup("nationalityCode", d.nationalityCode(), p.getNationalityCode(), p::setNationalityCode);
        f.lookup("motherTongueCode", d.motherTongueCode(), p.getMotherTongueCode(), p::setMotherTongueCode);
        f.text("placeOfBirth", d.placeOfBirth(), p.getPlaceOfBirth(), p::setPlaceOfBirth, 200);
        f.text("religion", d.religion(), p.getReligion(), p::setReligion, 500);
        f.choice("socialCategory", d.socialCategory(), p.getSocialCategory(), p::setSocialCategory, "GENERAL", "SC", "ST", "OBC", "EWS");
        f.flag("categoryBenefitClaimed", d.categoryBenefitClaimed(), p.getCategoryBenefitClaimed(), p::setCategoryBenefitClaimed, true);
        f.choice("minorityStatus", d.minorityStatus(), p.getMinorityStatus(), p::setMinorityStatus, "Y", "N");
        f.text("bloodGroup", d.bloodGroup(), p.getBloodGroup(), p::setBloodGroup, 20);
        f.text("identificationMarks", d.identificationMarks(), p.getIdentificationMarks(), p::setIdentificationMarks, 500);
        f.choice("specialNeeds", d.specialNeeds(), p.getSpecialNeeds(), p::setSpecialNeeds, "Y", "N");
        f.text("specialNeedsType", d.specialNeedsType(), p.getSpecialNeedsType(), p::setSpecialNeedsType, 500);
        f.text("birthCertificateNumber", d.birthCertificateNumber(), p.getBirthCertificateNumber(), p::setBirthCertificateNumber, 50);
        String previousId = p.getGovernmentId();
        f.text("governmentId", d.governmentId(), previousId, p::setGovernmentId, 100);
        Boolean consent = d.governmentIdConsent() == null ? null : d.governmentIdConsent().value();
        if (p.getGovernmentId() != null && !Objects.equals(previousId, p.getGovernmentId()) && !Boolean.TRUE.equals(consent)) {
            throw new BadRequestException("Consent is required to record a government ID.");
        }
        f.text("pen", d.pen(), p.getPen(), p::setPen, 100);
        f.text("apaar", d.apaar(), p.getApaar(), p::setApaar, 100);
        f.phone("studentMobile", d.studentMobile(), p.getStudentMobile(), p::setStudentMobile);
        f.email("studentEmail", d.studentEmail(), p.getStudentEmail(), p::setStudentEmail);
    }

    private static String name(String value) {
        if (!value.matches(CreateStudentRequest.Names.PATTERN)) throw new BadRequestException(CreateStudentRequest.Names.MESSAGE);
        return value;
    }

    /** Keep both addresses independently editable; the primary mobile is derived, never writable here. */
    public static void address(ProfileFields f, AddressDetails a, ProfileRequest.Address d) {
        f.text("currentLine1", d.currentLine1(), a.getCurrentLine1(), a::setCurrentLine1, 200);
        f.text("currentLine2", d.currentLine2(), a.getCurrentLine2(), a::setCurrentLine2, 200);
        f.text("currentCity", d.currentCity(), a.getCurrentCity(), a::setCurrentCity, 100);
        f.text("currentDistrict", d.currentDistrict(), a.getCurrentDistrict(), a::setCurrentDistrict, 100);
        f.text("currentState", d.currentState(), a.getCurrentState(), a::setCurrentState, 100);
        f.text("currentPinCode", d.currentPinCode(), a.getCurrentPinCode(), a::setCurrentPinCode, 12);
        f.text("currentCountry", d.currentCountry(), a.getCurrentCountry(), a::setCurrentCountry, 100);
        f.flag("permanentSameAsCurrent", d.permanentSameAsCurrent(), a.isPermanentSameAsCurrent(), a::setPermanentSameAsCurrent, false);
        f.text("permanentLine1", d.permanentLine1(), a.getPermanentLine1(), a::setPermanentLine1, 200);
        f.text("permanentLine2", d.permanentLine2(), a.getPermanentLine2(), a::setPermanentLine2, 200);
        f.text("permanentCity", d.permanentCity(), a.getPermanentCity(), a::setPermanentCity, 100);
        f.text("permanentDistrict", d.permanentDistrict(), a.getPermanentDistrict(), a::setPermanentDistrict, 100);
        f.text("permanentState", d.permanentState(), a.getPermanentState(), a::setPermanentState, 100);
        f.text("permanentPinCode", d.permanentPinCode(), a.getPermanentPinCode(), a::setPermanentPinCode, 12);
        f.text("permanentCountry", d.permanentCountry(), a.getPermanentCountry(), a::setPermanentCountry, 100);
        f.choice("residenceType", d.residenceType(), a.getResidenceType(), a::setResidenceType, "OWN", "RENTED", "HOSTEL", "OTHER");
        f.choice("urbanRural", d.urbanRural(), a.getUrbanRural(), a::setUrbanRural, "URBAN", "RURAL");
        f.coordinate("mapLatitude", d.mapLatitude(), a.getMapLatitude(), a::setMapLatitude, 90);
        f.coordinate("mapLongitude", d.mapLongitude(), a.getMapLongitude(), a::setMapLongitude, 180);
        f.phone("alternateContactNumber", d.alternateContactNumber(), a.getAlternateContactNumber(), a::setAlternateContactNumber);
        f.email("familyEmail", d.familyEmail(), a.getFamilyEmail(), a::setFamilyEmail);
    }

    /** Accept staged entry. Admission owns entrance score; missing transfer details affect readiness only. */
    public static void previous(ProfileFields f, PreviousInstitution p, ProfileRequest.Previous d) {
        f.flag("firstTimeAdmission", d.firstTimeAdmission(), p.getFirstTimeAdmission(), p::setFirstTimeAdmission, true);
        f.text("institutionName", d.institutionName(), p.getInstitutionName(), p::setInstitutionName, 200);
        f.lookup("boardOrUniversity", d.boardOrUniversity(), p.getBoardOrUniversity(), p::setBoardOrUniversity);
        f.text("lastClassCompleted", d.lastClassCompleted(), p.getLastClassCompleted(), p::setLastClassCompleted, 100);
        f.text("lastYearAttended", d.lastYearAttended(), p.getLastYearAttended(), p::setLastYearAttended, 20);
        f.text("tcNumber", d.tcNumber(), p.getTcNumber(), p::setTcNumber, 50);
        f.date("tcDate", d.tcDate(), p.getTcDate(), p::setTcDate);
        f.text("addressCity", d.addressCity(), p.getAddressCity(), p::setAddressCity, 300);
        f.lookup("mediumOfInstruction", d.mediumOfInstruction(), p.getMediumOfInstruction(), p::setMediumOfInstruction);
        f.text("lastResult", d.lastResult(), p.getLastResult(), p::setLastResult, 100);
        f.text("reasonForLeaving", d.reasonForLeaving(), p.getReasonForLeaving(), p::setReasonForLeaving, 500);
        f.text("languagesStudied", d.languagesStudied(), p.getLanguagesStudied(), p::setLanguagesStudied, 300);
        f.text("registrationNumber", d.registrationNumber(), p.getRegistrationNumber(), p::setRegistrationNumber, 100);
        f.text("achievements", d.achievements(), p.getAchievements(), p::setAchievements, 5000);
        f.text("coCurricularInterests", d.coCurricularInterests(), p.getCoCurricularInterests(), p::setCoCurricularInterests, 500);
        f.text("learningSupportNote", d.learningSupportNote(), p.getLearningSupportNote(), p::setLearningSupportNote, 5000);
    }
}
