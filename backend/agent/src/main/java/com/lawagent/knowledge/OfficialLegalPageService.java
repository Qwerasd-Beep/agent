package com.lawagent.knowledge;

import com.lawagent.common.ApiException;
import com.lawagent.config.LegalFeatureProperties;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Service
public class OfficialLegalPageService {

    private static final int MAX_REDIRECTS = 3;
    private static final List<String> DEFAULT_DOMAINS = List.of(
            "www.gov.cn", "npc.gov.cn", "www.court.gov.cn", "www.spp.gov.cn", "www.moj.gov.cn");

    private final LegalFeatureProperties properties;
    private final HttpClient httpClient;

    public OfficialLegalPageService(LegalFeatureProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public OfficialLegalPage read(String publicUrl) {
        URI uri = validate(publicUrl);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpResponse<InputStream> response = send(uri);
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                if (redirect == MAX_REDIRECTS) {
                    throw error("OFFICIAL_REDIRECT_LIMIT", "官方页面重定向次数过多");
                }
                String location = response.headers().firstValue("location")
                        .orElseThrow(() -> error("OFFICIAL_REDIRECT_INVALID", "官方页面重定向缺少地址"));
                closeQuietly(response.body());
                uri = validate(uri.resolve(location).toString());
                continue;
            }
            if (status != 200) {
                closeQuietly(response.body());
                throw error("OFFICIAL_FETCH_FAILED", "官方页面暂时无法读取");
            }
            String contentType = response.headers().firstValue("content-type")
                    .orElse("").toLowerCase(Locale.ROOT);
            if (!(contentType.contains("text/html") || contentType.contains("text/plain")
                    || contentType.contains("application/xhtml+xml"))) {
                closeQuietly(response.body());
                throw error("OFFICIAL_CONTENT_TYPE_UNSUPPORTED", "官方页面格式不受支持");
            }
            return parseBody(uri, response.body());
        }
        throw error("OFFICIAL_FETCH_FAILED", "官方页面暂时无法读取");
    }

    private HttpResponse<InputStream> send(URI uri) {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "text/html,application/xhtml+xml,text/plain")
                .header("User-Agent", "LawAgentOfficialSourceReader/1.0")
                .GET()
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (Exception exception) {
            throw error("OFFICIAL_FETCH_FAILED", "官方来源连接失败");
        }
    }

    private OfficialLegalPage parseBody(URI uri, InputStream input) {
        int limit = properties.officialSources() == null
                ? 2_097_152 : Math.max(1024, properties.officialSources().maxResponseBytes());
        try (input) {
            byte[] bytes = input.readNBytes(limit + 1);
            if (bytes.length > limit) {
                throw error("OFFICIAL_RESPONSE_TOO_LARGE", "官方页面超过允许大小");
            }
            String html = new String(bytes, StandardCharsets.UTF_8);
            Document document = Jsoup.parse(html, uri.toString());
            document.select("script,style,noscript,nav,footer").remove();
            String title = document.title().trim();
            String text = document.body() == null ? document.text() : document.body().text();
            int textLimit = properties.officialSources() == null
                    ? 30_000 : Math.max(500, properties.officialSources().maxTextChars());
            String normalized = text.replaceAll("\\s+", " ").trim();
            if (normalized.length() > textLimit) {
                normalized = normalized.substring(0, textLimit);
            }
            if (normalized.isBlank()) {
                throw error("OFFICIAL_EMPTY_PAGE", "官方页面没有可读取的正文");
            }
            return new OfficialLegalPage(uri.toString(), title, normalized);
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw error("OFFICIAL_FETCH_FAILED", "官方页面读取失败");
        }
    }

    private URI validate(String value) {
        try {
            URI uri = URI.create(value == null ? "" : value.trim()).normalize();
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            List<String> domains = properties.officialSources() == null
                    || properties.officialSources().allowedDomains() == null
                    || properties.officialSources().allowedDomains().isEmpty()
                    ? DEFAULT_DOMAINS : properties.officialSources().allowedDomains();
            boolean allowed = domains.stream()
                    .map(domain -> domain.toLowerCase(Locale.ROOT))
                    .anyMatch(domain -> host.equals(domain) || host.endsWith("." + domain));
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !allowed
                    || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                throw error("OFFICIAL_DOMAIN_FORBIDDEN", "只允许访问白名单内的官方 HTTPS 来源");
            }
            return uri;
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw error("OFFICIAL_URL_INVALID", "官方来源地址不合法");
        }
    }

    private ApiException error(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private void closeQuietly(InputStream input) {
        try {
            input.close();
        } catch (Exception ignored) {
            // The response is discarded; closing errors are not user-actionable.
        }
    }
}
