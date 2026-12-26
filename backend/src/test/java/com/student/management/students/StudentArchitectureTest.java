package com.student.management.students;

import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.stereotype.Service;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StudentArchitectureTest {
    private static final String ROOT = "com.student.management.students";
    private static final String SERVICE = ROOT + ".service";
    private static final String IMPL = SERVICE + ".impl";

    @Test
    void businessServicesUseMatchingContractsAndTransactionalImplementations() throws Exception {
        var types = classes(ROOT);
        var contracts = new HashSet<Class<?>>();
        var implemented = new HashSet<Class<?>>();
        for (var type : types) {
            if (type.getPackageName().equals(SERVICE)) {
                assertTrue(type.isInterface(), type.getName());
                contracts.add(type);
            }
            if (type.isAnnotationPresent(Service.class) || type.getPackageName().equals(IMPL)) {
                assertEquals(IMPL, type.getPackageName(), type.getName());
                assertTrue(type.isAnnotationPresent(Service.class), type.getName());
                var contract = Arrays.stream(type.getInterfaces())
                        .filter(i -> i.getPackageName().equals(SERVICE) && type.getSimpleName().equals(i.getSimpleName() + "Impl"))
                        .findFirst().orElseThrow(() -> new AssertionError("Missing service contract: " + type.getName()));
                implemented.add(contract);
                for (var method : contract.getMethods()) {
                    var target = type.getMethod(method.getName(), method.getParameterTypes());
                    assertTrue(type.isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)
                            || target.isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class), target.toString());
                }
            }
        }
        assertFalse(contracts.isEmpty());
        assertEquals(contracts, implemented);
    }

    @Test
    void controllersUseValidatedDtosAndOnlyInjectServiceContracts() throws Exception {
        var controllers = classes(ROOT + ".controller");
        assertFalse(controllers.isEmpty());
        for (var type : controllers) {
            assertTrue(type.isAnnotationPresent(RestController.class), type.getName());
            for (var field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                assertTrue(Modifier.isFinal(field.getModifiers()) && field.getType().isInterface(), field.toString());
                assertEquals(SERVICE, field.getType().getPackageName(), field.toString());
            }
            for (var method : type.getDeclaredMethods()) {
                if (!Modifier.isPublic(method.getModifiers())) continue;
                if (method.getReturnType() != void.class) {
                    assertTrue(method.getGenericReturnType().getTypeName().contains(ROOT + ".dto.response."), method.toString());
                }
                for (var parameter : method.getParameters()) {
                    if (!parameter.isAnnotationPresent(RequestBody.class)) continue;
                    assertTrue(parameter.isAnnotationPresent(Valid.class), method.toString());
                    assertEquals(ROOT + ".dto.request", parameter.getType().getPackageName(), method.toString());
                }
            }
        }
    }

    @Test
    void constructorsNeverInjectStudentImplementations() throws Exception {
        for (var type : classes("com.student.management")) {
            for (var constructor : type.getDeclaredConstructors()) {
                for (var parameter : constructor.getParameterTypes()) {
                    assertNotEquals(IMPL, parameter.getPackageName(), constructor.toString());
                }
            }
        }
    }

    @Test
    void studentQueriesExplicitlyBindTheTenant() throws Exception {
        var repositories = classes(ROOT + ".repository");
        assertFalse(repositories.isEmpty());
        for (var repository : repositories) {
            for (var method : repository.getDeclaredMethods()) {
                if (method.getName().equals("save")) continue;
                var query = method.getAnnotation(Query.class);
                assertNotNull(query, method.toString());
                assertTrue(query.value().contains(":organizationId"), method.toString());
                assertTrue(Arrays.stream(method.getParameters()).anyMatch(p -> p.isAnnotationPresent(Param.class)
                        && p.getAnnotation(Param.class).value().equals("organizationId")), method.toString());
            }
        }
    }

    private Set<Class<?>> classes(String base) throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return definition.getMetadata().isIndependent() && !definition.getMetadata().hasEnclosingClass();
            }
        };
        scanner.addIncludeFilter((reader, factory) -> true);
        var result = new HashSet<Class<?>>();
        for (var definition : scanner.findCandidateComponents(base)) {
            var type = Class.forName(definition.getBeanClassName(), false, getClass().getClassLoader());
            if (!type.getProtectionDomain().getCodeSource().equals(getClass().getProtectionDomain().getCodeSource())) {
                result.add(type);
            }
        }
        return result;
    }
}
