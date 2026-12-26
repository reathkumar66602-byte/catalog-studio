package com.catalogstudio.shoot.service;

import com.catalogstudio.ai.ImagePayloadOptimizer;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiCatalogImageEditor implements CatalogImageEditor {

    private static final int MAX_REFERENCE_EDGE_PX = 1280;
    private static final int MAX_TRANSIENT_ATTEMPTS = 3;
    private static final String DEFAULT_IMAGE_MODEL = "gpt-image-2";
    private static final List<String> FALLBACK_IMAGE_MODELS = List.of(
            "gpt-image-2",
            "gpt-image-2.6-flare",
            "gpt-image-2.5-flare",
            "gpt-image-1.5",
            "gpt-image-1-mini"
    );
    private static final long MODEL_CACHE_TTL_MS = Duration.ofHours(1).toMillis();
    private static final URI EDITS_URI = URI.create("https://api.openai.com/v1/images/edits");
    private static final URI MODELS_URI = URI.create("https://api.openai.com/v1/models");

    private record CachedModel(String configuredModel, String resolvedModel, long expiresAtMillis) {}

    private static final class ModelUnavailableException extends RuntimeException {
        private final ApiException apiException;

        private ModelUnavailableException(ApiException apiException) {
            super(apiException.getMessage(), apiException);
            this.apiException = apiException;
        }
    }

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private volatile CachedModel cachedFallbackModel;

    @Override
    public byte[] edit(List<ShootPlan.Ref> images, String prompt, String size) {
        if (!StringUtils.hasText(properties.ai().apiKey())) {
            throw ApiException.unavailable("AI_API_KEY is not configured");
        }
        if (images == null || images.isEmpty()) {
            throw ApiException.badRequest("A garment photo is required");
        }

        List<ShootPlan.Ref> normalized = normalizeReferences(images);
        String configured = properties.ai().imageModel();
        String configuredModel = StringUtils.hasText(configured) ? configured.trim() : DEFAULT_IMAGE_MODEL;
        List<String> candidates = candidateModels(configuredModel);

        ApiException lastModelError = null;
        try {
            for (String candidate : candidates) {
                try {
                    byte[] result = editWithModel(normalized, prompt, size, candidate);
                    if (!candidate.equalsIgnoreCase(configuredModel)) {
                        log.info("OpenAI image model '{}' unavailable; resolved fallback model '{}'", configuredModel, candidate);
                        cachedFallbackModel = new CachedModel(
                                configuredModel, candidate, System.currentTimeMillis() + MODEL_CACHE_TTL_MS);
                    }
                    return result;
                } catch (ModelUnavailableException ex) {
                    lastModelError = ex.apiException;
                    log.warn("OpenAI image model '{}' is not available on this API key; trying next fallback", candidate);
                }
            }

            // Final dynamic discovery via GET /v1/models in case OpenAI renamed image models again.
            String discovered = discoverAvailableImageModel(candidates);
            if (StringUtils.hasText(discovered)) {
                byte[] result = editWithModel(normalized, prompt, size, discovered);
                log.info("OpenAI image model '{}' unavailable; dynamically discovered '{}'", configuredModel, discovered);
                cachedFallbackModel = new CachedModel(
                        configuredModel, discovered, System.currentTimeMillis() + MODEL_CACHE_TTL_MS);
                return result;
            }

            if (lastModelError != null) {
                throw lastModelError;
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "No compatible OpenAI image model is available for this API key");
        } catch (ApiException ex) {
            throw ex;
        } catch (ModelUnavailableException ex) {
            throw ex.apiException;
        } catch (HttpTimeoutException ex) {
            throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "OpenAI image generation timed out. Please try again.");
        } catch (Exception ex) {
            log.warn("OpenAI image edit failed: {}", ex.toString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI image generation failed. Please retry.");
        }
    }

    private List<String> candidateModels(String configuredModel) {
        java.util.LinkedHashSet<String> ordered = new java.util.LinkedHashSet<>();
        CachedModel cached = cachedFallbackModel;
        if (cached != null
                && cached.configuredModel().equalsIgnoreCase(configuredModel)
                && System.currentTimeMillis() < cached.expiresAtMillis()) {
            ordered.add(cached.resolvedModel());
        }
        ordered.add(configuredModel);
        ordered.addAll(FALLBACK_IMAGE_MODELS);
        return new ArrayList<>(ordered);
    }

    private byte[] editWithModel(List<ShootPlan.Ref> normalized, String prompt, String size, String model) throws Exception {
        boolean gptImage = model.toLowerCase(Locale.ROOT).startsWith("gpt-image");
        // Only gpt-image-1 supports input_fidelity; gpt-image-2+ rejects it with invalid_input_fidelity_model.
        boolean sendInputFidelity = "gpt-image-1".equalsIgnoreCase(model);
        boolean sendOutputFormat = gptImage;
        return executeWithRetries(normalized, prompt, size, model, sendInputFidelity, sendOutputFormat);
    }

    private String discoverAvailableImageModel(List<String> alreadyTried) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(MODELS_URI)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + properties.ai().apiKey().trim())
                    .GET()
                    .build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 400 || res.body() == null) {
                return null;
            }
            JsonNode data = objectMapper.readTree(res.body()).path("data");
            if (!data.isArray()) {
                return null;
            }
            List<String> found = new ArrayList<>();
            for (JsonNode item : data) {
                String id = item.path("id").asText("").trim();
                if (id.toLowerCase(Locale.ROOT).startsWith("gpt-image")) {
                    found.add(id);
                }
            }
            found.sort((a, b) -> {
                // Prefer unversioned aliases (shorter names without date suffix) and newer version numbers.
                boolean aDated = a.matches(".*-20\\d{2}-\\d{2}-\\d{2}$");
                boolean bDated = b.matches(".*-20\\d{2}-\\d{2}-\\d{2}$");
                if (aDated != bDated) {
                    return aDated ? 1 : -1;
                }
                return b.compareToIgnoreCase(a);
            });
            for (String id : found) {
                boolean tried = alreadyTried.stream().anyMatch(m -> m.equalsIgnoreCase(id));
                if (!tried) {
                    return id;
                }
            }
        } catch (Exception ex) {
            log.warn("Could not query OpenAI /v1/models for image model discovery: {}", ex.getMessage());
        }
        return null;
    }

    private byte[] executeWithRetries(
            List<ShootPlan.Ref> images,
            String prompt,
            String size,
            String model,
            boolean sendInputFidelity,
            boolean sendOutputFormat
    ) throws Exception {
        boolean useInputFidelity = sendInputFidelity;
        boolean useOutputFormat = sendOutputFormat;
        boolean retriedParamFallback = false;

        for (int attempt = 1; attempt <= MAX_TRANSIENT_ATTEMPTS; attempt++) {
            String boundary = "----CatalogStudio" + UUID.randomUUID().toString().replace("-", "");
            byte[] body = multipart(boundary, images, prompt, size, model, useInputFidelity, useOutputFormat);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(EDITS_URI)
                    .timeout(Duration.ofSeconds(180))
                    .header("Authorization", "Bearer " + properties.ai().apiKey().trim())
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();

            HttpResponse<String> response;
            try {
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (HttpTimeoutException ex) {
                throw ex;
            } catch (IOException ex) {
                if (attempt < MAX_TRANSIENT_ATTEMPTS) {
                    log.warn("OpenAI image edit network error on attempt {}/{}: {}", attempt, MAX_TRANSIENT_ATTEMPTS, ex.getMessage());
                    sleepBackoff(attempt);
                    continue;
                }
                throw ex;
            }

            int status = response.statusCode();
            if (status >= 400) {
                String errorBody = response.body() == null ? "" : response.body();
                String lower = errorBody.toLowerCase(Locale.ROOT);

                if (isModelUnavailable(status, errorBody, lower)) {
                    throw new ModelUnavailableException(failure(response));
                }

                // If OpenAI rejects optional parameters (e.g. input_fidelity/output_format on another model tier),
                // drop them and retry immediately once instead of failing the user's shoot.
                if (status == 400 && !retriedParamFallback
                        && (lower.contains("unknown_parameter") || lower.contains("unknown parameter")
                        || lower.contains("invalid_input_fidelity")
                        || lower.contains("input_fidelity") || lower.contains("output_format") || lower.contains("output_compression"))) {
                    log.warn("OpenAI rejected optional parameter on model={}, retrying with core parameters only", model);
                    useInputFidelity = false;
                    useOutputFormat = false;
                    retriedParamFallback = true;
                    attempt--;
                    continue;
                }

                if ((status == 429 || status >= 500) && attempt < MAX_TRANSIENT_ATTEMPTS) {
                    log.warn("OpenAI image edit transient status={} on attempt {}/{}; retrying", status, attempt, MAX_TRANSIENT_ATTEMPTS);
                    sleepBackoff(attempt);
                    continue;
                }
                throw failure(response);
            }

            JsonNode data = objectMapper.readTree(response.body()).path("data").path(0);
            String encoded = data.path("b64_json").asText("");
            if (!encoded.isBlank()) {
                return Base64.getDecoder().decode(encoded);
            }
            String imageUrl = data.path("url").asText("");
            if (!imageUrl.isBlank()) {
                return downloadGeneratedUrl(imageUrl);
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI did not return an image");
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI image generation failed after retries");
    }

    private byte[] downloadGeneratedUrl(String imageUrl) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(imageUrl))
                .timeout(Duration.ofSeconds(45))
                .GET()
                .build();
        HttpResponse<byte[]> res = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() >= 400 || res.body() == null || res.body().length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not download generated image from OpenAI");
        }
        return res.body();
    }

    private List<ShootPlan.Ref> normalizeReferences(List<ShootPlan.Ref> images) {
        List<ShootPlan.Ref> out = new ArrayList<>(images.size());
        for (int i = 0; i < images.size(); i++) {
            ShootPlan.Ref ref = images.get(i);
            ImagePayloadOptimizer.OptimizedImage opt = ImagePayloadOptimizer.optimizeForAi(
                    ref.bytes(), ref.contentType(), MAX_REFERENCE_EDGE_PX, 0.88f);
            String baseName = ref.filename() == null ? "garment-" + (i + 1) : stripExtension(ref.filename());
            out.add(new ShootPlan.Ref(baseName + opt.extension(), opt.contentType(), opt.bytes()));
        }
        return out;
    }

    private byte[] multipart(
            String boundary,
            List<ShootPlan.Ref> images,
            String prompt,
            String size,
            String model,
            boolean includeInputFidelity,
            boolean includeOutputFormat
    ) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        textPart(out, boundary, "model", model);
        textPart(out, boundary, "prompt", prompt);
        textPart(out, boundary, "n", "1");
        String imageSize = "auto".equals(size) || "1024x1536".equals(size) || "1024x1024".equals(size) || "1536x1024".equals(size)
                ? size
                : "auto";
        textPart(out, boundary, "size", imageSize);
        if (model.toLowerCase(Locale.ROOT).startsWith("gpt-image")) {
            textPart(out, boundary, "quality", imageQuality());
        }
        if (includeInputFidelity) {
            textPart(out, boundary, "input_fidelity", imageInputFidelity());
        }
        if (includeOutputFormat) {
            // Compressed JPEG shrinks OpenAI response payloads 5-8x vs raw PNG, cutting latency significantly.
            textPart(out, boundary, "output_format", "jpeg");
            textPart(out, boundary, "output_compression", "88");
        }
        int index = 1;
        String field = images.size() > 1 ? "image[]" : "image";
        for (ShootPlan.Ref image : images) {
            String type = image.contentType() == null ? "image/jpeg" : image.contentType();
            String filename = image.filename() == null ? "garment-" + index + extension(type) : image.filename();
            filePart(out, boundary, field, filename, type, image.bytes());
            index++;
        }
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private String imageQuality() {
        String raw = properties.ai().imageQuality();
        String quality = StringUtils.hasText(raw) ? raw.trim().toLowerCase(Locale.ROOT) : "medium";
        return switch (quality) {
            case "low", "medium", "high", "auto" -> quality;
            default -> "medium";
        };
    }

    private String imageInputFidelity() {
        String raw = properties.ai().imageInputFidelity();
        String fidelity = StringUtils.hasText(raw) ? raw.trim().toLowerCase(Locale.ROOT) : "high";
        return "low".equals(fidelity) ? "low" : "high";
    }

    private static void sleepBackoff(int attempt) {
        try {
            Thread.sleep(attempt == 1 ? 1500L : 3000L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private static void textPart(ByteArrayOutputStream out, String boundary, String name, String value) throws Exception {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static void filePart(
            ByteArrayOutputStream out,
            String boundary,
            String name,
            String filename,
            String contentType,
            byte[] bytes
    ) throws Exception {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"; filename=\"" + filename + "\"\r\n")
                .getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    private boolean isModelUnavailable(int status, String errorBody, String lower) {
        if (status != 400 && status != 403 && status != 404) {
            return false;
        }
        try {
            JsonNode err = objectMapper.readTree(errorBody).path("error");
            String code = err.path("code").asText("").toLowerCase(Locale.ROOT);
            String param = err.path("param").asText("").toLowerCase(Locale.ROOT);
            String msg = err.path("message").asText("").toLowerCase(Locale.ROOT);
            if ("model_not_found".equals(code) || "model".equals(param)) {
                return true;
            }
            if (msg.contains("model") && (msg.contains("does not exist") || msg.contains("not found") || msg.contains("not have access"))) {
                return true;
            }
        } catch (Exception ignored) {
            // fall through to substring check
        }
        return lower.contains("model_not_found")
                || (lower.contains("model") && (lower.contains("does not exist") || lower.contains("not have access")));
    }

    private ApiException failure(HttpResponse<String> response) {
        String errorBody = response.body() == null ? "" : response.body();
        String snippet = errorBody.length() > 600 ? errorBody.substring(0, 600) : errorBody;
        String parsedMessage = "";
        String parsedCode = "";
        try {
            JsonNode err = objectMapper.readTree(errorBody).path("error");
            parsedMessage = err.path("message").asText("");
            parsedCode = err.path("code").asText("");
        } catch (Exception ignored) {
            // non-JSON body
        }
        log.warn("OpenAI image edit failed status={} code={} body={}", response.statusCode(), parsedCode, snippet);
        String lower = (errorBody + " " + parsedMessage + " " + parsedCode).toLowerCase(Locale.ROOT);
        if (lower.contains("insufficient_quota") || lower.contains("billing_not_active") || lower.contains("billing_hard_limit")) {
            return new ApiException(HttpStatus.PAYMENT_REQUIRED, "OpenAI billing or quota is not available for this API key");
        }
        if (lower.contains("organization must be verified")) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    "OpenAI organization verification is required for this image model. Verify your OpenAI org in OpenAI settings.");
        }
        if (response.statusCode() == 401) {
            return new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI API key was rejected");
        }
        if (response.statusCode() == 403) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    StringUtils.hasText(parsedMessage)
                            ? "OpenAI rejected the image model request: " + sanitizeError(parsedMessage)
                            : "OpenAI API key does not have permission for this image model");
        }
        if (response.statusCode() == 429 || lower.contains("rate_limit")) {
            return new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "OpenAI image service is busy right now. Please wait a few seconds and try again.");
        }
        if (lower.contains("content_policy") || lower.contains("moderation_blocked") || lower.contains("safety system")) {
            return new ApiException(HttpStatus.BAD_GATEWAY,
                    "OpenAI safety filter blocked this photo. Try a clearer garment photo with plain background.");
        }
        if (StringUtils.hasText(parsedMessage)) {
            return new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI image generation failed: " + sanitizeError(parsedMessage));
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI image generation failed");
    }

    private static String sanitizeError(String message) {
        String clean = message.replaceAll("sk-[A-Za-z0-9_\\-]+", "[redacted]").trim();
        return clean.length() > 220 ? clean.substring(0, 220) + "..." : clean;
    }
}
