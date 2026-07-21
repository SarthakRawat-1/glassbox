package dev.glassbox.service;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.AuditExportResponse;
import dev.glassbox.api.dto.MemoryScoreTraceResponse;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

@Service
public class AuditPdfService {

    private static final float MARGIN = 44;
    private static final float PAGE_WIDTH = PDRectangle.LETTER.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.LETTER.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2);
    private static final Color INK = new Color(31, 41, 55);
    private static final Color MUTED = new Color(107, 114, 128);
    private static final Color BORDER = new Color(209, 213, 219);
    private static final Color HEADER = new Color(17, 24, 39);
    private static final Color ACCENT = new Color(245, 158, 11);
    private static final Color SUCCESS = new Color(22, 163, 74);
    private static final Color PANEL = new Color(249, 250, 251);

    public byte[] render(AuditExportResponse export) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Writer writer = new Writer(document);
            writer.cover(export);
            for (AgentDecisionResponse decision : export.decisions()) {
                writer.decision(decision);
            }
            writer.close();
            writer.addPageNumbers();
            document.save(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to render audit PDF", ex);
        }
    }

    private static final class Writer {
        private final PDDocument document;
        private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private PDPage page;
        private PDPageContentStream stream;
        private float y;

        private Writer(PDDocument document) throws IOException {
            this.document = document;
            addPage();
        }

        private void cover(AuditExportResponse export) throws IOException {
            stream.setNonStrokingColor(HEADER);
            stream.addRect(0, PAGE_HEIGHT - 116, PAGE_WIDTH, 116);
            stream.fill();
            text("Glassbox Audit Export", MARGIN, PAGE_HEIGHT - 54, 24, bold, Color.WHITE);
            text(export.reportType(), MARGIN, PAGE_HEIGHT - 80, 11, regular, new Color(209, 213, 219));
            statusPill(export.integrity().valid() ? "VALID HASH CHAIN" : "HASH CHAIN FAILED", PAGE_WIDTH - MARGIN - 132, PAGE_HEIGHT - 70,
                    export.integrity().valid() ? SUCCESS : new Color(220, 38, 38));
            y = PAGE_HEIGHT - 148;
            metricCards(new String[][]{
                    {"Incident", export.incidentId().toString()},
                    {"Exported", export.exportedAt().toLocalDateTime().toString()},
                    {"Decisions", Integer.toString(export.decisions().size())}
            });
            section("Executive Summary");
            paragraph(export.complianceScope(), MARGIN, CONTENT_WIDTH, 9, regular, INK, 13);
            y -= 10;
            keyValueGrid(new String[][]{
                    {"Algorithm", export.integrity().hashAlgorithm()},
                    {"Verified rows", export.integrity().decisionCount() + " decisions"},
                    {"Chain head", export.integrity().chainHead()}
            });
            section("Integrity Verification");
            integrityTable(export);
            section("Decision Trail");
        }

        private void decision(AgentDecisionResponse decision) throws IOException {
            ensureSpace(250);
            stream.setNonStrokingColor(PANEL);
            stream.addRect(MARGIN, y - 24, CONTENT_WIDTH, 30);
            stream.fill();
            stream.setNonStrokingColor(ACCENT);
            stream.addRect(MARGIN, y - 24, 4, 30);
            stream.fill();
            text("Decision " + shortHash(decision.decisionId().toString()), MARGIN + 12, y - 8, 12, bold, INK);
            text(decision.decision().actionType() + " / " + decision.decision().severityAssessment()
                    + " / " + Math.round(decision.decision().confidence() * 100) + "% confidence",
                    MARGIN + 12, y - 21, 8, regular, MUTED);
            statusPill(decision.integrity().valid() ? "valid" : "failed", MARGIN + CONTENT_WIDTH - 56, y - 15,
                    decision.integrity().valid() ? SUCCESS : new Color(220, 38, 38));
            y -= 44;

            keyValueGrid(new String[][]{
                    {"Actor", decision.actorId() + " (" + decision.actorType() + ")"},
                    {"Request", decision.requestId() == null ? "not provided" : decision.requestId()},
                    {"Memory ids", Integer.toString(decision.memoryIdsUsed().size())}
            });

            smallHeading("Recommended action");
            paragraph(decision.actionTaken(), MARGIN, CONTENT_WIDTH, 9, regular, INK, 13);
            y -= 8;

            smallHeading("Decision summary");
            paragraph(decision.decision().summary(), MARGIN, CONTENT_WIDTH, 9, regular, INK, 13);
            y -= 8;

            if (!decision.decision().evidence().isEmpty()) {
                smallHeading("Evidence used");
                for (var evidence : decision.decision().evidence()) {
                    String title = evidence.title() == null || evidence.title().isBlank() ? evidence.source() : evidence.title();
                    bullet(shortHash(evidence.memoryId().toString()) + " [" + evidence.source() + "] " + title
                            + " - " + evidence.whyRelevant());
                }
                y -= 6;
            }
            if (!decision.decision().nextChecks().isEmpty()) {
                smallHeading("Next checks");
                decision.decision().nextChecks().forEach(check -> {
                    try {
                        bullet(check);
                    } catch (IOException ex) {
                        throw new PdfWriteException(ex);
                    }
                });
                y -= 6;
            }
            if (!decision.decision().risks().isEmpty()) {
                smallHeading("Risks");
                decision.decision().risks().forEach(risk -> {
                    try {
                        bullet(risk);
                    } catch (IOException ex) {
                        throw new PdfWriteException(ex);
                    }
                });
                y -= 6;
            }

            keyValueGrid(new String[][]{
                    {"Previous hash", shortHash(decision.integrity().previousHash())},
                    {"Decision hash", shortHash(decision.integrity().decisionHash())},
                    {"Integrity", decision.integrity().valid() ? "valid" : "failed"}
            });

            if (!decision.retrievalTrace().isEmpty()) {
                smallHeading("Retrieval score trace");
                scoreTable(decision.retrievalTrace());
            }
            y -= 16;
        }

        private void scoreTable(List<MemoryScoreTraceResponse> traces) throws IOException {
            ensureSpace(40);
            String[] headers = {"Memory", "Vector", "Text", "Fuzzy", "Boosts", "Final"};
            float[] widths = {96, 58, 58, 58, 86, 58};
            tableRow(headers, widths, true);
            for (MemoryScoreTraceResponse trace : traces.stream().limit(8).toList()) {
                String boosts = "%.2f".formatted(trace.sourceBoost() + trace.recencyBoost() + trace.importanceBoost());
                tableRow(new String[]{
                        trace.memoryId().toString().substring(0, 8),
                        "%.2f".formatted(trace.vectorScore()),
                        "%.2f".formatted(trace.textScore()),
                        "%.2f".formatted(trace.trigramScore()),
                        boosts,
                        "%.2f".formatted(trace.finalScore())
                }, widths, false);
            }
        }

        private void tableRow(String[] values, float[] widths, boolean header) throws IOException {
            ensureSpace(22);
            float x = MARGIN;
            stream.setNonStrokingColor(header ? HEADER : Color.WHITE);
            stream.addRect(MARGIN, y - 15, CONTENT_WIDTH, 18);
            stream.fill();
            stream.setStrokingColor(BORDER);
            stream.addRect(MARGIN, y - 15, CONTENT_WIDTH, 18);
            stream.stroke();
            for (int i = 0; i < values.length; i++) {
                text(values[i], x + 5, y - 9, 8, header ? bold : regular, header ? Color.WHITE : INK);
                x += widths[i];
            }
            y -= 18;
        }

        private void metricCards(String[][] cards) throws IOException {
            ensureSpace(58);
            float gap = 10;
            float width = (CONTENT_WIDTH - gap * (cards.length - 1)) / cards.length;
            float x = MARGIN;
            for (String[] card : cards) {
                stream.setNonStrokingColor(PANEL);
                stream.addRect(x, y - 42, width, 48);
                stream.fill();
                stream.setStrokingColor(BORDER);
                stream.addRect(x, y - 42, width, 48);
                stream.stroke();
                text(card[0], x + 10, y - 7, 7, bold, MUTED);
                float cardTextY = y - 22;
                for (String line : wrap(card[1], Math.max(18, (int) ((width - 20) / (8 * 0.48f)))).stream().limit(2).toList()) {
                    text(line, x + 10, cardTextY, 8, regular, INK);
                    cardTextY -= 10;
                }
                x += width + gap;
            }
            y -= 62;
        }

        private void keyValueGrid(String[][] rows) throws IOException {
            ensureSpace(24 + rows.length * 18);
            for (String[] row : rows) {
                text(row[0], MARGIN, y, 8, bold, MUTED);
                paragraph(row[1], MARGIN + 92, CONTENT_WIDTH - 92, 8, regular, INK, 11, 2);
                y -= 4;
            }
            y -= 8;
        }

        private void integrityTable(AuditExportResponse export) throws IOException {
            String[] headers = {"#", "Decision", "Previous", "Hash", "Status"};
            float[] widths = {32, 174, 116, 116, 74};
            tableRow(headers, widths, true);
            for (var row : export.integrity().decisions()) {
                tableRow(new String[]{
                        Integer.toString(row.chainPosition()),
                        shortHash(row.decisionId().toString()),
                        shortHash(row.previousHash()),
                        shortHash(row.decisionHash()),
                        row.valid() ? "valid" : "failed"
                }, widths, false);
            }
            y -= 12;
        }

        private void section(String title) throws IOException {
            ensureSpace(44);
            y -= 8;
            text(title, MARGIN, y, 14, bold, INK);
            y -= 18;
            stream.setStrokingColor(BORDER);
            stream.moveTo(MARGIN, y);
            stream.lineTo(MARGIN + CONTENT_WIDTH, y);
            stream.stroke();
            y -= 18;
        }

        private void smallHeading(String title) throws IOException {
            ensureSpace(28);
            text(title, MARGIN, y, 10, bold, INK);
            y -= 16;
        }

        private void bullet(String value) throws IOException {
            ensureSpace(24);
            text("-", MARGIN, y, 9, bold, ACCENT);
            paragraph(value, MARGIN + 14, CONTENT_WIDTH - 14, 8.5f, regular, INK, 12);
            y -= 2;
        }

        private void paragraph(String value, float x, float width, float size, PDType1Font font, Color color, float leading) throws IOException {
            paragraph(value, x, width, size, font, color, leading, Integer.MAX_VALUE);
        }

        private void paragraph(String value, float x, float width, float size, PDType1Font font, Color color, float leading, int maxLines) throws IOException {
            int maxChars = Math.max(18, (int) (width / (size * 0.48f)));
            int written = 0;
            List<String> lines = wrap(value == null ? "" : value, maxChars);
            for (String line : lines) {
                if (written >= maxLines) {
                    break;
                }
                ensureSpace(leading + 8);
                text(line, x, y, size, font, color);
                y -= leading;
                written++;
            }
        }

        private void text(String value, float x, float yPosition, float size, PDType1Font font, Color color) throws IOException {
            stream.beginText();
            stream.setNonStrokingColor(color);
            stream.setFont(font, size);
            stream.newLineAtOffset(x, yPosition);
            stream.showText(sanitize(value));
            stream.endText();
        }

        private void statusPill(String value, float x, float yPosition, Color color) throws IOException {
            stream.setNonStrokingColor(color);
            stream.addRect(x, yPosition - 9, 112, 18);
            stream.fill();
            text(value, x + 8, yPosition - 2, 7, bold, Color.WHITE);
        }

        private void ensureSpace(float required) throws IOException {
            if (y - required < MARGIN) {
                addPage();
            }
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        private void addPage() throws IOException {
            close();
            page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
        }

        private void addPageNumbers() throws IOException {
            int pageCount = document.getNumberOfPages();
            for (int i = 0; i < pageCount; i++) {
                try (PDPageContentStream footer = new PDPageContentStream(document, document.getPage(i), PDPageContentStream.AppendMode.APPEND, true)) {
                    footer.beginText();
                    footer.setNonStrokingColor(MUTED);
                    footer.setFont(regular, 8);
                    footer.newLineAtOffset(PAGE_WIDTH - MARGIN - 70, 24);
                    footer.showText("Page " + (i + 1) + " of " + pageCount);
                    footer.endText();
                }
            }
        }

        private static List<String> wrap(String text, int maxChars) {
            java.util.ArrayList<String> lines = new java.util.ArrayList<>();
            StringBuilder current = new StringBuilder();
            for (String word : normalize(text).split("\\s+")) {
                if (current.length() + word.length() + 1 > maxChars) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    if (!current.isEmpty()) {
                        current.append(' ');
                    }
                    current.append(word);
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines.isEmpty() ? List.of("") : lines;
        }

        private static String sanitize(String value) {
            return normalize(value).replaceAll("[^\\x09\\x0A\\x0D\\x20-\\x7E]", "");
        }

        private static String normalize(String value) {
            return value == null ? "" : value
                    .replace('\u2010', '-')
                    .replace('\u2011', '-')
                    .replace('\u2012', '-')
                    .replace('\u2013', '-')
                    .replace('\u2014', '-')
                    .replace('\u2018', '\'')
                    .replace('\u2019', '\'')
                    .replace('\u201C', '"')
                    .replace('\u201D', '"')
                    .replace('\u202F', ' ')
                    .replace('\u00A0', ' ');
        }

        private static String shortHash(String value) {
            if (value == null || value.isBlank()) {
                return "missing";
            }
            return value.length() <= 16 ? value : value.substring(0, 16);
        }
    }

    private static final class PdfWriteException extends RuntimeException {
        private PdfWriteException(IOException cause) {
            super(cause);
        }
    }
}
