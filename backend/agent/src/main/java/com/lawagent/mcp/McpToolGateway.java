package com.lawagent.mcp;

import com.lawagent.auth.LawPrincipal;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;
import java.util.UUID;

/**
 * Reviewed MCP integrations exposed to the legal agent.
 */
public interface McpToolGateway {

    String providerId();

    List<ToolCallback> reviewedToolCallbacks(LawPrincipal principal, UUID caseId);
}
