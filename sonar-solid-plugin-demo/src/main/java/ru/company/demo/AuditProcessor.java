package ru.company.demo;

/** Контрольная верхушка иерархии: чистый интерфейс, DIP не срабатывает. */
public interface AuditProcessor {

    void process(String event);

    void export();
}
