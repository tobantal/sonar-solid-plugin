package ru.company.demo;

public class InMemoryAuditProcessor implements AuditProcessor {

    @Override
    public void process(String event) {
        System.out.println("processed " + event);
    }

    @Override
    public void export() {
    }
}
