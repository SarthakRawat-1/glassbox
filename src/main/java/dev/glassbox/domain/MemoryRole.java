package dev.glassbox.domain;

public enum MemoryRole {
    USER("user"),
    AGENT("agent");

    private final String value;

    MemoryRole(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
