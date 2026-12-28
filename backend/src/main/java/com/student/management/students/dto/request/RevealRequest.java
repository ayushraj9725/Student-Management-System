package com.student.management.students.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RevealRequest(@NotBlank @Size(max = 80) String fieldCode) {}
