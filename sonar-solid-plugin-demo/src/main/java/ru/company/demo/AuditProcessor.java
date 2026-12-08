package ru.company.demo;

public interface AuditProcessor {

    void process(String event);

    void export();
}
