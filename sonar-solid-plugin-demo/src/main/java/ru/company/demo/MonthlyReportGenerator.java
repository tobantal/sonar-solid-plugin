package ru.company.demo;

public class MonthlyReportGenerator extends ReportGenerator {

    @Override
    public String build() {
        return "monthly";
    }

    @Override
    @SuppressWarnings("solid:isp-empty-override")
    protected void beforeBuild() {
    }
}
