package com.bcmanager.member;

import com.bcmanager.common.web.PageResponse;
import com.bcmanager.member.dto.ImportResult;
import com.bcmanager.member.dto.MemberRequest;
import com.bcmanager.member.dto.MemberResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@Tag(name = "Members")
public class MemberController {

    private final MemberService memberService;
    private final MemberImportService importService;

    public MemberController(MemberService memberService, MemberImportService importService) {
        this.memberService = memberService;
        this.importService = importService;
    }

    @GetMapping("/groups/{groupId}/members")
    public PageResponse<MemberResponse> list(@PathVariable Long groupId,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(required = false) MemberStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "50") int size) {
        return memberService.list(groupId, q, status, page, size);
    }

    @GetMapping("/groups/{groupId}/members/all")
    public List<MemberResponse> listAll(@PathVariable Long groupId) {
        return memberService.listAll(groupId);
    }

    @PostMapping("/groups/{groupId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse create(@PathVariable Long groupId, @Valid @RequestBody MemberRequest request) {
        return memberService.create(groupId, request);
    }

    @PostMapping(value = "/groups/{groupId}/members/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importMembers(@PathVariable Long groupId, @RequestParam("file") MultipartFile file) {
        return importService.importMembers(groupId, file);
    }

    @GetMapping("/members/{id}")
    public MemberResponse get(@PathVariable Long id) {
        return memberService.get(id);
    }

    @PutMapping("/members/{id}")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody MemberRequest request) {
        return memberService.update(id, request);
    }

    @DeleteMapping("/members/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        memberService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
