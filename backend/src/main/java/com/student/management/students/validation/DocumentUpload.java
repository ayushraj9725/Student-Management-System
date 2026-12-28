package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

public record DocumentUpload(String name, String contentType, byte[] bytes) {
    public static final int MAX_BYTES = 2 * 1024 * 1024;

    public static DocumentUpload validate(Upload input) {
        if (input.issueDate() != null && input.expiryDate() != null && input.expiryDate().isBefore(input.issueDate())) {
            throw new BadRequestException("Expiry date cannot precede issue date.");
        }
        var file = input.file();
        if (file.getSize() > MAX_BYTES) throw new MaxUploadSizeExceededException(MAX_BYTES);
        String name = file.getOriginalFilename();
        if (name == null || name.length() > 255 || name.lastIndexOf('.') < 1 || name.contains("/")
                || name.contains("\\") || name.chars().anyMatch(Character::isISOControl)) throw invalid();
        var type = switch (name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "pdf" -> "application/pdf";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            default -> throw invalid();
        };
        byte[] bytes;
        try (var stream = file.getInputStream()) {
            bytes = stream.readNBytes(MAX_BYTES + 1);
        } catch (IOException failure) {
            throw invalid();
        }
        if (bytes.length > MAX_BYTES) throw new MaxUploadSizeExceededException(MAX_BYTES);
        if (bytes.length < 12 || !validContent(bytes, type)) throw invalid();
        return new DocumentUpload(name, type, bytes);
    }

    private static boolean validContent(byte[] bytes, String type) {
        try {
            if (type.equals("application/pdf")) {
                if (!new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) return false;
                try (var source = new RandomAccessReadBuffer(bytes); var pdf = new PDFParser(source).parse(false)) {
                    return !pdf.isEncrypted() && pdf.getNumberOfPages() > 0 && pdf.getPage(0) != null;
                }
            }
            return validImage(bytes, type);
        } catch (IOException | RuntimeException malformed) {
            return false;
        }
    }

    private static boolean validImage(byte[] bytes, String type) throws IOException {
        boolean jpeg = type.equals("image/jpeg");
        int end = bytes.length;
        if (jpeg && (bytes[end - 2] != (byte) 0xff || bytes[end - 1] != (byte) 0xd9)) return false;
        if (!jpeg && !HexFormat.of().formatHex(bytes, end - 12, end).equals("0000000049454e44ae426082")) return false;
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var reader = ImageIO.getImageReadersByMIMEType(type).next();
            try {
                reader.setInput(stream, true, true);
                reader.addIIOReadWarningListener((source, message) -> { throw invalid(); });
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if ((long) width * height > 64_000_000) return false;
                var params = reader.getDefaultReadParam();
                int sample = Math.max(width, height) / 1024 + 1;
                params.setSourceSubsampling(sample, sample, 0, 0);
                return reader.read(0, params) != null;
            } finally {
                reader.dispose();
            }
        }
    }

    public static String checksum(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static BadRequestException invalid() {
        return new BadRequestException("Upload a valid PDF, JPG or PNG file up to 2 MB.");
    }
}
