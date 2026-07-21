package dev.glassbox.domain;

public enum IncidentStatus {
    OPEN("open"),
    CLOSED("closed");

    private final String value;

    IncidentStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
