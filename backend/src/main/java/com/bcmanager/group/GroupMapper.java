package com.bcmanager.group;

import com.bcmanager.group.dto.GroupOption;
import com.bcmanager.group.dto.GroupResponse;
import java.time.YearMonth;
import org.springframework.stereotype.Component;

@Component
public class GroupMapper {

    public GroupResponse toResponse(BcGroup g, long memberCount) {
        YearMonth start = YearMonth.from(g.getStartMonth());
        return new GroupResponse(g.getId(), g.getName(), g.getMonthlyAmount(), g.getSeats(), g.getDurationMonths(),
                start, start.plusMonths(g.getDurationMonths() - 1L), g.getBcDay(), g.getDueDay(), g.getStatus(),
                g.getNotes(), memberCount, g.getCreatedAt(), g.getClosedAt());
    }

    public GroupOption toOption(BcGroup g) {
        return new GroupOption(g.getId(), g.getName(), g.getStatus());
    }
}
