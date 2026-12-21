package com.lostfound.project.controller;

import com.lostfound.project.agent.*;
import com.lostfound.project.common.Result;
import com.lostfound.project.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.Map;

@RestController
@RequestMapping("/assistant")
@RequiredArgsConstructor
public class AgentRunController {
    private final AgentRunService runs;
    private final AgentActionService actions;
    @PostMapping(value="/run",produces="text/event-stream")
    public SseEmitter start(@RequestBody AgentRunRequest request){return runs.start(request,SecurityUtils.getCurrentUserId());}
    @PostMapping("/runs/{id}/stop")
    public Result<Map<String,Object>> stop(@PathVariable String id){return Result.success(runs.stop(id,SecurityUtils.getCurrentUserId()));}
    @PostMapping("/actions/{messageId}/{actionId}")
    public Result<Map<String,Object>> confirm(@PathVariable Long messageId,@PathVariable String actionId){return Result.success(actions.confirm(messageId,actionId,SecurityUtils.getCurrentUserId()));}
}
