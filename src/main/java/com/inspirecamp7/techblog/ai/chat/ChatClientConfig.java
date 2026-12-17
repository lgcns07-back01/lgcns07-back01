package com.inspirecamp7.techblog.ai.chat;

import java.nio.charset.StandardCharsets;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel.ResponseFormat;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class ChatClientConfig {

    @Bean
    public ChatClient blogChatClient(
            ChatClient.Builder builder,
            @Value("classpath:prompts/tech-blog-assistant.st") Resource systemPrompt
    ) {
        return builder
                // 한글 지시문이 깨지지 않도록 UTF-8 로 읽는다 (안 쓰면 윈도우에서 깨진다)
                .defaultSystem(systemPrompt, StandardCharsets.UTF_8)
                // 답이 항상 올바른 JSON 으로 오게 한다. 모양이 틀리거나 중간에 잘리면 500 오류가 난다
                .defaultOptions(OpenAiChatOptions.builder()
                        .responseFormat(ResponseFormat.builder().type(ResponseFormat.Type.JSON_OBJECT).build())
                        .maxTokens(1000))
                .build();
    }
}