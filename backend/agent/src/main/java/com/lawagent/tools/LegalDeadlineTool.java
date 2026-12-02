package com.lawagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Component
public class LegalDeadlineTool {

    @Tool(description = "计算两个明确日期之间的自然日天数；不得推测缺失日期")
    public long daysBetween(
            @ToolParam(description = "开始日期，格式 yyyy-MM-dd") String startDate,
            @ToolParam(description = "结束日期，格式 yyyy-MM-dd") String endDate) {
        return ChronoUnit.DAYS.between(LocalDate.parse(startDate), LocalDate.parse(endDate));
    }
}
