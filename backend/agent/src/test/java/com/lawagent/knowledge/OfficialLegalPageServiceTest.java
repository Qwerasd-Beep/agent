package com.lawagent.knowledge;

import com.lawagent.common.ApiException;
import com.lawagent.config.LegalFeatureProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OfficialLegalPageServiceTest {

    @Test
    void shouldRejectNonHttpsAndNonAllowlistedHostsBeforeNetworkAccess() {
        LegalFeatureProperties properties = new LegalFeatureProperties(
                new LegalFeatureProperties.Agent(true, 8),
                new LegalFeatureProperties.Rag(true, true, 3, "local",
                        new LegalFeatureProperties.Cloud(false, ""), 4000),
                new LegalFeatureProperties.Mcp(false, List.of(), List.of()),
                new LegalFeatureProperties.OfficialSources(
                        List.of("www.gov.cn"), 1024, 1000));
        OfficialLegalPageService service = new OfficialLegalPageService(properties);

        ApiException http = assertThrows(ApiException.class,
                () -> service.read("http://www.gov.cn/legal"));
        ApiException foreign = assertThrows(ApiException.class,
                () -> service.read("https://example.com/legal"));

        assertEquals("OFFICIAL_DOMAIN_FORBIDDEN", http.code());
        assertEquals("OFFICIAL_DOMAIN_FORBIDDEN", foreign.code());
    }
}
