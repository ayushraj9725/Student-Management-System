package com.student.management.students.repository;

import com.student.management.students.entity.EntryDraft;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface EntryDraftRepository extends Repository<EntryDraft, Long> {
    EntryDraft save(EntryDraft draft);

    @Query("select d from EntryDraft d where d.organizationId=:organizationId and d.ownerId=:owner and d.studentId is null and d.payload is not null order by d.updatedAt desc, d.id desc")
    Page<EntryDraft> list(@Param("organizationId") Long organizationId, @Param("owner") Long owner, Pageable page);

    @Query("select d from EntryDraft d where d.organizationId=:organizationId and d.ownerId=:owner and d.reference=:reference and d.payload is not null")
    Optional<EntryDraft> read(@Param("organizationId") Long organizationId, @Param("owner") Long owner, @Param("reference") UUID reference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from EntryDraft d where d.organizationId=:organizationId and d.ownerId=:owner and d.reference=:reference")
    Optional<EntryDraft> lock(@Param("organizationId") Long organizationId, @Param("owner") Long owner, @Param("reference") UUID reference);
}
