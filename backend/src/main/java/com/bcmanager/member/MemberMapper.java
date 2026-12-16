package com.bcmanager.member;

import com.bcmanager.member.dto.MemberResponse;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    public MemberResponse toResponse(Member m, boolean hasWon) {
        return new MemberResponse(m.getId(), m.getBcGroup().getId(), m.getBcGroup().getName(), m.getSeatNo(),
                m.getName(), m.getPhone(), m.getEmail(), m.getLanguage(), m.getDetails(), m.getMonthlyAmount(), m.getJoiningDate(), m.getStatus(),
                hasWon, m.getCreatedAt());
    }
}
