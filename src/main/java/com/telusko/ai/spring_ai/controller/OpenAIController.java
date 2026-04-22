package com.telusko.ai.spring_ai.controller;

import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.telusko.ai.spring_ai.services.OpenAIChatServices;

@RestController
@RequestMapping("/api/v1")
public class OpenAIController {

    private final ChatClient chatClient;
    private final OpenAIChatServices openAiChatService;

    public OpenAIController(OpenAiChatModel openAiChatModel, ChatMemory chatMemory, OpenAIChatServices openAiChatService){
        ChatClient.Builder builder = ChatClient.builder(openAiChatModel);
        this.chatClient = builder
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        this.openAiChatService = openAiChatService;
    }

    @GetMapping("/chat/{message}/{chatId}")
    public String getAnswer(@PathVariable String message, @PathVariable String chatId){
        String response = openAiChatService.chatWithAi(chatId, message);
        return response;
    }

    @PostMapping("/recommend-movie")
    public String recommendMovie(@RequestParam String type, @RequestParam String year, @RequestParam String lang){

        PromptTemplate promptTemplate = new PromptTemplate(
                """
                I want to watch a {type} movie tonight with good rating,
                looking for a movies around this year {year}.
                The language im looking for is {lang}
                
                Suggest one specific movie and tell me the cast and length of the movie
                
                response format should be, no other text in the response:
                1. Movie name : <movie-name>
                2. basic plot : <plot>
                3. cast : <cast>
                4. length : <length>
                5. IMDB rating : <rating>
                
                """
        );
        Prompt prompt = promptTemplate.create(Map.of("type", type, "year",year, "lang",lang));

        String respose = chatClient
                .prompt(prompt)
                .call()
                .content();
        return respose;
    }

}
