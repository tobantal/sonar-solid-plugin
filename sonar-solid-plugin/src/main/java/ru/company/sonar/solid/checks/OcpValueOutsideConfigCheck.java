package ru.company.sonar.solid.checks;

import java.util.Collections;
import java.util.List;
import org.sonar.check.Rule;
import org.sonar.plugins.java.api.IssuableSubscriptionVisitor;
import org.sonar.plugins.java.api.tree.AnnotationTree;
import org.sonar.plugins.java.api.tree.ClassTree;
import org.sonar.plugins.java.api.tree.MethodTree;
import org.sonar.plugins.java.api.tree.Tree;
import org.sonar.plugins.java.api.tree.VariableTree;

@Rule(key = OcpValueOutsideConfigCheck.KEY)
public class OcpValueOutsideConfigCheck extends IssuableSubscriptionVisitor {

    public static final String KEY = "ocp-value-outside-config";

    private static final String VALUE_ANNOTATION =
            "org.springframework.beans.factory.annotation.Value";
    private static final String CONFIGURATION_ANNOTATION =
            "org.springframework.context.annotation.Configuration";
    private static final String CONFIGURATION_PROPERTIES_ANNOTATION =
            "org.springframework.boot.context.properties.ConfigurationProperties";

    @Override
    public List<Tree.Kind> nodesToVisit() {
        return Collections.singletonList(Tree.Kind.CLASS);
    }

    @Override
    public void visitNode(Tree tree) {
        ClassTree clazz = (ClassTree) tree;
        if (isConfiguration(clazz)) {
            return;
        }
        if (hasAnnotation(clazz.modifiers().annotations(), CONFIGURATION_PROPERTIES_ANNOTATION)) {
            reportIssue(
                    clazz.simpleName(),
                    String.format(
                            "Нарушение OCP: @ConfigurationProperties на классе \"%s\" без @Configuration. "
                                    + "Настройки - через @Configuration + интерфейс Settings (кейс 4.2 пособия).",
                            clazz.simpleName().name()));
        }
        for (Tree member : clazz.members()) {
            if (member instanceof MethodTree method) {
                checkMember(method.simpleName(), method.modifiers().annotations());
                for (VariableTree parameter : method.parameters()) {
                    checkMember(parameter.simpleName(), parameter.modifiers().annotations());
                }
            } else if (member instanceof VariableTree variable) {
                checkMember(variable.simpleName(), variable.modifiers().annotations());
            }
        }
    }

    private void checkMember(Tree name, List<AnnotationTree> annotations) {
        if (hasAnnotation(annotations, VALUE_ANNOTATION)) {
            reportIssue(
                    name,
                    "Нарушение OCP: @Value вне @Configuration - механизм конфигурации вшит в класс, "
                            + "каждое изменение настройки - правка бизнес-классов. Вынесите через "
                            + "@Configuration + интерфейс Settings (кейс 4.2 пособия).");
        }
    }

    private static boolean isConfiguration(ClassTree clazz) {
        return hasAnnotation(clazz.modifiers().annotations(), CONFIGURATION_ANNOTATION);
    }

    private static boolean hasAnnotation(List<AnnotationTree> annotations, String annotationFqn) {
        for (AnnotationTree annotation : annotations) {
            if (annotationFqn.equals(annotation.annotationType().symbolType().fullyQualifiedName())) {
                return true;
            }
        }
        return false;
    }
}
