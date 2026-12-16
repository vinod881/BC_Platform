package com.bcmanager.group;

import com.bcmanager.common.web.PageResponse;
import com.bcmanager.group.dto.GroupOption;
import com.bcmanager.group.dto.GroupRequest;
import com.bcmanager.group.dto.GroupResponse;
import com.bcmanager.group.dto.GroupSummary;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
@Tag(name = "BC groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    public PageResponse<GroupResponse> list(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) GroupStatus status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "50") int size) {
        return groupService.list(q, status, page, size);
    }

    @GetMapping("/options")
    public List<GroupOption> options() {
        return groupService.options();
    }

    @GetMapping("/{id}")
    public GroupResponse get(@PathVariable Long id) {
        return groupService.get(id);
    }

    @GetMapping("/{id}/summary")
    public GroupSummary summary(@PathVariable Long id) {
        return groupService.summary(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@Valid @RequestBody GroupRequest request) {
        return groupService.create(request);
    }

    @PutMapping("/{id}")
    public GroupResponse update(@PathVariable Long id, @Valid @RequestBody GroupRequest request) {
        return groupService.update(id, request);
    }

    @PostMapping("/{id}/close")
    public GroupResponse close(@PathVariable Long id) {
        return groupService.close(id);
    }

    @PostMapping("/{id}/reopen")
    public GroupResponse reopen(@PathVariable Long id) {
        return groupService.reopen(id);
    }

    @PostMapping("/{id}/archive")
    public GroupResponse archive(@PathVariable Long id) {
        return groupService.archive(id);
    }

    @PostMapping("/{id}/unarchive")
    public GroupResponse unarchive(@PathVariable Long id) {
        return groupService.unarchive(id);
    }
}
