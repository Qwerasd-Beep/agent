package com.lawagent.tools;

import com.lawagent.knowledge.OfficialLegalPage;
import com.lawagent.knowledge.OfficialLegalPageService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class OfficialLegalPageReaderTool {

    private final OfficialLegalPageService pageService;

    public OfficialLegalPageReaderTool(OfficialLegalPageService pageService) {
        this.pageService = pageService;
    }

    @Tool(description = "管理员专用：只读访问白名单官方 HTTPS 法规页面，不执行脚本或保存任意文件")
    public OfficialLegalPage readOfficialLegalPage(
            @ToolParam(description = "官方 HTTPS 页面地址") String url) {
        return pageService.read(url);
    }
}
