package com.student.management.students.util;

import com.student.management.students.entity.Student;

import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class StudentNames {
    private StudentNames() {}

    public static String fullName(Student student) {
        return Stream.of(student.getFirstName(), student.getMiddleName(), student.getLastName())
                .filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(" "));
    }
}
