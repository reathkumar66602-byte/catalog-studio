package com.catalogstudio.email.campaigns;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
public class ZohoCampaignsClient {

    private final ZohoCampaignsProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    private String cachedToken;
    private Instant tokenExpiresAt = Instant.EPOCH;

    @Autowired
    public ZohoCampaignsClient(ZohoCampaignsProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, RestClient.create());
    }

    ZohoCampaignsClient(ZohoCampaignsProperties properties, ObjectMapper objectMapper, RestClient restClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    public boolean configured() {
        return properties.configured();
    }

    public String createPrivateList(String listName, String emailIdsCsv) {
        MultiValueMap<String, String> form = baseForm();
        form.add("listname", listName);
        form.add("signupform", "private");
        form.add("mode", "newlist");
        form.add("listdescription", "Catalog Studio campaign audience");
        form.add("emailids", emailIdsCsv);
        JsonNode body = post("addlistandcontacts", form);
        String listKey = text(body, "listkey");
        if (!StringUtils.hasText(listKey) && body.has("response")) {
            listKey = text(body.get("response"), "listkey");
        }
        if (!StringUtils.hasText(listKey)) {
            throw new IllegalStateException(errorOf(body, "Zoho Campaigns did not return a list key"));
        }
        return listKey;
    }

    public void addEmails(String listKey, String emailIdsCsv) {
        MultiValueMap<String, String> form = baseForm();
        form.add("listkey", listKey);
        form.add("emailids", emailIdsCsv);
        JsonNode body = post("addlistsubscribersinbulk", form);
        requireSuccess(body, "Could not add contacts to Zoho Campaigns list");
    }

    public void subscribe(String listKey, Map<String, String> contactFields, String topicId) {
        MultiValueMap<String, String> form = baseForm();
        form.add("listkey", listKey);
        try {
            form.add("contactinfo", objectMapper.writeValueAsString(contactFields));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not encode Zoho Campaigns contact");
        }
        form.add("source", "CatalogStudio");
        if (StringUtils.hasText(topicId)) {
            form.add("topic_id", topicId.trim());
        }
        JsonNode body = post("json/listsubscribe", form);
        requireSuccess(body, "Could not subscribe contact in Zoho Campaigns");
    }

    public void ensureCustomField(String fieldName) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("type", "json");
        form.add("fieldname", fieldName);
        form.add("fieldtype", "Text");
        form.add("fieldlength", "80");
        try {
            JsonNode body = post("custom/add", form);
            String code = codeOf(body);
            if ("916".equals(code) || isSuccess(body)) {
                return;
            }
            log.info("Zoho Campaigns custom field {} response code={}", fieldName, code);
        } catch (RuntimeException ex) {
            log.info("Zoho Campaigns custom field {} skipped: {}", fieldName, ex.getMessage());
        }
    }

    public void ensureMergeTag(String fieldName, String mailDefault) {
        String query = "type=json"
                + "&mergename=" + fieldName
                + "&fieldname=" + fieldName
                + "&tagtype=custom"
                + "&fieldtype=Text"
                + "&mailvalue=" + (mailDefault == null ? "" : mailDefault)
                + "&socialvalue=" + (mailDefault == null ? "" : mailDefault)
                + "&mailval=" + (mailDefault == null ? "" : mailDefault)
                + "&socialval=" + (mailDefault == null ? "" : mailDefault);
        try {
            JsonNode body = get("merge/create", query);
            String code = codeOf(body);
            if ("917".equals(code) || isSuccess(body)) {
                return;
            }
            log.info("Zoho Campaigns merge tag {} response code={}", fieldName, code);
        } catch (RuntimeException ex) {
            log.info("Zoho Campaigns merge tag {} skipped: {}", fieldName, ex.getMessage());
        }
    }

    public String createCampaign(
            String campaignName,
            String subject,
            String contentUrl,
            String listKey,
            String fromEmail,
            String fromName,
            String topicId
    ) {
        MultiValueMap<String, String> form = baseForm();
        form.add("campaignname", campaignName);
        form.add("subject", subject);
        form.add("from_email", fromEmail);
        form.add("from_name", fromName);
        form.add("content_url", contentUrl);
        try {
            Map<String, Object> lists = new LinkedHashMap<>();
            lists.put(listKey, java.util.List.of());
            form.add("list_details", objectMapper.writeValueAsString(lists));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not encode Zoho Campaigns list details");
        }
        if (StringUtils.hasText(topicId)) {
            form.add("topicId", topicId.trim());
        }
        JsonNode body = post("createCampaign", form);
        String campaignKey = text(body, "campaignKey");
        if (!StringUtils.hasText(campaignKey) && body.has("response")) {
            campaignKey = text(body.get("response"), "campaignKey");
        }
        if (!StringUtils.hasText(campaignKey)) {
            throw new IllegalStateException(errorOf(body, "Zoho Campaigns did not return a campaign key"));
        }
        return campaignKey;
    }

    public void sendCampaign(String campaignKey) {
        MultiValueMap<String, String> form = baseForm();
        form.add("campaignkey", campaignKey);
        JsonNode body = post("sendcampaign", form);
        requireSuccess(body, "Zoho Campaigns did not accept the send");
        String status = text(body, "campaign_status");
        if (!StringUtils.hasText(status) && body.has("response")) {
            status = text(body.get("response"), "campaign_status");
        }
        if (StringUtils.hasText(status)
                && status.toLowerCase().contains("review")
                && !status.toLowerCase().contains("progress")) {
            throw new IllegalStateException("Zoho Campaigns held this send for review: " + status);
        }
    }

    private JsonNode get(String path, String query) {
        String token = accessToken();
        String raw = restClient.get()
                .uri(properties.resolvedApiBaseUrl() + "/" + path + "?" + query)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Zoho-oauthtoken " + token)
                .retrieve()
                .onStatus(status -> status.isError(), (request, response) -> {
                    String err = new String(response.getBody().readAllBytes());
                    throw new IllegalStateException("Zoho Campaigns HTTP " + response.getStatusCode().value()
                            + ": " + abbreviate(err));
                })
                .body(String.class);
        return parse(raw);
    }

    private JsonNode post(String path, MultiValueMap<String, String> form) {
        String token = accessToken();
        String raw = restClient.post()
                .uri(properties.resolvedApiBaseUrl() + "/" + path)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Zoho-oauthtoken " + token)
                .body(form)
                .retrieve()
                .onStatus(status -> status.isError(), (request, response) -> {
                    String err = new String(response.getBody().readAllBytes());
                    throw new IllegalStateException("Zoho Campaigns HTTP " + response.getStatusCode().value()
                            + ": " + abbreviate(err));
                })
                .body(String.class);
        return parse(raw);
    }

    private synchronized String accessToken() {
        if (StringUtils.hasText(cachedToken) && Instant.now().isBefore(tokenExpiresAt)) {
            return cachedToken;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("refresh_token", properties.refreshToken().trim());
        form.add("client_id", properties.clientId().trim());
        form.add("client_secret", properties.clientSecret().trim());
        form.add("grant_type", "refresh_token");
        String raw = restClient.post()
                .uri(properties.resolvedAccountsUrl() + "/oauth/v2/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .onStatus(status -> status.isError(), (request, response) -> {
                    String err = new String(response.getBody().readAllBytes());
                    throw new IllegalStateException("Zoho Campaigns OAuth HTTP " + response.getStatusCode().value()
                            + ": " + abbreviate(err));
                })
                .body(String.class);
        JsonNode body = parse(raw);
        String token = text(body, "access_token");
        if (!StringUtils.hasText(token)) {
            throw new IllegalStateException(errorOf(body, "Zoho Campaigns OAuth did not return an access token"));
        }
        int expires = body.path("expires_in").asInt(3600);
        cachedToken = token;
        tokenExpiresAt = Instant.now().plusSeconds(Math.max(60, expires - 120));
        return cachedToken;
    }

    private MultiValueMap<String, String> baseForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("resfmt", "JSON");
        return form;
    }

    private JsonNode parse(String raw) {
        if (!StringUtils.hasText(raw)) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Zoho Campaigns returned a non-JSON response");
        }
    }

    static boolean isSuccess(JsonNode body) {
        if (body == null) {
            return false;
        }
        String status = text(body, "status");
        if (!StringUtils.hasText(status) && body.has("response")) {
            status = text(body.get("response"), "status");
        }
        if ("success".equalsIgnoreCase(status)) {
            return true;
        }
        String code = codeOf(body);
        return "0".equals(code) || "200".equals(code);
    }

    private static void requireSuccess(JsonNode body, String fallback) {
        if (!isSuccess(body) && !StringUtils.hasText(text(body, "listkey"))
                && !StringUtils.hasText(text(body, "campaignKey"))) {
            throw new IllegalStateException(errorOf(body, fallback));
        }
    }

    private static String errorOf(JsonNode body, String fallback) {
        if (body == null) {
            return fallback;
        }
        String message = firstText(body, "message", "Message", "error", "msg");
        if (!StringUtils.hasText(message) && body.has("response")) {
            message = firstText(body.get("response"), "message", "Message", "error");
        }
        String code = codeOf(body);
        if (StringUtils.hasText(message) && StringUtils.hasText(code)) {
            return "Zoho Campaigns " + code + ": " + message;
        }
        if (StringUtils.hasText(message)) {
            return "Zoho Campaigns: " + message;
        }
        return fallback;
    }

    private static String codeOf(JsonNode body) {
        String code = firstText(body, "code", "Code");
        if (!StringUtils.hasText(code) && body != null && body.has("response")) {
            code = firstText(body.get("response"), "code", "Code");
        }
        return code;
    }

    private static String firstText(JsonNode body, String... keys) {
        if (body == null) {
            return "";
        }
        for (String key : keys) {
            String value = text(body, key);
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private static String text(JsonNode body, String key) {
        if (body == null || !body.has(key) || body.get(key).isNull()) {
            return "";
        }
        return body.get(key).asText("");
    }

    private static String abbreviate(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= 180 ? value : value.substring(0, 180);
    }
}
