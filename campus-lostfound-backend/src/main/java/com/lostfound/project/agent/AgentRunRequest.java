package com.lostfound.project.agent;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

@Data
public class AgentRunRequest {
    private String sessionId;
    private String message;
    private List<String> images = new ArrayList<>();
    private boolean regenerate;
    private Long retryMessageId;
    private String retryToolId;
}
