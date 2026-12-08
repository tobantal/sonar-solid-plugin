package ru.company.demo;

public abstract class ReportGenerator {

    public abstract String build();

    protected void beforeBuild() {
    }
}
