package com.telusko.ai.spring_ai.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class AgentTools {

    @Tool(name="get_whether", description = """
                Please use this tool to find the whether of each places

                INPUT : 
                    1) place (string) : name of the place

                OUTPUT : 
                    1) result (string) : whether of the place


            """)
    public String getWhether(String place){
        System.out.println("Place is : "+place);
        return "Whether of "+place+" is 22.5 degree";
    }

}
