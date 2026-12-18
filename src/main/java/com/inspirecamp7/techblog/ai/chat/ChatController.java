package com.inspirecamp7.techblog.ai.chat;

import com.inspirecamp7.techblog.ai.chat.dto.ChatRequest;
import com.inspirecamp7.techblog.ai.chat.dto.ChatResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.DocumentSearchResponseData;
import com.inspirecamp7.techblog.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class ChatController {

    private final ChatService chatService;
    private final DocumentSearchService documentSearchService;

    public ChatController(ChatService chatService, DocumentSearchService documentSearchService) {
        this.chatService = chatService;
        this.documentSearchService = documentSearchService;
    }

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<ChatResponseData>> chat(@Valid @RequestBody ChatRequest request) {
        String question = request.question().trim();
        ChatResponseData data = request.editor() == null
                ? chatService.chat(question, request.conversationId())
                : chatService.chat(question, request.conversationId(), request.editor());
        return ResponseEntity.ok(ApiResponse.of(data));
    }

    @GetMapping("/documents/search")
    public ResponseEntity<ApiResponse<DocumentSearchResponseData>> searchDocuments(
            @RequestParam("q") @NotBlank(message = "검색어를 1~1000자로 입력해 주세요.") @Size(max = 1000) String q,
            @RequestParam(value = "topK", defaultValue = "4") @Min(1) @Max(10) int topK,
            @RequestParam(value = "threshold", defaultValue = "0.0") @DecimalMin("0.0") @DecimalMax("1.0") double threshold,
            @RequestParam(value = "tech", required = false) String tech
    ) {
        DocumentSearchResponseData data = documentSearchService.search(q.trim(), topK, threshold, tech);
        return ResponseEntity.ok(ApiResponse.of(data));
    }
}
