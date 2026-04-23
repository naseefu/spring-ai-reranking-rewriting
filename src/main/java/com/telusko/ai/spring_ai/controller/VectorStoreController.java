package com.telusko.ai.spring_ai.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.telusko.ai.spring_ai.services.VectorStoreServices;

@RestController
@RequestMapping("/api/v5")
public class VectorStoreController {

    @Autowired
    private VectorStoreServices vectorStoreServices;

    @Autowired
    private VectorStore vectorStore;

    @PostMapping("/product")
    public List<Document> getProducts(@RequestParam String text){
       //return vectorStore.similaritySearch(text);
        SearchRequest searchRequest = SearchRequest.builder().query(text).topK(2).build();
        return vectorStore.similaritySearch(searchRequest);
    }

    @PostMapping("/upload")
    public ResponseEntity<String> uploadDocument(@RequestParam("file") MultipartFile file, @Nullable @RequestParam("chatId") String chatId) throws IOException{
        return ResponseEntity.status(HttpStatus.OK).body(vectorStoreServices.embedDocument(file, chatId));
    }

}
