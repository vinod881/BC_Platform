package com.bcmanager.group.dto;

import com.bcmanager.group.GroupStatus;

public record GroupOption(Long id, String name, GroupStatus status) {
}
