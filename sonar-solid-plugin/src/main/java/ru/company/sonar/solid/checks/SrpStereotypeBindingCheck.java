package ru.company.sonar.solid.checks;

import java.util.Collections;
import java.util.List;
import org.sonar.check.Rule;
import org.sonar.plugins.java.api.IssuableSubscriptionVisitor;
import org.sonar.plugins.java.api.tree.AnnotationTree;
import org.sonar.plugins.java.api.tree.ClassTree;
import org.sonar.plugins.java.api.tree.Tree;

@Rule(key = SrpStereotypeBindingCheck.KEY)
public class SrpStereotypeBindingCheck extends IssuableSubscriptionVisitor {

    public static final String KEY = "srp-stereotype-binding";

    private static final List<String> STEREOTYPES = List.of(
            "org.springframework.stereotype.Service",
            "org.springframework.stereotype.Component",
            "org.springframework.stereotype.Repository");

    @Override
    public List<Tree.Kind> nodesToVisit() {
        return Collections.singletonList(Tree.Kind.CLASS);
    }

    @Override
    public void visitNode(Tree tree) {
        ClassTree clazz = (ClassTree) tree;
        for (AnnotationTree annotation : clazz.modifiers().annotations()) {
            if (STEREOTYPES.contains(annotation.annotationType().symbolType().fullyQualifiedName())) {
                reportIssue(
                        clazz.simpleName(),
                        String.format(
                                "Нарушение SRP: класс \"%s\" совмещает бизнес-логику и собственную регистрацию "
                                        + "в контейнере (аннотация @%s). Сборка графа - в composition root: "
                                        + "@Configuration + @Bean по имени интерфейса.",
                                clazz.simpleName().name(),
                                annotation.annotationType().symbolType().name()));
                return;
            }
        }
    }
}
