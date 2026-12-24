package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Address section, one row per student. Permanent address fields are used only when not same as current. */
@Entity
@Table(name = "sd_address")
@Getter
@Setter
@NoArgsConstructor
public class AddressDetails extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "current_line1", length = 200)
    private String currentLine1;

    @Column(name = "current_line2", length = 200)
    private String currentLine2;

    @Column(name = "current_city", length = 100)
    private String currentCity;

    @Column(name = "current_district", length = 100)
    private String currentDistrict;

    @Column(name = "current_state", length = 100)
    private String currentState;

    @Column(name = "current_pin_code", length = 12)
    private String currentPinCode;

    @Column(name = "current_country", length = 100)
    private String currentCountry;

    @Column(name = "permanent_same_as_current", nullable = false)
    private boolean permanentSameAsCurrent = true;

    @Column(name = "permanent_line1", length = 200)
    private String permanentLine1;

    @Column(name = "permanent_line2", length = 200)
    private String permanentLine2;

    @Column(name = "permanent_city", length = 100)
    private String permanentCity;

    @Column(name = "permanent_district", length = 100)
    private String permanentDistrict;

    @Column(name = "permanent_state", length = 100)
    private String permanentState;

    @Column(name = "permanent_pin_code", length = 12)
    private String permanentPinCode;

    @Column(name = "permanent_country", length = 100)
    private String permanentCountry;

    @Column(name = "residence_type", length = 20)
    private String residenceType;

    @Column(name = "urban_rural", length = 10)
    private String urbanRural;

    @Column(name = "map_latitude", precision = 9, scale = 6)
    private BigDecimal mapLatitude;

    @Column(name = "map_longitude", precision = 9, scale = 6)
    private BigDecimal mapLongitude;

    @Column(name = "alternate_contact_number", length = 20)
    private String alternateContactNumber;

    @Column(name = "family_email", length = 150)
    private String familyEmail;
}
