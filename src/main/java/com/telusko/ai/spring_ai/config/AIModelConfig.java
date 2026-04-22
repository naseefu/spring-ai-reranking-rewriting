package com.telusko.ai.spring_ai.config;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AIModelConfig {

    @Bean(name = "groqChatModel")
    public ChatModel groqChatModel(@Value("${spring.ai.openai.api-key}") String groqApiKey) {
        
        // 1. Use the new Builder pattern here!
        OpenAiApi groqApi = OpenAiApi.builder()
                .baseUrl("https://api.groq.com/openai")
                .apiKey(groqApiKey)
                .build();

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model("llama-3.1-8b-instant") 
                .temperature(0.0)        
                .build();
                
        return OpenAiChatModel.builder()
                .openAiApi(groqApi)
                .defaultOptions(options)
                .build();
    }

}
