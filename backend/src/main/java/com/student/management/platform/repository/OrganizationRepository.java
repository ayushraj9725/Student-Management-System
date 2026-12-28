package com.student.management.platform.repository;

import com.student.management.platform.entity.Organization;
import com.student.management.platform.api.OrganizationDirectory.Institution;
import com.student.management.platform.enums.OrganizationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    @Query("select o.id from Organization o where o.id > :afterId order by o.id")
    List<Long> retentionIdsAfter(@Param("afterId") long afterId, Pageable page);

    interface TenantSummary {
        Long getId();
        String getSlug();
        String getName();
        OrganizationStatus getStatus();
    }

    @Query("""
            SELECT o.id AS id, o.slug AS slug, o.name AS name, o.status AS status
            FROM Organization o
            WHERE o.id = :organizationId
            """)
    Optional<TenantSummary> findTenantSummary(@Param("organizationId") Long organizationId);

    @Query("""
            select (o.status = com.student.management.platform.enums.OrganizationStatus.SUSPENDED),
                   (o.institutionType = com.student.management.platform.enums.InstitutionType.COLLEGE)
            from Organization o where o.id = :organizationId
            """)
    Optional<Institution> findInstitution(@Param("organizationId") Long organizationId);

    @Query("""
            SELECT o.id AS id, o.slug AS slug, o.name AS name, o.status AS status
            FROM Organization o
            WHERE o.slug = :slug
            """)
    Optional<TenantSummary> findTenantSummaryBySlug(@Param("slug") String slug);

    @Query("""
            SELECT COUNT(o)
            FROM Organization o
            JOIN o.enabledApplications a
            WHERE o.id = :organizationId
              AND a = :applicationCode
            """)
    long countEnabledApplication(@Param("organizationId") Long organizationId,
                                 @Param("applicationCode") String applicationCode);

    Optional<Organization> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
