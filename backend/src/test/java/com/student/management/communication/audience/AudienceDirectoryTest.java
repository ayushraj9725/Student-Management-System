package com.student.management.communication.audience;

import com.student.management.iam.api.AudienceDirectory;
import com.student.management.iam.api.AudienceMember;
import com.student.management.iam.entity.*;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.AudienceDirectoryRepository;
import com.student.management.iam.service.impl.AudienceDirectoryImpl;
import com.student.management.iam.user.entity.User;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("h2")
class AudienceDirectoryTest {
    private final Long school = 501L;
    private final Long other = 502L;
    @Autowired private EntityManager em;
    private AudienceDirectory directory;
    private Long active1, active2, suspended, pending, rejected, foreign, noEmail;
    private Long groupInSchool, groupInOther, roleInSchool, platformRole;

    @BeforeEach
    void seed(@Autowired AudienceDirectoryRepository repository) {
        directory = new AudienceDirectoryImpl(repository);
        String tag = String.valueOf(System.nanoTime());
        active1 = member("a" + tag, school, MembershipStatus.ACTIVE, true);
        active2 = member("b" + tag, school, MembershipStatus.ACTIVE, true);
        suspended = member("c" + tag, school, MembershipStatus.SUSPENDED, true);
        pending = member("d" + tag, school, MembershipStatus.PENDING_APPROVAL, true);
        rejected = member("e" + tag, school, MembershipStatus.REJECTED, true);
        foreign = member("f" + tag, other, MembershipStatus.ACTIVE, true);
        noEmail = member("g" + tag, school, MembershipStatus.ACTIVE, false);
        groupInSchool = persist(new SchoolGroup(school, "Math " + tag, null)).getId();
        groupInOther = persist(new SchoolGroup(other, "Math " + tag, null)).getId();
        roleInSchool = persist(new Role(school, "Coordinator " + tag, null)).getId();
        platformRole = persist(new Role(null, "Template " + tag, null)).getId();
        enroll(active1, groupInSchool);
        enroll(suspended, groupInSchool);
        enroll(foreign, groupInOther);
        enroll(active2, groupInOther);
        persist(new GroupRoleMapping(groupInSchool, platformRole));
        persist(new MemberRoleMapping(membershipOf(active2), roleInSchool));
        persist(new MemberRoleMapping(membershipOf(suspended), roleInSchool));
        em.flush();
        em.clear();
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private Long member(String name, Long org, MembershipStatus status, boolean email) {
        var user = persist(User.builder().username(name).email(email ? name + "@school.example" : null)
                .password("unused-password").fullName("Person " + name).build());
        persist(new Membership(user.getId(), org, status));
        return user.getId();
    }

    private Long membershipOf(Long userId) {
        return em.createQuery("SELECT m.id FROM Membership m WHERE m.userId = :u", Long.class)
                .setParameter("u", userId).getSingleResult();
    }

    private void enroll(Long userId, Long groupId) {
        persist(new MembershipGroupMapping(membershipOf(userId), groupId));
    }

    private List<Long> ids(List<AudienceMember> members) {
        return members.stream().map(AudienceMember::userId).toList();
    }

    @Test
    void wholeSchoolReturnsOnlyItsActiveMembersInKeysetOrder() {
        assertEquals(List.of(active1, active2, noEmail), ids(directory.findAllActive(school, 0L, 200)));
        assertEquals(List.of(foreign), ids(directory.findAllActive(other, 0L, 200)));
        var first = directory.findAllActive(school, 0L, 2);
        assertEquals(List.of(active1, active2), ids(first));
        assertEquals(List.of(noEmail), ids(directory.findAllActive(school, active2, 2)));
        assertTrue(directory.findAllActive(school, noEmail, 2).isEmpty());
        assertNull(directory.findAllActive(school, 0L, 200).stream()
                .filter(m -> m.userId().equals(noEmail)).findFirst().orElseThrow().email());
    }

    @Test
    void chunkingVisitsEveryMemberExactlyOnce() {
        var visited = new ArrayList<Long>();
        Long cursor = 0L;
        List<AudienceMember> chunk;
        do {
            chunk = directory.findAllActive(school, cursor, 1);
            chunk.forEach(m -> visited.add(m.userId()));
            if (!chunk.isEmpty()) cursor = chunk.getLast().userId();
        } while (chunk.size() == 1);
        assertEquals(List.of(active1, active2, noEmail), visited);
    }

    @Test
    void individualUsersNeverCrossSchoolsOrIncludeInactiveMembers() {
        var all = List.of(active1, suspended, pending, rejected, foreign);
        assertEquals(List.of(active1), ids(directory.findActiveByUserIds(school, all, 0L, 200)));
        assertEquals(List.of(foreign), ids(directory.findActiveByUserIds(other, all, 0L, 200)));
    }

    @Test
    void groupsAreSchoolScopedAndSkipInactiveMembers() {
        assertEquals(List.of(active1), ids(directory.findActiveByGroupIds(school, List.of(groupInSchool), 0L, 200)));
        assertTrue(directory.findActiveByGroupIds(school, List.of(groupInOther), 0L, 200).isEmpty());
        assertEquals(List.of(active1), ids(directory.findActiveByGroupIds(school,
                List.of(groupInSchool, groupInOther), 0L, 200)));
    }

    @Test
    void rolesMatchDirectAndGroupInheritedAssignmentsOncePerPerson() {
        assertEquals(List.of(active2), ids(directory.findActiveByRoleIds(school, List.of(roleInSchool), 0L, 200)));
        assertEquals(List.of(active1), ids(directory.findActiveByRoleIds(school, List.of(platformRole), 0L, 200)));
        assertEquals(List.of(active1, active2), ids(directory.findActiveByRoleIds(school,
                List.of(roleInSchool, platformRole), 0L, 200)));
        assertTrue(directory.findActiveByRoleIds(other, List.of(roleInSchool), 0L, 200).isEmpty());
    }

    @Test
    void invalidArgumentsFailBeforeTouchingTheDatabase() {
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = stats.getPrepareStatementCount();
        assertThrows(IllegalArgumentException.class, () -> directory.findAllActive(null, 0L, 10));
        assertThrows(IllegalArgumentException.class, () -> directory.findAllActive(school, null, 10));
        assertThrows(IllegalArgumentException.class, () -> directory.findAllActive(school, 0L, 0));
        assertThrows(IllegalArgumentException.class, () -> directory.findAllActive(school, 0L, 201));
        assertThrows(IllegalArgumentException.class, () -> directory.findActiveByRoleIds(school, List.of(), 0L, 10));
        assertThrows(IllegalArgumentException.class, () -> directory.findActiveByGroupIds(school, null, 0L, 10));
        assertEquals(before, stats.getPrepareStatementCount());
    }

    @Test
    void eachChunkIsOneStatement() {
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = stats.getPrepareStatementCount();
        directory.findAllActive(school, 0L, 200);
        directory.findActiveByRoleIds(school, List.of(roleInSchool, platformRole), 0L, 200);
        assertEquals(2, stats.getPrepareStatementCount() - before);
    }
}
