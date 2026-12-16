package com.bcmanager.member.dto;

import java.util.List;

public record ImportResult(int created, List<String> warnings, List<String> errors) {
}
