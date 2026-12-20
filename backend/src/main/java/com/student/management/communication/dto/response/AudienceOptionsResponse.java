package com.student.management.communication.dto.response;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.iam.api.GroupOption;
import com.student.management.iam.api.RoleOption;

import java.util.List;

public record AudienceOptionsResponse(List<AudienceTargetType> supportedTargetTypes,
                                      List<GroupOption> schoolGroups,
                                      List<RoleOption> roles) {}
