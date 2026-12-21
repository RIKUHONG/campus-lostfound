package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.dto.RecognitionPageVO;
import com.lostfound.project.dto.RecognitionQuery;
import com.lostfound.project.dto.RecognitionStatsVO;
import com.lostfound.project.dto.RecognitionVO;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.AiRecognition;
import com.lostfound.project.entity.User;
import com.lostfound.project.mapper.AiRecognitionMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.RecognitionAdminService;
import com.lostfound.project.utils.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 识别统计实现：列表与统计均为 ai_recognition 表真实聚合（GROUP BY DATE），
 * 近 7 日趋势在代码侧补齐无调用日期，保证小图连续
 */
@Service
@RequiredArgsConstructor
public class RecognitionAdminServiceImpl implements RecognitionAdminService {

    private static final String STATUS_SUCCESS = "success";
    private static final DateTimeFormatter DAY_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MM-dd");
    private static final int TREND_DAYS = 7;

    private final AiRecognitionMapper recognitionMapper;
    private final UserMapper userMapper;

    @Override
    public RecognitionPageVO page(RecognitionQuery query) {
        String model = StringUtils.hasText(query.getModel()) ? query.getModel().trim() : null;
        Page<AiRecognition> page = new Page<>(pageNumOf(query.getPageNum()), pageSizeOf(query.getPageSize()));
        Page<AiRecognition> result = recognitionMapper.selectPage(page, Wrappers.<AiRecognition>lambdaQuery()
                .eq(StringUtils.hasText(query.getStatus()), AiRecognition::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getBizType()), AiRecognition::getBizType, query.getBizType())
                .like(model != null, AiRecognition::getModel, model)
                .orderByDesc(AiRecognition::getCreateTime)
                .orderByDesc(AiRecognition::getId));

        RecognitionPageVO vo = new RecognitionPageVO();
        Page<RecognitionVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(assembleRows(result.getRecords()));
        vo.setPage(voPage);
        vo.setStats(stats());
        return vo;
    }

    private RecognitionStatsVO stats() {
        RecognitionStatsVO vo = new RecognitionStatsVO();
        recognitionMapper.selectMaps(Wrappers.<AiRecognition>query()
                        .select("COUNT(*) AS cnt",
                                "SUM(CASE WHEN status = 'success' THEN 1 ELSE 0 END) AS successCnt",
                                "ROUND(AVG(CASE WHEN status = 'success' THEN duration_ms END)) AS avgDuration",
                                "SUM(CASE WHEN DATE(create_time) = CURRENT_DATE THEN 1 ELSE 0 END) AS todayCnt"))
                .stream().findFirst().ifPresent(row -> {
                    vo.setTotalCount(longOf(row.get("cnt")));
                    vo.setSuccessCount(longOf(row.get("successCnt")));
                    vo.setFailedCount(vo.getTotalCount() - vo.getSuccessCount());
                    vo.setAvgDurationMs(row.get("avgDuration") == null ? 0L : Math.round(doubleOf(row.get("avgDuration"))));
                    vo.setTodayCount(longOf(row.get("todayCnt")));
                    vo.setSuccessRate(vo.getTotalCount() == 0 ? 0.0
                            : Math.round(vo.getSuccessCount() * 1000.0 / vo.getTotalCount()) / 10.0);
                });

        LocalDate start = LocalDate.now().minusDays(TREND_DAYS - 1);
        Map<String, RecognitionStatsVO.TrendPoint> byDay = new LinkedHashMap<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate day = start.plusDays(i);
            RecognitionStatsVO.TrendPoint point = new RecognitionStatsVO.TrendPoint();
            point.setDate(day.format(DAY_LABEL));
            point.setTotal(0L);
            point.setSuccess(0L);
            byDay.put(day.format(DAY_KEY), point);
        }
        recognitionMapper.selectMaps(Wrappers.<AiRecognition>query()
                        .select("DATE_FORMAT(create_time, '%Y-%m-%d') AS day", "COUNT(*) AS cnt",
                                "SUM(CASE WHEN status = 'success' THEN 1 ELSE 0 END) AS successCnt")
                        .apply("create_time >= {0}", start.atStartOfDay())
                        .groupBy("DATE_FORMAT(create_time, '%Y-%m-%d')"))
                .forEach(row -> {
                    RecognitionStatsVO.TrendPoint point = byDay.get(String.valueOf(row.get("day")));
                    if (point != null) {
                        point.setTotal(longOf(row.get("cnt")));
                        point.setSuccess(longOf(row.get("successCnt")));
                    }
                });
        vo.setTrend(new ArrayList<>(byDay.values()));
        return vo;
    }

    private List<RecognitionVO> assembleRows(List<AiRecognition> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> userIds = new LinkedHashSet<>();
        records.forEach(r -> {
            if (r.getUserId() != null) {
                userIds.add(r.getUserId());
            }
        });
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        return records.stream().map(r -> {
            RecognitionVO vo = new RecognitionVO();
            vo.setId(r.getId());
            vo.setUserId(r.getUserId());
            User user = r.getUserId() == null ? null : users.get(r.getUserId());
            vo.setNickname(user == null ? null : user.getNickname());
            vo.setBizType(r.getBizType());
            vo.setBizTypeLabel(bizTypeLabel(r.getBizType()));
            vo.setImageUrl(r.getImageUrl());
            vo.setModel(r.getModel());
            vo.setParsed(JsonUtils.parse(r.getParsedJson(), VisionResult.class));
            vo.setDurationMs(r.getDurationMs());
            vo.setStatus(r.getStatus());
            vo.setErrorMsg(r.getErrorMsg());
            vo.setCreateTime(r.getCreateTime());
            return vo;
        }).toList();
    }

    private String bizTypeLabel(String bizType) {
        if (bizType == null) {
            return null;
        }
        return switch (bizType) {
            case "found" -> "拾获招领";
            case "lost" -> "寻物启事";
            case "depot" -> "台账入库";
            default -> bizType;
        };
    }

    private int pageNumOf(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private int pageSizeOf(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
    }

    private long longOf(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private double doubleOf(Object value) {
        return value == null ? 0.0 : Double.parseDouble(String.valueOf(value));
    }
}
