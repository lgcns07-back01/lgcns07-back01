package com.inspirecamp7.techblog.domain.draft.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inspirecamp7.techblog.domain.draft.dto.DraftRequest;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse;
import com.inspirecamp7.techblog.domain.draft.service.DraftPreviewService;
import com.inspirecamp7.techblog.domain.draft.service.DraftService;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;

import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/drafts")
@RequiredArgsConstructor
public class DraftController {

	private final DraftService draftService;
	private final DraftPreviewService previewService;

	@PostMapping("/edit-previews")
	public ResponseEntity<ApiResponse<DraftResponse.EditPreview>> openEdit(
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@Valid @RequestBody DraftRequest.OpenEdit request
	) {
		var preview = previewService.openEdit(userDetails.getId(), request.postId());
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(preview));
	}

	@PostMapping("/edit-previews/{requestId}/renew")
	public ApiResponse<DraftResponse.RenewedPreview> renewEdit(
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@PathVariable UUID requestId
	) {
		return ApiResponse.of(previewService.renewEdit(userDetails.getId(), requestId));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<DraftResponse.Saved>> createDraft(
		@AuthenticationPrincipal
		CustomUserDetails userDetails,

		@Valid @RequestBody
		DraftRequest.Create request
	) {
		DraftResponse.Saved response = draftService.create(userDetails.getId(), request);

		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.of(response));
	}

	@GetMapping
	public ResponseEntity<ApiResponse<DraftResponse.PageData>> getDrafts(
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "10") int size
	) {
		DraftResponse.PageData response = draftService.getDrafts(userDetails.getId(), page, size);

		return ResponseEntity.ok(ApiResponse.of(response));
	}

	@GetMapping("/{draftId}")
	public ResponseEntity<ApiResponse<DraftResponse.Detail>> getDraft(
		@PathVariable Long draftId,
		@AuthenticationPrincipal CustomUserDetails userDetails
	) {
		DraftResponse.Detail response = draftService.getDraft(draftId, userDetails.getId());

		return ResponseEntity.ok(ApiResponse.of(response));
	}

	@PutMapping("/{draftId}")
	public ResponseEntity<ApiResponse<DraftResponse.Saved>> updateDraft(
		@PathVariable Long draftId,
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@Valid @RequestBody DraftRequest.Update request
	) {
		DraftResponse.Saved response = draftService.update(draftId, userDetails.getId(), request);

		return ResponseEntity.ok(ApiResponse.of(response));
	}

	@DeleteMapping("/{draftId}")
	public ResponseEntity<Void> deleteDraft(
		@PathVariable Long draftId,
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@RequestParam @PositiveOrZero Long version
	) {
		draftService.delete(draftId, userDetails.getId(), version);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{draftId}/publish")
	public ResponseEntity<ApiResponse<DraftResponse.Published>> publishDraft(
		@PathVariable Long draftId,
		@AuthenticationPrincipal CustomUserDetails userDetails,
		@Valid @RequestBody DraftRequest.Publish request
	) {
		DraftResponse.Published response = draftService.publish(draftId, userDetails.getId(), request);

		return ResponseEntity.ok(ApiResponse.of(response));
	}
}
