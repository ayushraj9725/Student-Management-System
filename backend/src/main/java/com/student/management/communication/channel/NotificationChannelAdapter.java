package com.student.management.communication.channel;

import com.student.management.communication.api.NotificationChannel;

/**
 * Plug-in point for external channels (EMAIL now, WHATSAPP/SMS later). Implementations must not
 * throw for delivery problems: they return a {@link DeliveryResult}.
 */
public interface NotificationChannelAdapter {
    NotificationChannel channel();

    DeliveryResult send(DeliveryCommand command);
}
