package com.telusko.ai.spring_ai.config;

import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SimpleVectorStoreConfig {

    @Bean
    public VectorStore vectorStore(OllamaEmbeddingModel ollamaEmbeddingModel){
        return SimpleVectorStore.builder(ollamaEmbeddingModel).build();
    }

    @Bean
    public TextSplitter textSplitter() {
        return new OverLappingTextSplitter(
                300,  // chunkSize (Characters)
                100,  // chunkOverlap (Characters)
                50,   // minChunkLengthToEmbed (Discard chunks smaller than 50 chars)
                1000  // maxNumChunks (Safety limit: Max 1000 chunks per document)
        );
    }

}
