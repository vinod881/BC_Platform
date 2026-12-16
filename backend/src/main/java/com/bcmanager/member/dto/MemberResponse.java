package com.bcmanager.member.dto;

import com.bcmanager.member.MemberStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record MemberResponse(Long id, Long groupId, String groupName, int seatNo, String name, String phone, String email, String language,
                             String details, BigDecimal monthlyAmount, LocalDate joiningDate, MemberStatus status,
                             boolean hasWon, Instant createdAt) {
}
