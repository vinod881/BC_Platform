package com.bcmanager.messaging.dto;

import java.time.LocalDate;
import java.util.List;

public record MessagingStatus(List<ChannelStatus> channels, String timezone, String reminderTime, LocalDate lastRunDate,
                              String lastRunStatus, String lastRunDetails) {
}
