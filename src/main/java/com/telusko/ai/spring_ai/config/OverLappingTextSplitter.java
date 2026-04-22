package com.telusko.ai.spring_ai.config;


import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.transformer.splitter.TextSplitter;

public class OverLappingTextSplitter extends TextSplitter {

    private final int chunkSize;
    private final int chunkOverlap;
    private final int minChunkLengthToEmbed;
    private final int maxNumChunks;

    // Updated Constructor with your safety parameters!
    public OverLappingTextSplitter(int chunkSize, int chunkOverlap, int minChunkLengthToEmbed, int maxNumChunks) {
        if (chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException("Overlap must be strictly smaller than the chunk size");
        }
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
        this.minChunkLengthToEmbed = minChunkLengthToEmbed;
        this.maxNumChunks = maxNumChunks;
    }

    @Override
    protected List<String> splitText(String text) {
        String[] words = text.split("\\s+");
        List<String> chunks = new ArrayList<>();
        
        StringBuilder currentChunk = new StringBuilder();
        int currentLength = 0;

        for (int i = 0; i < words.length; ) {
            while (i < words.length && currentLength + words[i].length() <= chunkSize) {
                currentChunk.append(words[i]).append(" ");
                currentLength += words[i].length() + 1;
                i++;
            }
            
            chunks.add(currentChunk.toString().trim());
            
            if (i == words.length) {
                break;
            }
            
            int overlapLength = 0;
            int backtrackIndex = i - 1;
            
            while (backtrackIndex >= 0 && overlapLength + words[backtrackIndex].length() <= chunkOverlap) {
                overlapLength += words[backtrackIndex].length() + 1;
                backtrackIndex--;
            }
            
            i = backtrackIndex + 1;
            currentChunk = new StringBuilder();
            currentLength = 0;
        }

        // --- APPLYING YOUR SAFETY FILTERS HERE ---
        
        // 1. Filter out chunks that are too small to be useful (minChunkLengthToEmbed)
        List<String> filteredChunks = chunks.stream()
                .filter(chunk -> chunk.length() >= minChunkLengthToEmbed)
                .collect(Collectors.toList());

        // 2. Circuit Breaker: Enforce the maximum chunk limit (maxNumChunks)
        if (filteredChunks.size() > maxNumChunks) {
            return filteredChunks.subList(0, maxNumChunks);
        }

        return filteredChunks;
    }
}