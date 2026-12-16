package com.bcmanager.settings;

import com.bcmanager.settings.dto.UpdateSettingsRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
@Tag(name = "Settings")
public class SettingController {

    private final SettingService settingService;

    public SettingController(SettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public Map<String, String> get() {
        return settingService.getAll();
    }

    @PutMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Map<String, String> update(@Valid @RequestBody UpdateSettingsRequest request) {
        return settingService.update(request.values());
    }
}
