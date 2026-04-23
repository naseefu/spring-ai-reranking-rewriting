package com.telusko.ai.spring_ai.services;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader; // Make sure to add the Tika dependency!
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class VectorStoreServices {

    @Autowired
    private VectorStore vectorStore;

    @Autowired
    private ChatMemory chatMemory;

    @Autowired
    private TextSplitter textSplitter;

    private final ChatClient chatClient;

    private final ExecutorService executorService;

    public VectorStoreServices(@Qualifier("groqChatModel") ChatModel lighterChatModel) {
        this.chatClient = ChatClient.builder(lighterChatModel).build();
        this.executorService = Executors.newVirtualThreadPerTaskExecutor();
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(VectorStoreServices.class);

    public String embedDocument(MultipartFile file, String chatId) throws IOException {

        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new IllegalArgumentException("File name cannot be null");
        }

        String extension = StringUtils.getFilenameExtension(filename);
        if (extension == null) {
            throw new IllegalArgumentException("File must have an extension");
        }

        List<Document> documents = null;

        switch (extension.toLowerCase()) {
            case "pdf" -> {
                PagePdfDocumentReader pdfReader = new PagePdfDocumentReader(file.getResource());
                documents = pdfReader.get();
            }
            case "txt", "md", "csv", "log" -> {
                TextReader textReader = new TextReader(file.getResource());
                documents = textReader.get();
            }
            case "docx", "pptx", "xlsx", "epub" -> // Markdown
            {
                TikaDocumentReader tikaReader = new TikaDocumentReader(file.getResource());
                documents = tikaReader.get();
            }
            default ->
                throw new IllegalArgumentException("Unsupported file type: " + extension);
        }

        if (documents != null && !documents.isEmpty()) {
            documents = textSplitter.apply(documents);
            documents.stream().forEach(f -> {
                LOGGER.info("DOCUMENT WITH ID : " + f.getId());
                f.getMetadata().put("file_name", file.getOriginalFilename());
            });
            vectorStore.add(documents);
            final List<Document> finalDocuments = documents;

            clearConversation(chatId);
            executorService.submit(() -> processDocumentsAndExtractSummary(finalDocuments));
        }

        return "SUCCESS";
    }

    public void clearConversation(String chatId) {
        if (chatId != null) {
            chatMemory.clear(chatId);
        }
    }

    public void processDocumentsAndExtractSummary(List<Document> documents) {

        if (documents == null || documents.isEmpty()) {
            return; // Fast fail
        }

        int i = 0;

        List<String> V_CHUNK_SUMMARIES = new ArrayList<>();

        try {
            // ---------------------------------------------------------
            // PHASE 1: MAP (Summarize individual chunks/documents)
            // ---------------------------------------------------------
            for (Document doc : documents) {

                if (i > 3) {
                    break;
                }

                String chunkPrompt = """
                        Summarize the following document section concisely.
                        Focus on key facts and technical details.

                        Text:
                        %s
                        """.formatted(doc.getFormattedContent());

                String chunkSummary = chatClient.prompt()
                        .user(chunkPrompt)
                        .call()
                        .content();

                V_CHUNK_SUMMARIES.add(chunkSummary);
                i++;
            }

            // ---------------------------------------------------------
            // PHASE 2: REDUCE (Combine partial summaries into a master)
            // ---------------------------------------------------------
            String V_COMBINED_TEXT = String.join("\n\n---\n\n", V_CHUNK_SUMMARIES);

            String masterPrompt = """
                    You are an expert technical analyst. Combine the following section summaries
                    into one cohesive, master summary. Use clear headings and bullet points.
                    Do not hallucinate outside of the provided text.

                    Section Summaries:
                    %s
                    """.formatted(V_COMBINED_TEXT);

            String finalSummary = chatClient.prompt()
                    .user(masterPrompt)
                    .call()
                    .content();

            LOGGER.info("Master Prompt for this document is : {}", finalSummary);

            // ---------------------------------------------------------
            // PHASE 3: STORAGE (Embed and store with metadata)
            // ---------------------------------------------------------
            // Assuming all chunks belong to the same source file, extract metadata from the
            // first chunk
            String V_SOURCE_FILE = (String) documents.get(0).getMetadata().getOrDefault("file_name", "UNKNOWN_FILE");

            LOGGER.info("Source file name : {}", V_SOURCE_FILE);

            if (finalSummary != null) {

                Document masterSummaryDoc = new Document(finalSummary, Map.of(
                        "V_DOC_TYPE", "TOTAL_SUMMARY",
                        "V_SOURCE_FILE", V_SOURCE_FILE));

                vectorStore.add(List.of(masterSummaryDoc));

            }

        } catch (Exception e) {
            // In an enterprise system, you would wire this to your Alert & Notification Hub
            // or log the failure for dead-letter queue processing.
            System.err.println("Failed to process async summarization: " + e.getMessage());
        }
    }
}