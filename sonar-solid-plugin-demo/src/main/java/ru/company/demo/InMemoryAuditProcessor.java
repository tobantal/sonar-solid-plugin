package ru.company.demo;

/** Реализация с осознанно пустым export(): 1 срабатывание ISP (пустое тело переопределяющего метода). */
public class InMemoryAuditProcessor implements AuditProcessor {

    @Override
    public void process(String event) {
        System.out.println("processed " + event);
    }

    @Override
    public void export() {
    }
}
