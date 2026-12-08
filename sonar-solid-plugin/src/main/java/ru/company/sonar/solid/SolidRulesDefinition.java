package ru.company.sonar.solid;

import java.util.List;
import org.sonar.api.issue.impact.SoftwareQuality;
import org.sonar.api.rule.Severity;
import org.sonar.api.server.rule.RulesDefinition;
import org.sonar.plugins.java.api.JavaCheck;
import ru.company.sonar.solid.checks.DipClassHierarchyCheck;
import ru.company.sonar.solid.checks.IspEmptyOverrideCheck;
import ru.company.sonar.solid.checks.LspThrowOnlyCheck;
import ru.company.sonar.solid.checks.OcpValueOutsideConfigCheck;
import ru.company.sonar.solid.checks.SrpStereotypeBindingCheck;

public class SolidRulesDefinition implements RulesDefinition {

    public static final String REPOSITORY_KEY = "solid";
    public static final String REPOSITORY_NAME = "SOLID";

    public static List<Class<? extends JavaCheck>> checkClasses() {
        return List.of(
                IspEmptyOverrideCheck.class,
                LspThrowOnlyCheck.class,
                SrpStereotypeBindingCheck.class,
                OcpValueOutsideConfigCheck.class,
                DipClassHierarchyCheck.class);
    }

    @Override
    public void define(Context context) {
        NewRepository repository = context
                .createRepository(REPOSITORY_KEY, "java")
                .setName(REPOSITORY_NAME);

        NewRule isp = repository.createRule(IspEmptyOverrideCheck.KEY);
        isp.setName("SOLID: пустая реализация метода родителя (ISP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design")
                .setHtmlDescription("""
                        <p>Наследник реализует метод родителя (класса или интерфейса) пустым телом.
                        Это сигнал, что контракт родителя навязывает наследнику метод, который ему не нужен:
                        интерфейс слишком толстый, нарушен принцип разделения интерфейсов (ISP).</p>
                        <p>Лечение: разделить контракт по потребителям (read-only наследник не должен
                        реализовывать write-методы), композиция вместо наследования.</p>
                        <p>Осознанные пустые реализации (Null Object, хуки шаблонного метода) гасятся
                        аннотацией <code>@SuppressWarnings("solid:isp-empty-override")</code>.</p>
                        """);
        isp.setDebtRemediationFunction(isp.debtRemediationFunctions().constantPerIssue("20min"));

        NewRule lsp = repository.createRule(LspThrowOnlyCheck.KEY);
        lsp.setName("SOLID: метод наследника только бросает исключение (LSP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design")
                .setHtmlDescription("""
                        <p>Метод наследника, переопределяющий метод родителя, ничего не делает,
                        а только бросает исключение (любое, не только <code>UnsupportedOperationException</code>).
                        Контракт базового типа нарушен: клиент, работающий с базовым типом, получит
                        отказ там, где ожидал выполнение, - нарушен принцип подстановки Лисков (LSP).</p>
                        <p>Лечение: разделить контракт (ISP) или исключить невозможную операцию
                        из иерархии; композиция вместо наследования.</p>
                        """);
        lsp.setDebtRemediationFunction(lsp.debtRemediationFunctions().constantPerIssue("30min"));

        NewRule srp = repository.createRule(SrpStereotypeBindingCheck.KEY);
        srp.setName("SOLID: аннотация-стереотип - регистрация вне composition root (SRP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design", "spring")
                .setHtmlDescription("""
                        <p>Аннотация <code>@Service</code>/<code>@Component</code>/<code>@Repository</code>
                        на классе совмещает две ответственности: бизнес-логику и собственную регистрацию
                        в контейнере. Скрытый binding вне composition root, нарушен принцип единственной
                        ответственности (SRP).</p>
                        <p>Лечение: сборка графа только в composition root -
                        <code>@Configuration</code> + <code>@Bean</code> по имени интерфейса.</p>
                        <p>Компромисс: тонкий слой адаптеров Spring (контроллеры, листенеры) осознанно
                        вне правила; подавление -
                        <code>@SuppressWarnings("solid:srp-stereotype-binding")</code>.</p>
                        """);
        srp.setDebtRemediationFunction(srp.debtRemediationFunctions().constantPerIssue("30min"));

        NewRule ocp = repository.createRule(OcpValueOutsideConfigCheck.KEY);
        ocp.setName("SOLID: @Value или @ConfigurationProperties вне @Configuration (OCP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design", "spring")
                .setHtmlDescription("""
                        <p><code>@Value</code> или <code>@ConfigurationProperties</code> в классе без
                        <code>@Configuration</code> вшивает механизм конфигурации в бизнес-логику:
                        каждое изменение доставки настройки - правка бизнес-классов, нарушен принцип
                        открытости-закрытости (OCP).</p>
                        <p>Лечение: properties -> <code>@Value</code> только в <code>@Configuration</code> ->
                        интерфейс <code>Settings</code> + <code>SettingsImpl</code> -> сервис через
                        конструктор (кейс 4.2 методического пособия).</p>
                        <p>Подавление - <code>@SuppressWarnings("solid:ocp-value-outside-config")</code>.</p>
                        """);
        ocp.setDebtRemediationFunction(ocp.debtRemediationFunctions().constantPerIssue("30min"));

        NewRule dip = repository.createRule(DipClassHierarchyCheck.KEY);
        dip.setName("SOLID: наследование от класса проекта вместо чистого интерфейса (DIP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design")
                .setHtmlDescription("""
                        <p>Класс наследует класс из пакетов проекта - зависимость от реализации,
                        нарушен принцип инверсии зависимостей (DIP). Такие иерархии
                        (интерфейс -> абстрактный класс -> наследники) порождают LSP/ISP-нарушения:
                        read-only наследникам навязываются write-методы.</p>
                        <p>Лечение: верхушка иерархии - чистый интерфейс (только объявления абстрактных
                        методов), реализация - <code>Impl</code>, сборка - в composition root;
                        композиция вместо наследования.</p>
                        <p>Родители из JDK и библиотек (<code>extends RuntimeException</code> и т.п.)
                        правилом не флагаются. Подавление -
                        <code>@SuppressWarnings("solid:dip-class-hierarchy")</code>.</p>
                        """);
        dip.setDebtRemediationFunction(dip.debtRemediationFunctions().constantPerIssue("30min"));
        dip.createParam("ownPackagePrefix")
                .setDescription("Префикс пакетов проекта: extends класса из этих пакетов - нарушение DIP")
                .setDefaultValue("ru.company");

        repository.done();
    }
}
