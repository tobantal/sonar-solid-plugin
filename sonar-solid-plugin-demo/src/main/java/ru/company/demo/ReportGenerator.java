package ru.company.demo;

/** Абстрактный генератор отчётов с пустым хуком beforeBuild (шаблонный метод). Верхушка - класс: наследники получают DIP. */
public abstract class ReportGenerator {

    public abstract String build();

    protected void beforeBuild() {
    }
}
