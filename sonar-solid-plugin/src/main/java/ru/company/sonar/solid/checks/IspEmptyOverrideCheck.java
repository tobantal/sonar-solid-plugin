package ru.company.sonar.solid.checks;

import org.sonar.check.Rule;
import org.sonar.plugins.java.api.semantic.Symbol;
import org.sonar.plugins.java.api.tree.BlockTree;
import org.sonar.plugins.java.api.tree.MethodTree;

@Rule(key = IspEmptyOverrideCheck.KEY)
public class IspEmptyOverrideCheck extends HierarchyMethodCheck {

    public static final String KEY = "isp-empty-override";

    @Override
    protected void reportIfViolated(MethodTree method, BlockTree body, Symbol.MethodSymbol overridden) {
        if (isDegenerateEmpty(body)) {
            reportIssue(
                    method.simpleName(),
                    String.format(
                            "Нарушение ISP: пустая реализация метода \"%s\" (переопределение \"%s\" из \"%s\") - "
                                    + "контракт навязывает наследнику метод, который ему не нужен. Разделите контракт "
                                    + "по потребителям.",
                            method.simpleName().name(),
                            overridden.name(),
                            overridden.owner().name()));
        }
    }
}
