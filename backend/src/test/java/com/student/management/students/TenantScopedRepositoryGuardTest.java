package com.student.management.students;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guardrail: every Student Directory repository must be tenant scoped. It may not inherit findById, findAll,
 * deleteById and similar unscoped methods, and every method it declares must take the organization id
 * (method name contains "OrganizationId", or a @Query that uses :organizationId).
 */
class TenantScopedRepositoryGuardTest {

    private static final String REPOSITORY_PACKAGE = "com.student.management.students.repository";
    private static final Set<String> ALLOWED_WITHOUT_TENANT = Set.of("save", "saveAll");

    static List<String> violations(Class<?> repo) {
        List<String> problems = new ArrayList<>();
        for (Class<?> parent : repo.getInterfaces()) {
            if (!parent.equals(Repository.class)) {
                problems.add(repo.getSimpleName() + " extends " + parent.getSimpleName()
                        + " (inherits unscoped methods); extend Repository instead");
            }
        }
        for (Method m : repo.getDeclaredMethods()) {
            if (ALLOWED_WITHOUT_TENANT.contains(m.getName())) {
                continue;
            }
            Query query = m.getAnnotation(Query.class);
            boolean scoped = m.getName().contains("OrganizationId")
                    || (query != null && query.value().contains(":organizationId"));
            if (!scoped) {
                problems.add(repo.getSimpleName() + "." + m.getName() + " is not tenant scoped");
            }
        }
        return problems;
    }

    @Test
    void everyStudentRepositoryIsTenantScoped() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return definition.getMetadata().isInterface();
            }
        };
        scanner.addIncludeFilter(new AssignableTypeFilter(Repository.class));
        List<String> problems = new ArrayList<>();
        scanner.findCandidateComponents(REPOSITORY_PACKAGE).forEach(def -> {
            try {
                problems.addAll(violations(Class.forName(def.getBeanClassName())));
            } catch (ClassNotFoundException e) {
                fail(e);
            }
        });
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    // ---- the checker itself must catch bad repositories ----

    interface GoodRepository extends Repository<Object, Long> {
        Optional<Object> findByIdAndOrganizationId(Long id, Long organizationId);

        @Query("select o from Object o where o.organizationId = :organizationId")
        List<Object> search(Long organizationId);

        Object save(Object entity);
    }

    interface InheritsEverything extends JpaRepository<Object, Long> {
    }

    interface UnscopedMethod extends Repository<Object, Long> {
        Optional<Object> findByName(String name);
    }

    @Test
    void checkerAcceptsScopedRepositories() {
        assertEquals(List.of(), violations(GoodRepository.class));
    }

    @Test
    void checkerRejectsInheritedUnscopedMethods() {
        assertFalse(violations(InheritsEverything.class).isEmpty());
    }

    @Test
    void checkerRejectsUnscopedMethods() {
        List<String> problems = violations(UnscopedMethod.class);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("findByName"));
    }
}
