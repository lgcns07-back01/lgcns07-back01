package com.inspirecamp7.techblog.ai.chat;

import org.springframework.ai.chat.client.ChatClient;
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
                .defaultSystem(systemPrompt)
                .build();
    }
}