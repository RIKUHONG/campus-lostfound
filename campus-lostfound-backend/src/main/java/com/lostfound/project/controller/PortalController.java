package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.PortalHomeVO;
import com.lostfound.project.service.PortalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门户首页接口（公开，未登录可浏览）
 */
@Tag(name = "门户首页", description = "首页聚合：最新拾获/寻物、分类宫格、高找回率榜、高发地点榜、感谢精选、最新公告一次返回")
@RestController
@RequestMapping("/portal")
@RequiredArgsConstructor
public class PortalController {

    private final PortalService portalService;

    @Operation(summary = "门户首页聚合数据", description = "公开接口；各区块一次返回，避免串行多请求")
    @GetMapping("/home")
    public Result<PortalHomeVO> home() {
        return Result.success(portalService.portalHome());
    }
}
