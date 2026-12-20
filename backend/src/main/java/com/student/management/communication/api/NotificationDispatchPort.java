package com.student.management.communication.api;

@FunctionalInterface
public interface NotificationDispatchPort {
    void dispatch(NotificationRequest request);
}
