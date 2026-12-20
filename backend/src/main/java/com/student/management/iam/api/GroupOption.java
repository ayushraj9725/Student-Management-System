package com.student.management.iam.api;

/**
 * A school group (department) a message can be addressed to, with its number of ACTIVE members.
 */
public record GroupOption(Long id, String name, long memberCount) {}
