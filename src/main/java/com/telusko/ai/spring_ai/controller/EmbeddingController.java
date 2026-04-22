package com.telusko.ai.spring_ai.controller;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v4")
public class EmbeddingController {

    private EmbeddingModel embeddingModel;

    public EmbeddingController(OllamaEmbeddingModel ollamaEmbeddingModel){
        this.embeddingModel = ollamaEmbeddingModel;
    }

    @PostMapping("/embed")
    public float[] embeddings(@RequestParam String text){
        return embeddingModel.embed(text);
    }

    @PostMapping("/similiarity")
    public double findSimiliarity(@RequestParam String text1, @RequestParam String text2){

        float[] emb1 = embeddingModel.embed(text1);
        float[] emb2 = embeddingModel.embed(text2);

        double dotprod = 0;
        double norm1 = 0;
        double norm2 = 0;

        for(int i=0;i< emb1.length;i++){
            dotprod+=emb1[i] * emb2[i];
            norm1+=Math.pow(emb1[i], 2);
            norm2+=Math.pow(emb2[i], 2);
        }
        return dotprod/(Math.sqrt(norm1) * Math.sqrt(norm2));

    }

}
