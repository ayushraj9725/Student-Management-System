package com.student.management.students.repository;

import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

public interface StudentRetentionRepository extends Repository<Student, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Student s where s.organizationId = :organizationId and s.status in :exits
            and s.exitDate < :cutoff and s.pseudonymisedAt is null order by s.id
            """)
    List<Student> lockExpired(@Param("organizationId") Long org, @Param("exits") List<StudentStatus> exits,
                              @Param("cutoff") LocalDate cutoff, Pageable page);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Student set firstName='Removed', middleName=null, lastName=null, fullName='Removed', singleName=true,
            admissionNumber=null, dateOfBirth=:placeholder, gender='PREFER_NOT_TO_SAY', medicalAlert=false,
            readyForRegistration=false, pseudonymisedAt=:now, updatedAt=:now, updatedBy=null, version=version+1
            where organizationId=:organizationId and id in :ids and pseudonymisedAt is null
            """)
    int finish(@Param("organizationId") Long org, @Param("ids") List<Long> ids,
               @Param("placeholder") LocalDate placeholder, @Param("now") ZonedDateTime now);

    @Modifying
    @Query("""
            update PersonalDetails set nameAsPerGovtId=null, nickname=null, nameLocalScript=null, dobInWords=null,
            nationalityCode=null, motherTongueCode=null, placeOfBirth=null, religion=null, socialCategory=null,
            categoryBenefitClaimed=null, minorityStatus=null, bloodGroup=null, identificationMarks=null, specialNeeds=null,
            specialNeedsType=null, birthCertificateNumber=null, governmentId=null, pen=null, apaar=null, studentMobile=null,
            studentEmail=null, photoDocumentId=null where organizationId=:organizationId and studentId in :ids
            """)
    void personal(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update AddressDetails set currentLine1=null, currentLine2=null, currentCity=null, currentDistrict=null,
            currentState=null, currentPinCode=null, currentCountry=null, permanentSameAsCurrent=true, permanentLine1=null,
            permanentLine2=null, permanentCity=null, permanentDistrict=null, permanentState=null, permanentPinCode=null,
            permanentCountry=null, residenceType=null, urbanRural=null, mapLatitude=null, mapLongitude=null,
            alternateContactNumber=null, familyEmail=null where organizationId=:organizationId and studentId in :ids
            """)
    void addresses(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update ParentDetails p set p.fullName=null, p.mobile=null, p.email=null, p.primary=false, p.feePayer=false,
            p.qualification=null, p.occupation=null, p.organisationDesignation=null, p.annualIncome=null, p.governmentId=null,
            p.addressText=null, p.photoStorageKey=null, p.canPickup=false, p.custodyNote=null, p.preferredLanguage=null,
            p.preferredChannel=null where p.organizationId=:organizationId and p.studentId in :ids
            """)
    void parents(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("update EmergencyContact set name=null, relation=null, phone=null where organizationId=:organizationId and studentId in :ids")
    void emergency(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update PickupPerson set name='Removed', relation=null, phone=null, photoStorageKey=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void pickup(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update PreviousInstitution set firstTimeAdmission=null, institutionName=null, boardOrUniversity=null,
            lastClassCompleted=null, lastYearAttended=null, tcNumber=null, tcDate=null, addressCity=null,
            mediumOfInstruction=null, lastResult=null, reasonForLeaving=null, languagesStudied=null, registrationNumber=null,
            entranceScore=null, achievements=null, coCurricularInterests=null, learningSupportNote=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void previous(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update HealthDetails set emergencyTreatmentConsent=null, hospitalDoctorName=null, hospitalDoctorPhone=null,
            allergies=null, chronicConditions=null, medication=null, vaccinationNote=null, visionHearingSpeech=null,
            disabilityType=null, disabilityPercent=null, disabilityCertificateDetails=null, supportPlan=null,
            dietaryRestrictions=null, insuranceProvider=null, insurancePolicyNumber=null, counsellingNote=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void health(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update HealthMeasurement set measuredOn=:placeholder, heightCm=null, weightKg=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void measurements(@Param("organizationId") Long org, @Param("ids") List<Long> ids, @Param("placeholder") LocalDate placeholder);

    @Modifying
    @Query("update CustomFieldValue set fieldValue=null where organizationId=:organizationId and studentId in :ids")
    void answers(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("update SectionCompletion set missingItems=null where organizationId=:organizationId and studentId in :ids")
    void completion(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update StudentChangeLog set oldValue=null, newValue=null, reason=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void changes(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("update StudentStatusHistory set reason=null where organizationId=:organizationId and studentId in :ids")
    void history(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update StudentDuplicateOverride set reason='Removed'
            where organizationId=:organizationId and (studentId in :ids or matchedStudentId in :ids)
            """)
    void overrides(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update StudentDocument set documentNumber=null, issueDate=null, expiryDate=null, rejectionReason=null
            where organizationId=:organizationId and studentId in :ids
            """)
    void documents(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Modifying
    @Query("""
            update StudentDocumentFile f set f.fileName='Removed', f.checksum='Removed', f.current=false,
            f.documentNumber=null, f.issueDate=null, f.expiryDate=null, f.rejectionReason=null
            where f.organizationId=:organizationId and f.studentDocumentId in
            (select d.id from StudentDocument d where d.organizationId=:organizationId and d.studentId in :ids)
            """)
    void files(@Param("organizationId") Long org, @Param("ids") List<Long> ids);
}
