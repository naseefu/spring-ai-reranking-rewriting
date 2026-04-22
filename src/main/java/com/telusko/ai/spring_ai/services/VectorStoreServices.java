package com.telusko.ai.spring_ai.services;

import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader; // Make sure to add the Tika dependency!
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class VectorStoreServices {

    @Autowired
    private VectorStore vectorStore;

    @Autowired
    private TextSplitter textSplitter;

    private static final Logger LOGGER = LoggerFactory.getLogger(VectorStoreServices.class);

    public String embedDocument(MultipartFile file) throws IOException {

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
            documents.stream().forEach(f->{
                LOGGER.info("DOCUMENT WITH ID : "+f.getId());
            });
            vectorStore.add(documents);
        }

        return "SUCCESS";
    }
}