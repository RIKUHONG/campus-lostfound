package com.lostfound.project.dto;

import lombok.Data;

/**
 * AI 识别记录查询：状态/业务类型/模型关键词组合筛选
 */
@Data
public class RecognitionQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** success / failed（null 全部） */
    private String status;

    /** found 拾获招领 / lost 寻物启事 / depot 台账入库（null 全部） */
    private String bizType;

    /** 模型名关键词（LIKE） */
    private String model;
}
