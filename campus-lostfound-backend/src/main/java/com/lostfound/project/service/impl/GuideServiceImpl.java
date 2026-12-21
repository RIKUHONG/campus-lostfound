package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.dto.GuideSaveRequest;
import com.lostfound.project.dto.GuideVO;
import com.lostfound.project.entity.Guide;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.GuideMapper;
import com.lostfound.project.service.GuideService;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 办事指南实现：答案按纯文本存储（前台段落/要点渲染），规避富文本 XSS 面；
 * 排序以"分类内重写 sortOrder = (序号+1)*10"保证唯一有序，move 即相邻交换后整体重写
 */
@Service
@RequiredArgsConstructor
public class GuideServiceImpl implements GuideService {

    public static final Map<String, String> CATEGORY_LABELS;

    static {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("publish", "发布信息");
        labels.put("claim", "认领流程");
        labels.put("credential", "证件类");
        labels.put("overdue", "逾期处理");
        labels.put("material", "认领材料");
        labels.put("other", "其他");
        CATEGORY_LABELS = labels;
    }

    private final GuideMapper guideMapper;

    @Override
    public List<GuideVO> listOnline(String category) {
        return toVOList(guideMapper.selectList(Wrappers.<Guide>lambdaQuery()
                .eq(Guide::getStatus, 1)
                .eq(category != null && !category.isBlank(), Guide::getCategory, category)
                .orderByAsc(Guide::getSortOrder)
                .orderByAsc(Guide::getId)));
    }

    @Override
    public List<GuideVO> adminList(String category, String keyword, Integer status) {
        String kw = keyword == null ? null : keyword.trim();
        return toVOList(guideMapper.selectList(Wrappers.<Guide>lambdaQuery()
                .eq(category != null && !category.isBlank(), Guide::getCategory, category)
                .eq(status != null, Guide::getStatus, status)
                .and(kw != null && !kw.isBlank(),
                        w -> w.like(Guide::getQuestion, kw).or().like(Guide::getAnswer, kw))
                .orderByAsc(Guide::getSortOrder)
                .orderByAsc(Guide::getId)));
    }

    @Override
    public GuideVO create(GuideSaveRequest request) {
        checkSensitive(request);
        Guide guide = new Guide();
        applySave(guide, request);
        if (guide.getStatus() == null) {
            guide.setStatus(1);
        }
        if (guide.getSortOrder() == null) {
            guide.setSortOrder(nextSortOrder(guide.getCategory()));
        }
        guideMapper.insert(guide);
        return toVO(guide);
    }

    @Override
    public GuideVO update(Long id, GuideSaveRequest request) {
        Guide existing = requireGuide(id);
        checkSensitive(request);
        boolean categoryChanged = !Objects.equals(existing.getCategory(), request.getCategory());
        applySave(existing, request);
        // 跨分类调整时排到目标分类末尾，同分类编辑保留原 sortOrder（为空则补末尾）
        if (categoryChanged) {
            existing.setSortOrder(nextSortOrder(request.getCategory()));
        } else if (existing.getSortOrder() == null) {
            existing.setSortOrder(nextSortOrder(request.getCategory()));
        }
        guideMapper.updateById(existing);
        return toVO(existing);
    }

    @Override
    public void delete(Long id) {
        requireGuide(id);
        guideMapper.deleteById(id);
    }

    @Override
    public GuideVO setStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new CustomException("400", "状态取值仅支持 0-下线 / 1-上线");
        }
        Guide existing = requireGuide(id);
        existing.setStatus(status);
        guideMapper.updateById(existing);
        return toVO(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<GuideVO> move(Long id, String direction) {
        boolean up = "up".equals(direction);
        if (!up && !"down".equals(direction)) {
            throw new CustomException("400", "direction 仅支持 up/down");
        }
        Guide target = requireGuide(id);
        List<Guide> siblings = guideMapper.selectList(Wrappers.<Guide>lambdaQuery()
                .eq(Guide::getCategory, target.getCategory())
                .orderByAsc(Guide::getSortOrder)
                .orderByAsc(Guide::getId));
        int index = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).getId().equals(id)) {
                index = i;
                break;
            }
        }
        int swapWith = up ? index - 1 : index + 1;
        if (index < 0 || swapWith < 0 || swapWith >= siblings.size()) {
            return toVOList(siblings);
        }
        List<Guide> reordered = new ArrayList<>(siblings);
        Guide moved = reordered.remove(index);
        reordered.add(swapWith, moved);
        for (int i = 0; i < reordered.size(); i++) {
            Guide g = reordered.get(i);
            g.setSortOrder((i + 1) * 10);
            guideMapper.updateById(g);
        }
        return toVOList(reordered);
    }

    // ==================== 内部工具 ====================

    private Guide requireGuide(Long id) {
        Guide guide = guideMapper.selectById(id);
        if (guide == null) {
            throw new CustomException("404", "指南条目不存在或已被删除");
        }
        return guide;
    }

    private void applySave(Guide guide, GuideSaveRequest request) {
        guide.setCategory(request.getCategory());
        guide.setQuestion(request.getQuestion().trim());
        guide.setAnswer(request.getAnswer().trim());
        guide.setSortOrder(request.getSortOrder());
        guide.setStatus(request.getStatus());
    }

    private void checkSensitive(GuideSaveRequest request) {
        String hit = SensitiveWords.findFirst(request.getQuestion(), request.getAnswer());
        if (hit != null) {
            throw new CustomException("400", "内容含敏感词「" + hit + "」，请修改后提交");
        }
    }

    private Integer nextSortOrder(String category) {
        Guide last = guideMapper.selectOne(Wrappers.<Guide>lambdaQuery()
                .eq(Guide::getCategory, category)
                .orderByDesc(Guide::getSortOrder)
                .last("LIMIT 1"));
        return last == null || last.getSortOrder() == null ? 10 : last.getSortOrder() + 10;
    }

    private GuideVO toVO(Guide guide) {
        GuideVO vo = new GuideVO();
        vo.setId(guide.getId());
        vo.setCategory(guide.getCategory());
        vo.setCategoryLabel(CATEGORY_LABELS.getOrDefault(guide.getCategory(), "其他"));
        vo.setQuestion(guide.getQuestion());
        vo.setAnswer(guide.getAnswer());
        vo.setSortOrder(guide.getSortOrder());
        vo.setStatus(guide.getStatus());
        vo.setUpdateTime(guide.getUpdateTime());
        vo.setCreateTime(guide.getCreateTime());
        return vo;
    }

    private List<GuideVO> toVOList(List<Guide> guides) {
        return guides.stream().map(this::toVO).toList();
    }
}
