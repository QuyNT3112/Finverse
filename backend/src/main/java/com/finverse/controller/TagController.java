package com.finverse.controller;

import com.finverse.dto.tag.CreateTagRequest;
import com.finverse.dto.tag.TagResponse;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.TagService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    public ResponseEntity<List<TagResponse>> list(@AuthenticationPrincipal FinverseUserPrincipal principal) {
        return ResponseEntity.ok(tagService.listWithSummary(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<TagResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateTagRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tagService.create(principal.getUserId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        tagService.delete(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa thẻ/chiến dịch"));
    }
}
