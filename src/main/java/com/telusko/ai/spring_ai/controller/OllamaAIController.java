package com.telusko.ai.spring_ai.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v3")
public class OllamaAIController {

    private ChatClient chatClient;

    /*
    public ChatClientController(OpenAiChatModel openAiChatModel){
        // programmatic approach
        ChatClient.Builder builder = ChatClient.builder(openAiChatModel);
        this.chatClient = builder.build();
    }
    */

    public OllamaAIController(OllamaChatModel ollamaChatModel, ChatMemory chatMemory){
        ChatClient.Builder builder = ChatClient.builder(ollamaChatModel);
        this.chatClient = builder
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    @GetMapping("/chat/{message}")
    public ResponseEntity<String> chat(@PathVariable String message){
        ChatResponse chatResponse = chatClient.prompt(message)
                .call().chatResponse();

        // ---------- ANOTHER WAY ----------

        // chatClient.prompt().user(message).system("System Prompt").call().content();

        // --------- METADATA -------------

        ChatResponseMetadata metadata = chatResponse.getMetadata();
        String model = metadata.getModel();
        Integer usage = metadata.getUsage().getTotalTokens();

        System.out.println("Model used : %s and Total tokens : %s".formatted(model, usage));

        String response = chatResponse.getResult().getOutput().getText();

        return ResponseEntity.status(HttpStatus.OK).body(response);

    }

}
