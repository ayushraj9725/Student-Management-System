package com.student.management.platform.service;

import com.student.management.platform.dto.request.AcceptOperatorInviteRequest;
import com.student.management.platform.dto.request.InviteOperatorRequest;
import com.student.management.platform.dto.response.OperatorResponse;

import java.util.List;

public interface PlatformOperatorService {

    OperatorResponse inviteOperator(InviteOperatorRequest request, String inviterUsername);

    List<OperatorResponse> getAllOperators();

    void revokeInvitation(Long invitationId);

    void removeOperator(Long userId, String currentUsername);

    void acceptInvitation(AcceptOperatorInviteRequest request);
}
 