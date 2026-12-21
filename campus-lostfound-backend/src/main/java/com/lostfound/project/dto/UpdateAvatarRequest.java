package com.lostfound.project.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;

/**
 * 更新头像请求DTO
 * 
 */
@Data
public class UpdateAvatarRequest {

    /**
     * 头像URL
     */
    @NotBlank(message = "头像URL不能为空")
    private String avatarUrl;
}
