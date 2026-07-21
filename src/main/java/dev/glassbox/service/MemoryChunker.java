package dev.glassbox.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MemoryChunker {

    private static final int TARGET_CHARS = 1200;
    private static final int MAX_CHARS = 1800;
    private static final int MIN_CHARS = 180;

    public List<String> chunk(String content) {
        String normalized = normalize(content);
        if (normalized.length() <= MAX_CHARS) {
            return List.of(normalized);
        }
        List<String> sections = splitSections(normalized);
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String section : sections) {
            if (section.length() > MAX_CHARS) {
                flush(current, chunks);
                chunks.addAll(splitLongSection(section));
            } else if (current.length() + section.length() + 2 > TARGET_CHARS) {
                flush(current, chunks);
                current.append(section);
            } else {
                if (!current.isEmpty()) {
                    current.append("\n\n");
                }
                current.append(section);
            }
        }
        flush(current, chunks);
        return chunks.stream().filter(chunk -> chunk.length() >= MIN_CHARS || chunks.size() == 1).toList();
    }

    private static String normalize(String content) {
        return content == null ? "" : content.replace("\r\n", "\n").replaceAll("[ \\t]+", " ").trim();
    }

    private static List<String> splitSections(String content) {
        String[] rawSections = content.split("\\n\\s*\\n|(?m)(?=^#{1,3}\\s+)|(?m)(?=^[A-Z][A-Za-z ]{2,40}:\\s*$)");
        List<String> sections = new ArrayList<>();
        for (String section : rawSections) {
            String trimmed = section.trim();
            if (!trimmed.isBlank()) {
                sections.add(trimmed);
            }
        }
        return sections;
    }

    private static List<String> splitLongSection(String section) {
        List<String> chunks = new ArrayList<>();
        String[] sentences = section.split("(?<=[.!?])\\s+|\\n(?=-|\\*)");
        StringBuilder current = new StringBuilder();
        for (String sentence : sentences) {
            if (current.length() + sentence.length() + 1 > TARGET_CHARS) {
                flush(current, chunks);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(sentence.trim());
        }
        flush(current, chunks);
        return chunks;
    }

    private static void flush(StringBuilder current, List<String> chunks) {
        if (!current.isEmpty()) {
            chunks.add(current.toString().trim());
            current.setLength(0);
        }
    }
}
