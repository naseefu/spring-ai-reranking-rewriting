package com.telusko.ai.spring_ai.services;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.telusko.ai.spring_ai.tools.AgentTools;

@Service
public class OpenAIChatServices {

    private final ChatClient mainChatClient;
    private final ChatClient rewriterChatClient; // Also our Reranker
    private final VectorStore vectorStore;
    private final ChatMemory chatMemory;
    private final AgentTools agentTools;

    public OpenAIChatServices(
            OpenAiChatModel mainChatModel,
            @Qualifier("groqChatModel") ChatModel lighterChatModel,
            VectorStore vectorStore,
            ChatMemory chatMemory,
            AgentTools agentTools) {

        this.mainChatClient = ChatClient.builder(mainChatModel)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();

        this.rewriterChatClient = ChatClient.builder(lighterChatModel).build();
        this.vectorStore = vectorStore;
        this.chatMemory = chatMemory;
        this.agentTools = agentTools;
    }

    public String chatWithAi(String chatId, String query) {

        // 1. Rewrite the query based on history
        String rewrittenQuery = rewriteQuery(chatId, query);
        System.out.println("Rewritten Query: " + rewrittenQuery);

        // 2. STAGE 1 RETRIEVAL: Fetch a larger pool of documents (e.g., Top 10)
        List<Document> initialDocuments = vectorStore.similaritySearch(
                SearchRequest.builder().topK(10).query(rewrittenQuery).build());

        // 3. STAGE 2 RERANKING: Ask the lighter model to pick the best ones
        List<Document> finalDocuments;

        try {
            finalDocuments = rerankDocuments(rewrittenQuery, initialDocuments);
        } catch (Exception e) {
            finalDocuments = initialDocuments;
        }

        // 4. Build Context
        String context = finalDocuments.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        // 5. System prompt
        String systemPrompt = """
                You are a helpful and accurate assistant.
                Use the provided Context to answer the user's question.
                If the answer is not contained within the Context, politely say "I don't know based on the provided documents."
                Do not make up outside information.

                Context:
                %s
                """.formatted(context);

        // 6. Call main model
        return mainChatClient
                .prompt()
                .tools(agentTools)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chatId))
                .system(systemPrompt)
                .user(rewrittenQuery)
                .call()
                .content();
    }

    /**
     * Reranks the retrieved documents by asking the lighter LLM to evaluate them.
     */
    private List<Document> rerankDocuments(String query, List<Document> retrievedDocs) {
        if (retrievedDocs == null || retrievedDocs.isEmpty()) {
            return retrievedDocs;
        }

        // 1. Prepare the numbered list of documents for the prompt
        StringBuilder docsString = new StringBuilder();
        for (int i = 0; i < retrievedDocs.size(); i++) {
            docsString.append("Document [").append(i).append("]:\n")
                      .append(retrievedDocs.get(i).getText()).append("\n\n");
        }

        // 2. Strict prompt forcing the model to output ONLY numbers
        String rerankPrompt = """
                You are a strict relevance ranking engine.
                Your task is to identify the most relevant documents to answer the user's query.
                Review the numbered documents below. Select up to 3 documents that best answer the query.
                Return ONLY a comma-separated list of their numbers (for example: 0, 2, 4).
                Do not include any words, explanations, or markdown formatting. Just the numbers.

                Query: %s

                Documents:
                %s
                """.formatted(query, docsString.toString());

        String llmResponse = rewriterChatClient.prompt()
                .user(rerankPrompt)
                .call()
                .content();

        // Fallback if LLM fails
        if (llmResponse == null || llmResponse.isBlank()) {
            return retrievedDocs.stream().limit(3).collect(Collectors.toList());
        }

        // 3. Robust Parsing: Strip out everything except numbers and commas
        // This protects us if the LLM says "The best documents are: 1, 3" instead of just "1, 3"
        String cleanResponse = llmResponse.replaceAll("[^0-9,]", "");
        String[] indices = cleanResponse.split(",");

        List<Document> rerankedDocs = new ArrayList<>();
        
        // 4. Map the numbers back to the actual Document objects
        for (String indexStr : indices) {
            if (!indexStr.isBlank()) {
                try {
                    int index = Integer.parseInt(indexStr.trim());
                    // Safety check to prevent IndexOutOfBounds
                    if (index >= 0 && index < retrievedDocs.size()) {
                        rerankedDocs.add(retrievedDocs.get(index));
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore parsing errors for individual bad numbers
                }
            }
        }

        // Final safety net: If parsing failed entirely, just return the top 3 from the vector search
        if (rerankedDocs.isEmpty()) {
             return retrievedDocs.stream().limit(3).collect(Collectors.toList());
        }

        return rerankedDocs;
    }

    private String rewriteQuery(String chatId, String currentQuery) {
        List<Message> history = chatMemory.get(chatId).stream()
                .limit(10)
                .collect(Collectors.toList());

        if (history == null || history.isEmpty()) {
            return currentQuery;
        }

        String historyString = history.stream()
                .filter(m -> m.getText() != null && !m.getText().isBlank())
                .map(m -> m.getMessageType().name() + ": " + m.getText())
                .collect(Collectors.joining("\n"));

        String rewritePrompt = """
                Given the following conversation history and the user's latest query, \
                rewrite the latest query to be a standalone, highly specific search query.
                If the query is already standalone and clear, return it exactly as is.
                
                RULES:

                1) DO NOT answer the query.
                2) ONLY return the rewritten text.
                3) MEANING of the rewritten text should be almost similiar to the user query

                Conversation History:
                %s

                Latest Query: %s
                """.formatted(historyString, currentQuery);

        String rewritten = rewriterChatClient.prompt()
                .user(rewritePrompt)
                .call()
                .content();

        return (rewritten != null && !rewritten.isBlank()) ? rewritten.trim() : currentQuery;
    }
}