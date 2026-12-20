package com.student.management.communication.repository;

import com.student.management.communication.entity.EventChannelRule;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EventChannelRuleRepository extends Repository<EventChannelRule, Long> {
    EventChannelRule save(EventChannelRule rule);

    @Query("""
            SELECT r
            FROM EventChannelRule r
            WHERE r.organizationId = :organizationId
            """)
    List<EventChannelRule> findAllRules(@Param("organizationId") Long organizationId);

    @Query("""
            SELECT r
            FROM EventChannelRule r
            WHERE r.organizationId = :organizationId
              AND r.eventCode = :eventCode
            """)
    Optional<EventChannelRule> findEventRule(@Param("organizationId") Long organizationId,
                                             @Param("eventCode") String eventCode);
}
