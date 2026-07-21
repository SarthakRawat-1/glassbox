package dev.glassbox.domain;

public record AuditActor(String id, String type, String requestId) {

    public static AuditActor system() {
        return new AuditActor("system", "system", null);
    }
}
