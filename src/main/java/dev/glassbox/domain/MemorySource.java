package dev.glassbox.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MemorySource {
    PAST_INCIDENT("past_incident"),
    RUNBOOK("runbook"),
    POSTMORTEM("postmortem"),
    GITHUB_ISSUE("github_issue"),
    GITHUB_RUNBOOK("github_runbook"),
    STATUSPAGE_INCIDENT("statuspage_incident"),
    SLACK_EXPORT("slack_export");

    private final String value;

    MemorySource(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    @JsonValue
    public String jsonValue() {
        return value;
    }

    @JsonCreator
    public static MemorySource fromValue(String value) {
        for (MemorySource source : values()) {
            if (source.value.equalsIgnoreCase(value) || source.name().equalsIgnoreCase(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("Unsupported memory source: " + value);
    }
}
