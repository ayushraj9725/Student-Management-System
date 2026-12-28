package com.student.management.students.report;

import com.openhtmltopdf.extend.OutputDevice;
import com.openhtmltopdf.outputdevice.helper.ExternalResourceControlPriority;
import com.openhtmltopdf.pdfboxout.PdfBoxOutputDevice;
import com.openhtmltopdf.pdfboxout.PdfBoxTextRenderer;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.render.JustificationInfo;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

public final class ReportRenderer {
    private ReportRenderer() {}

    public static byte[] pdf(String html) {
        var output = new ByteArrayOutputStream();
        var builder = new PdfRendererBuilder();
        builder.useFont(() -> ReportRenderer.class.getResourceAsStream("/fonts/NotoSans-Regular.ttf"), "NotoSans");
        builder.useFont(() -> ReportRenderer.class.getResourceAsStream("/fonts/NotoSansDevanagari-Regular.ttf"), "NotoDevanagari");
        builder.useExternalResourceAccessControl((uri, type) -> uri != null && uri.startsWith("data:image/png;base64,"),
                ExternalResourceControlPriority.RUN_BEFORE_RESOLVING_URI);
        builder.withHtmlContent(html, null);
        builder.toStream(output);
        try (var renderer = builder.buildPdfRenderer()) {
            renderer.getSharedContext().setTextRenderer(new LogicalTextRenderer());
            renderer.createPDF();
            return output.toByteArray();
        } catch (IOException failure) {
            throw new IllegalStateException("Could not generate student PDF.");
        }
    }

    /** Preserve logical text for copy and search while PDFBox reorders Devanagari glyphs for display. */
    private static final class LogicalTextRenderer extends PdfBoxTextRenderer {
        @Override
        public void drawString(OutputDevice device, String text, float x, float y) {
            drawString(device, text, x, y, null);
        }

        @Override
        public void drawString(OutputDevice device, String text, float x, float y, JustificationInfo info) {
            if (text.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.DEVANAGARI)) {
                super.drawString(device, text, x, y, info);
                return;
            }
            var page = ((PdfBoxOutputDevice) device).getCurrentPage();
            var properties = new COSDictionary();
            properties.setString(COSName.ACTUAL_TEXT, text);
            page.beginMarkedContent(COSName.getPDFName("Span"), properties);
            try {
                super.drawString(device, text, x, y, info);
            } finally {
                page.endMarkedContent();
            }
        }
    }

    /** Decode a bounded sample and omit the original file's metadata from both outputs. */
    static String thumbnail(byte[] bytes) {
        var buffer = new ByteArrayOutputStream();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes));
             var output = new MemoryCacheImageOutputStream(buffer)) {
            var reader = ImageIO.getImageReaders(input).next();
            try {
                reader.setInput(input, true, true);
                int sample = Math.ceilDiv(Math.max(reader.getWidth(0), reader.getHeight(0)), 384);
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(sample, sample, 0, 0);
                ImageIO.write(reader.read(0, params), "png", output);
            } finally {
                reader.dispose();
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Could not render student photo.");
        }
        return Base64.getEncoder().encodeToString(buffer.toByteArray());
    }
}
