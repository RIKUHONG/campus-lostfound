package com.lostfound.project.service;

import com.lostfound.project.dto.VisionRecognizeRequest;
import com.lostfound.project.dto.VisionRecognizeResponse;

/**
 * 多模态视觉识别服务（链路 A）
 * 独立于对话模型配置（spring.ai.openai），走 project.ai.vision 的 OpenAI 兼容 REST
 */
public interface VisionService {

    /**
     * 识别物品照片，返回结构化结果与分类映射后的 categoryId
     * 每次真实调用（无论成败）均写 ai_recognition 留痕
     *
     * @param request 识别请求（fileUrl 支持本地上传相对路径与公网图片直链）
     * @param userId  发起用户 ID（未登录计为 0）
     */
    VisionRecognizeResponse recognize(VisionRecognizeRequest request, Long userId);

    default VisionRecognizeResponse recognize(VisionRecognizeRequest request, Long userId, java.util.function.BooleanSupplier cancelled) {
        return recognize(request, userId);
    }
}
