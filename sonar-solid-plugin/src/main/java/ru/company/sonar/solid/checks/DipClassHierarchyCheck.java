package ru.company.sonar.solid.checks;

import java.util.Collections;
import java.util.List;
import org.sonar.check.Rule;
import org.sonar.check.RuleProperty;
import org.sonar.plugins.java.api.IssuableSubscriptionVisitor;
import org.sonar.plugins.java.api.semantic.Type;
import org.sonar.plugins.java.api.tree.ClassTree;
import org.sonar.plugins.java.api.tree.Tree;

@Rule(key = DipClassHierarchyCheck.KEY)
public class DipClassHierarchyCheck extends IssuableSubscriptionVisitor {

    public static final String KEY = "dip-class-hierarchy";

    private static final String JAVA_LANG_OBJECT = "java.lang.Object";

    @RuleProperty(
            key = "ownPackagePrefix",
            description = "Префикс пакетов проекта: extends класса из этих пакетов - нарушение DIP",
            defaultValue = "ru.company")
    public String ownPackagePrefix = "ru.company";

    @Override
    public List<Tree.Kind> nodesToVisit() {
        return Collections.singletonList(Tree.Kind.CLASS);
    }

    @Override
    public void visitNode(Tree tree) {
        ClassTree clazz = (ClassTree) tree;
        Type superClass = clazz.symbol().superClass();
        if (superClass == null || superClass.isUnknown() || !superClass.isClass()) {
            return;
        }
        String superClassFqn = superClass.fullyQualifiedName();
        if (JAVA_LANG_OBJECT.equals(superClassFqn) || !superClassFqn.startsWith(ownPackagePrefix)) {
            return;
        }
        reportIssue(
                clazz.simpleName(),
                String.format(
                        "Нарушение DIP: класс \"%s\" наследует \"%s\" - зависимость от реализации. "
                                + "Верхушка иерархии - чистый интерфейс; используйте интерфейс + Impl "
                                + "и композицию вместо наследования.",
                        clazz.simpleName().name(),
                        superClass.name()));
    }
}
