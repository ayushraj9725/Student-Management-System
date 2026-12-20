package com.student.management.communication.mapper;

import com.student.management.communication.dto.response.InboxItemResponse;
import com.student.management.communication.dto.response.MarkReadResponse;
import com.student.management.communication.entity.UserNotification;
import com.student.management.communication.repository.projection.InboxItemView;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface InboxMapper {
    InboxItemResponse toResponse(InboxItemView item);

    List<InboxItemResponse> toResponses(List<InboxItemView> items);

    MarkReadResponse toReadResponse(UserNotification notification);
}
