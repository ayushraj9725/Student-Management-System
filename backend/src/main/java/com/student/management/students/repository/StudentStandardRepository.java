package com.student.management.students.repository;

import com.student.management.students.entity.StudentStandard;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentStandardRepository extends Repository<StudentStandard, Long> {

    StudentStandard save(StudentStandard standard);

    @Query("select s from StudentStandard s where s.organizationId = :organizationId and s.id = :id")
    Optional<StudentStandard> findByIdAndOrganizationId(@Param("id") Long id, @Param("organizationId") Long organizationId);

    @Query("""
            select s.id from StudentStandard s where s.organizationId = :organizationId and s.active = true
            order by s.sortOrder, s.name, s.id limit 1
            """)
    Optional<Long> firstActiveId(@Param("organizationId") Long organizationId);

    @Query("select s from StudentStandard s where s.organizationId = :organizationId order by s.sortOrder, s.name, s.id")
    List<StudentStandard> findAllByOrganizationIdOrderBySortOrderAscNameAsc(@Param("organizationId") Long organizationId);

    @Query("select s from StudentStandard s where s.organizationId = :organizationId and s.id in :ids")
    List<StudentStandard> findAllByOrganizationIdAndIdIn(@Param("organizationId") Long organizationId,
                                                        @Param("ids") Collection<Long> ids);

    @Query("select count(s) from StudentStandard s where s.organizationId = :organizationId")
    long countByOrganizationId(@Param("organizationId") Long organizationId);

    @Query("select count(s) > 0 from StudentStandard s where s.organizationId = :organizationId and upper(s.name) = upper(:name)")
    boolean existsByOrganizationIdAndNameIgnoreCase(@Param("organizationId") Long organizationId, @Param("name") String name);

    @Query("""
            select count(s) > 0 from StudentStandard s
            where s.organizationId = :organizationId and upper(s.name) = upper(:name) and s.id <> :id
            """)
    boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(@Param("organizationId") Long organizationId,
                                                           @Param("name") String name, @Param("id") Long id);
}
