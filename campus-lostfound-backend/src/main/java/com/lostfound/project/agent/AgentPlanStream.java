package com.lostfound.project.agent;

import com.fasterxml.jackson.core.*;
import java.util.ArrayList;
import java.util.List;

/** Read only fully received string values from an otherwise incomplete function argument. */
public final class AgentPlanStream {
    private static final JsonFactory JSON=new JsonFactory();
    private AgentPlanStream(){}
    public static List<String> titles(String partialJson) {
        List<String> result=new ArrayList<>();boolean inSteps=false;
        try(var parser=JSON.createParser(partialJson)) {
            JsonToken token;
            while((token=parser.nextToken())!=null) {
                if(token==JsonToken.FIELD_NAME && "steps".equals(parser.currentName()))inSteps=true;
                else if(inSteps && token==JsonToken.VALUE_STRING)result.add(parser.getText());
                else if(inSteps && token==JsonToken.END_ARRAY)break;
            }
        }catch(java.io.IOException incomplete){/* the next genuine delta will finish the token */}
        return result;
    }
}
