package com.lostfound.project.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostfound.project.entity.*;
import com.lostfound.project.dto.*;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.AiChatMessageMapper;
import com.lostfound.project.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class AgentActionService {
    private final AiChatMessageMapper messages;
    private final AiChatService chats;
    private final FoundItemService found;
    private final LostItemService lost;
    private final ObjectMapper json;

    /** Lock the durable message before writing: repeat clicks and concurrent requests are idempotent. */
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String,Object> confirm(Long messageId,String actionId,Long userId) {
        if(userId==null)throw new CustomException("401","请先登录");
        var message=messages.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<AiChatMessage>lambdaQuery().eq(AiChatMessage::getId,messageId).last("FOR UPDATE"));
        if(message==null)throw new CustomException("执行记录不存在");
        var session=chats.getOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<AiChatSession>lambdaQuery().eq(AiChatSession::getSessionId,message.getSessionId()));
        if(session==null || !userId.equals(session.getUserId()))throw new CustomException("403","无权操作此记录");
        Map<String,Object> trace=new LinkedHashMap<>(AgentTrace.read(message.getContent()));
        if("running".equals(trace.get("status")))throw new CustomException("任务仍在执行，请等待结束后再确认操作");
        Map<String,Object> action=(Map<String,Object>)trace.get("action");
        if(action==null || !actionId.equals(action.get("id")))throw new CustomException("此确认操作不存在或已失效");
        if("confirmed".equals(action.get("status")))return action;
        Map<String,Object> fields=(Map<String,Object>)action.get("fields");String type=Objects.toString(fields.get("type"));
        Object result;
        if("register".equals(action.get("type"))) {
            Map<String,Object> payload=new LinkedHashMap<>(fields);
            payload.remove("stepId");payload.remove("type");payload.remove("categoryName");payload.remove("locationName");payload.remove("time");
            String date=Objects.toString(fields.get("time"));
            LocalDateTime.parse(date,DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            if("found".equals(type)){payload.put("pickupTime",date);result=found.create(json.convertValue(payload,FoundItemSaveRequest.class),userId);}
            else if("lost".equals(type)){payload.put("lostTime",date);result=lost.create(json.convertValue(payload,LostItemSaveRequest.class),userId);}
            else throw new CustomException("登记类型无效");
        } else if("close_record".equals(action.get("type"))) {
            long id=((Number)fields.get("id")).longValue();String reason=Objects.toString(fields.get("reason"),"");
            if("found".equals(type))found.close(id,reason,userId);else if("lost".equals(type))lost.close(id,reason,userId);else throw new CustomException("记录类型无效");
            result=Map.of("id",id,"statusLabel","已关闭");
        } else throw new CustomException("此操作不支持直接确认");
        action.put("status","confirmed");action.put("result",json.convertValue(result,Map.class));action.put("buttonLabel","已完成");
        message.setContent(AgentTrace.wrap(AgentTrace.strip(message.getContent()),trace));
        if(messages.updateById(message)!=1)throw new CustomException("操作记录保存失败");
        return action;
    }
}
