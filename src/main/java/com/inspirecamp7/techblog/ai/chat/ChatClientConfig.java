package com.inspirecamp7.techblog.ai.chat;

import java.nio.charset.StandardCharsets;

import com.inspirecamp7.techblog.global.exception.BusinessException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.openai.OpenAiChatModel.ResponseFormat;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.execution.DefaultToolExecutionExceptionProcessor;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;

@Configuration
public class ChatClientConfig {

    private static final int MAX_MEMORY_MESSAGES = 10;   // 질문과 답을 합쳐 10개 = 최근 다섯 번의 대화

    // 이전 대화를 서버 메모리에 기억한다. 서버를 다시 켜면 사라진다
    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder().maxMessages(MAX_MEMORY_MESSAGES).build();
    }

    @Bean
    public ChatClient blogChatClient(
            ChatClient.Builder builder,
            @Value("classpath:prompts/tech-blog-assistant.st") Resource systemPrompt
    ) {
        return builder
                // 한글 지시문이 깨지지 않도록 UTF-8 로 읽는다 (안 쓰면 윈도우에서 깨진다)
                .defaultSystem(systemPrompt, StandardCharsets.UTF_8)
                // 답이 항상 올바른 JSON 으로 오게 한다. 모양이 틀리면 오류가 난다 (답 길이는 application.properties)
                .defaultOptions(OpenAiChatOptions.builder()
                        .responseFormat(ResponseFormat.builder().type(ResponseFormat.Type.JSON_OBJECT).build()))
                .build();
    }

    // Tool 안에서 난 DB 오류와 서비스 오류는 AI 에게 넘기지 않고 그대로 던진다 (ChatService 가 처리)
    @Bean
    public ToolExecutionExceptionProcessor toolExecutionExceptionProcessor() {
        ToolExecutionExceptionProcessor defaults = new DefaultToolExecutionExceptionProcessor(false);
        return exception -> {
            if (exception.getCause() instanceof DataAccessException e) {
                throw e;
            }
            if (exception.getCause() instanceof BusinessException e) {
                throw e;
            }
            return defaults.process(exception);
        };
    }
}