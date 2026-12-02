package com.lawagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.regex.Pattern;

public class DocumentRedactionTool {

    private static final Pattern ID_CARD = Pattern.compile(
            "(?<!\\d)(\\d{6})(\\d{8})(\\d{3}[\\dXx])(?!\\d)");
    private static final Pattern MOBILE = Pattern.compile("(?<!\\d)(1[3-9]\\d)(\\d{4})(\\d{4})(?!\\d)");
    private static final Pattern BANK_CARD = Pattern.compile("(?<!\\d)(\\d{6})\\d{6,11}(\\d{4})(?!\\d)");

    @Tool(description = "对准备交给律师的文本做基础脱敏，隐藏身份证、手机号和银行卡中间部分")
    public String redactSensitiveData(
            @ToolParam(description = "需要脱敏的案件说明或文书草稿") String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String result = ID_CARD.matcher(text).replaceAll("$1********$3");
        result = MOBILE.matcher(result).replaceAll("$1****$3");
        return BANK_CARD.matcher(result).replaceAll("$1********$2");
    }
}
