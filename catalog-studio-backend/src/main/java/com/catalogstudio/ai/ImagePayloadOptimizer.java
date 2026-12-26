package com.catalogstudio.ai;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import lombok.extern.slf4j.Slf4j;

/**
 * Normalizes and downscales oversized uploaded images before sending them to AI APIs.
 * Keeps uploads fast, reduces memory/bandwidth, and avoids OpenAI 400 errors from
 * odd colour profiles or huge raw camera photos.
 */
@Slf4j
public final class ImagePayloadOptimizer {

    private static final int REENCODE_THRESHOLD_BYTES = 450 * 1024;

    private ImagePayloadOptimizer() {}

    public record OptimizedImage(byte[] bytes, String contentType, String extension) {}

    public static OptimizedImage optimizeForAi(byte[] rawBytes, String contentType, int maxEdgePx, float jpegQuality) {
        if (rawBytes == null || rawBytes.length == 0) {
            return new OptimizedImage(new byte[0], "image/jpeg", ".jpg");
        }
        String normalizedType = normalizeType(contentType);
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (source == null) {
                return new OptimizedImage(rawBytes, normalizedType, extension(normalizedType));
            }
            int width = source.getWidth();
            int height = source.getHeight();
            int longest = Math.max(width, height);
            boolean needsResize = longest > maxEdgePx;
            boolean needsNormalize = needsResize
                    || rawBytes.length > REENCODE_THRESHOLD_BYTES
                    || source.getType() != BufferedImage.TYPE_INT_RGB;
            if (!needsNormalize && "image/jpeg".equals(normalizedType)) {
                return new OptimizedImage(rawBytes, "image/jpeg", ".jpg");
            }
            int targetW = width;
            int targetH = height;
            if (needsResize) {
                double scale = (double) maxEdgePx / (double) longest;
                targetW = Math.max(1, (int) Math.round(width * scale));
                targetH = Math.max(1, (int) Math.round(height * scale));
            }
            BufferedImage rgb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, targetW, targetH);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(source, 0, 0, targetW, targetH, null);
            } finally {
                g.dispose();
            }
            byte[] encoded = writeJpeg(rgb, jpegQuality);
            if (encoded.length > 0 && (needsResize || encoded.length < rawBytes.length || !"image/jpeg".equals(normalizedType))) {
                return new OptimizedImage(encoded, "image/jpeg", ".jpg");
            }
            return new OptimizedImage(rawBytes, normalizedType, extension(normalizedType));
        } catch (Exception ex) {
            log.debug("Falling back to original image bytes ({} bytes): {}", rawBytes.length, ex.getMessage());
            return new OptimizedImage(rawBytes, normalizedType, extension(normalizedType));
        }
    }

    public static String sniffImageContentType(byte[] bytes, String fallback) {
        if (bytes != null && bytes.length >= 12) {
            if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
                return "image/jpeg";
            }
            if (bytes[0] == (byte) 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
                return "image/png";
            }
            if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
                return "image/webp";
            }
        }
        return normalizeType(fallback);
    }

    private static byte[] writeJpeg(BufferedImage image, float quality) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            ImageIO.write(image, "jpg", out);
            return out.toByteArray();
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(Math.max(0.5f, Math.min(0.95f, quality)));
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static String normalizeType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "image/jpeg";
        }
        String lower = contentType.trim().toLowerCase();
        if ("image/jpg".equals(lower) || "image/pjpeg".equals(lower)) {
            return "image/jpeg";
        }
        return lower;
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }
}
