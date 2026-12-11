package ru.company.demo;

/** Наследник шаблонного метода: DIP (extends класса); пустой хук beforeBuild подавлен через @SuppressWarnings - контроль подавления. */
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
