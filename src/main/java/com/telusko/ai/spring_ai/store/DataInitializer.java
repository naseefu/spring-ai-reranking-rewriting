package com.telusko.ai.spring_ai.store;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer {

    @Autowired
    private VectorStore vectorStore;

    public void initData(){

        TextReader textReader = new TextReader(new ClassPathResource("product_details.txt"));
        TokenTextSplitter splitter = new TokenTextSplitter(
                100,
                50,
                50,
                40,
                true,
                List.of('.','!','?','\n',',',';',':')
        );

        List<Document> documentList = splitter.split(textReader.get());

        if(documentList!=null && !documentList.isEmpty()){
            vectorStore.add(documentList);
        }
    }


}
