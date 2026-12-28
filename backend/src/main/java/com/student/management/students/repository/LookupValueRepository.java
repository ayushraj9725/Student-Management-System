package com.student.management.students.repository;

import com.student.management.students.entity.LookupValue;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface LookupValueRepository extends Repository<LookupValue, Long> {
    LookupValue save(LookupValue value);

    @Query("""
            select v from LookupValue v where (v.organizationId is null or v.organizationId = :organizationId)
            and v.listCode = :listCode and (:includeInactive = true or v.active)
            order by v.sortOrder, v.label, v.code
            """)
    Page<LookupValue> choices(@Param("organizationId") Long organizationId, @Param("listCode") String listCode,
                              @Param("includeInactive") boolean includeInactive, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select v from LookupValue v where v.organizationId = :organizationId
            and v.listCode = :listCode and v.code = :code
            """)
    Optional<LookupValue> owned(@Param("organizationId") Long organizationId, @Param("listCode") String listCode,
                                @Param("code") String code);

    @Query("""
            select v from LookupValue v where (v.organizationId is null or v.organizationId = :organizationId)
            and v.listCode in :lists and v.code in :codes
            """)
    List<LookupValue> matching(@Param("organizationId") Long organizationId, @Param("lists") Set<String> lists,
                               @Param("codes") Set<String> codes);
}
