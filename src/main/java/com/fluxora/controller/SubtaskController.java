package com.fluxora.controller;

import com.fluxora.dto.request.SubtaskRequest;
import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.dto.request.SubtaskUpdateRequest;
import com.fluxora.service.SubtaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks/{taskId}/subtasks")
public class SubtaskController {

    private final SubtaskService subtaskService;

    public SubtaskController(SubtaskService subtaskService) {
        this.subtaskService = subtaskService;
    }

    @PostMapping
    public ResponseEntity<SubtaskResponse> create(
            @PathVariable Long taskId,
            @Valid @RequestBody SubtaskRequest request,
            Authentication authentication
            ) {
        SubtaskResponse response = subtaskService.create(
                taskId,
                request,
                authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<SubtaskResponse>> findAll(
            @PathVariable Long taskId,
            Pageable pageable,
            Authentication authentication
    ) {
        Page<SubtaskResponse> subtask = subtaskService.findAll(
                taskId, authentication.getName(), pageable
        );

        return ResponseEntity.ok(subtask);
    }

    @PutMapping("/{subtaskId}")
    public ResponseEntity<SubtaskResponse> update(
            @PathVariable Long taskId,
            @PathVariable Long subtaskId,
            @Valid @RequestBody SubtaskUpdateRequest request,
            Authentication authentication
    ) {
        SubtaskResponse response = subtaskService.update(
                taskId,
                subtaskId,
                request,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
}
