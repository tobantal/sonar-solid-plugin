package ru.company.sonar.solid.checks;

import org.sonar.check.Rule;
import org.sonar.plugins.java.api.semantic.Symbol;
import org.sonar.plugins.java.api.tree.BlockTree;
import org.sonar.plugins.java.api.tree.MethodTree;

@Rule(key = LspThrowOnlyCheck.KEY)
public class LspThrowOnlyCheck extends HierarchyMethodCheck {

    public static final String KEY = "lsp-throw-only";

    @Override
    protected void reportIfViolated(MethodTree method, BlockTree body, Symbol.MethodSymbol overridden) {
        if (isThrowOnly(body)) {
            reportIssue(
                    method.simpleName(),
                    String.format(
                            "Нарушение LSP: метод \"%s\" не выполняет контракт родителя, а только бросает исключение "
                                    + "(переопределение \"%s\" из \"%s\"). Клиент базового типа получит отказ "
                                    + "в ожидаемой операции. Разделите контракт или уберите операцию из иерархии.",
                            method.simpleName().name(),
                            overridden.name(),
                            overridden.owner().name()));
        }
    }
}
