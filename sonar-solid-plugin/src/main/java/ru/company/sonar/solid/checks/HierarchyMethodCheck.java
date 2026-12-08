package ru.company.sonar.solid.checks;

import java.util.Collections;
import java.util.List;
import org.sonar.plugins.java.api.IssuableSubscriptionVisitor;
import org.sonar.plugins.java.api.semantic.Symbol;
import org.sonar.plugins.java.api.tree.BlockTree;
import org.sonar.plugins.java.api.tree.MethodTree;
import org.sonar.plugins.java.api.tree.ReturnStatementTree;
import org.sonar.plugins.java.api.tree.StatementTree;
import org.sonar.plugins.java.api.tree.ThrowStatementTree;
import org.sonar.plugins.java.api.tree.Tree;

public abstract class HierarchyMethodCheck extends IssuableSubscriptionVisitor {

    @Override
    public List<Tree.Kind> nodesToVisit() {
        return Collections.singletonList(Tree.Kind.METHOD);
    }

    @Override
    public void visitNode(Tree tree) {
        MethodTree method = (MethodTree) tree;
        BlockTree body = method.block();
        if (body == null) {
            return;
        }
        List<Symbol.MethodSymbol> overridden = method.symbol().overriddenSymbols();
        if (overridden.isEmpty()) {
            return;
        }
        reportIfViolated(method, body, overridden.get(0));
    }

    protected abstract void reportIfViolated(
            MethodTree method,
            BlockTree body,
            Symbol.MethodSymbol overridden);

    protected static boolean isDegenerateEmpty(BlockTree body) {
        List<StatementTree> statements = body.body();
        if (statements.isEmpty()) {
            return true;
        }
        return statements.size() == 1
                && statements.get(0) instanceof ReturnStatementTree
                && ((ReturnStatementTree) statements.get(0)).expression() == null;
    }

    protected static boolean isThrowOnly(BlockTree body) {
        List<StatementTree> statements = body.body();
        return statements.size() == 1 && statements.get(0) instanceof ThrowStatementTree;
    }
}
