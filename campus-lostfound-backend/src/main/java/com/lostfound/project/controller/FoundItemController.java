package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.FoundItemDTO;
import com.lostfound.project.dto.FoundItemDetailDTO;
import com.lostfound.project.dto.FoundItemSaveRequest;
import com.lostfound.project.dto.ItemCloseRequest;
import com.lostfound.project.dto.ItemHallQuery;
import com.lostfound.project.dto.ItemMineQuery;
import com.lostfound.project.dto.ItemSaveResult;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.FoundItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 拾获招领接口（写操作 user_id 从登录态获取；大厅与已公开详情允许匿名访问）
 */
@Tag(name = "拾获招领", description = "发布 / 编辑重新提交 / 我的发布列表 / 招领大厅 / 详情 / 主动关闭")
@RestController
@RequestMapping("/found")
@RequiredArgsConstructor
@Validated
public class FoundItemController {

    private final FoundItemService foundItemService;

    @Operation(summary = "招领大厅分页", description = "公开接口；仅招领中/待认领，支持分类/地点/时间段/关键词/排序组合筛选")
    @GetMapping("/page")
    public Result<Page<FoundItemDTO>> hallPage(ItemHallQuery query) {
        return Result.success(foundItemService.hallPage(query));
    }

    @Operation(summary = "发布拾获招领", description = "提交后状态为待审核；证件卡类返回 sensitiveTip 脱敏提示")
    @PostMapping
    public Result<ItemSaveResult> create(@Valid @RequestBody FoundItemSaveRequest request) {
        return Result.success("发布成功，等待平台审核", foundItemService.create(request, currentUserId()));
    }

    @Operation(summary = "编辑并重新提交审核", description = "重新提交后状态回待审核；待认领/已归还状态不可编辑")
    @PutMapping("/{id}")
    public Result<ItemSaveResult> resubmit(@PathVariable Long id, @Valid @RequestBody FoundItemSaveRequest request) {
        return Result.success("已重新提交，等待平台审核", foundItemService.resubmit(id, request, currentUserId()));
    }

    @Operation(summary = "我的招领发布列表", description = "分页 + 状态筛选（status 缺省查全部）")
    @GetMapping("/mine")
    public Result<Page<FoundItemDTO>> mine(ItemMineQuery query) {
        return Result.success(foundItemService.mine(query, currentUserId()));
    }

    @Operation(summary = "招领详情", description = "待审核信息仅本人/管理员可见；证件卡类标题与描述脱敏展示；"
            + "track=true 时浏览量 +1（默认），编辑回填场景传 false；详情一次返回相似推荐与代管台账信息")
    @GetMapping("/{id}")
    public Result<FoundItemDetailDTO> detail(@PathVariable Long id,
                                             @RequestParam(defaultValue = "true") boolean track) {
        return Result.success(foundItemService.detail(id, SecurityUtils.getCurrentUserId(),
                SecurityUtils.isAdmin() || SecurityUtils.isStaff(), track));
    }

    @Operation(summary = "主动关闭招领", description = "必填关闭原因；关闭后大厅不可见")
    @PutMapping("/{id}/close")
    public Result<Void> close(@PathVariable Long id, @Valid @RequestBody ItemCloseRequest request) {
        foundItemService.close(id, request.getReason(), currentUserId());
        return Result.success("信息已关闭", null);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
