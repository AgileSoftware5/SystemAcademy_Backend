package io.github.agilesoftware5.systemacademy.notifications.domain.repositories;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailDeliveryRecord;

public interface EmailDeliveryLog {

    void record(EmailDeliveryRecord record);
}
