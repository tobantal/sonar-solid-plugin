# Плагин SonarQube для автоматического выявления нарушений SOLID

> Предложение для команды архитекторов, сопровождающей SonarQube.
> Прототип собран и проверен сквозным прогоном: SonarQube 10.7.0.96327
> (Community, docker), sonar-java 8.2.0.36672 (штатный анализатор сборки
> SonarQube 10), скан демо - штатным `mvn sonar:sonar`
> (sonar-maven-plugin 5.1). Код: `sonar-solid-plugin/`,
> демо-проект: `sonar-solid-plugin-demo/` (обе папки - в корне репозитория).

## 1. Контекст

В статье для Хабра («SOLID при framework-driven design») автоматическая
проверка чистоты кода показана на ArchUnit - правила читают байткод
и падают в CI на запрещённые импорты и статические вызовы окружения.
LSP и ISP в статью сознательно не вошли: правила для них на ArchUnit
написать можно, но для компании естественнее SonarQube - он уже стоит
в процессе, его видят все команды, и метрики накапливаются на проектах,
а не живут в тестах отдельных репозиториев.

Плагин реализует пять custom rules для штатного java-анализатора -
по одному на каждый принцип SOLID. Начинали с самой простой
проверяемой пары, LSP и ISP (раздел 2), затем по той же схеме
добавлены SRP, OCP и DIP (раздел 8). Все пять правил проверены
сквозным прогоном (раздел 5); дальше - правила импорт-анализа
из статьи в тот же плагин.

## 2. Алгоритм

Речь про Java, где иерархия классов восстанавливается статически
(аналог рефлексии по исходникам и байткоду; сам плагин работает
с исходниками через семантическую модель SonarJava).

Для каждого метода класса, который переопределяет или реализует
метод родителя (класса или интерфейса):

1. **Тело пустое** (нет операторов; `return;` без значения - то же
   самое) -> **нарушение ISP**: контракт навязывает наследнику метод,
   который ему не нужен. Классический признак толстого интерфейса:
   read-only сервис вынужден «реализовывать» write-методы пустышками.
2. **Тело состоит из единственного оператора `throw`** (исключение
   любое, не только `UnsupportedOperationException`) -> **нарушение
   LSP**: наследник не выполняет контракт базового типа. Клиент,
   работающий с базовым типом, получит отказ в ожидаемой операции.

Один обход - два принципа, O(число методов), без эвристик и порогов.

```java
abstract class BaseCrudService<ID, T> {
    public abstract T read(ID id);
    public abstract List<T> readAll();
    public abstract void save(T entity);
    public abstract void update(T entity);
    public abstract void delete(ID id);
}

// ISP: read-only сервис, write-методы навязаны - 3 пустых тела
class ScengineCrudServiceImpl extends BaseCrudService<Long, String> {
    public String read(Long id) { return "scengine-" + id; }
    public List<String> readAll() { return List.of(); }
    public void save(String entity) { }            // <- ISP
    public void update(String entity) { }          // <- ISP
    public void delete(Long id) { }                // <- ISP
}

// LSP: контракт родителя подменён отказом - 2 тела-throw
class OperationCrudServiceImpl extends BaseCrudService<Long, String> {
    public String read(Long id) { return "operation-" + id; }
    public List<String> readAll() { return List.of(); }
    public void save(String entity) { }
    public void update(String entity) { throw new IllegalStateException("read-only"); }  // <- LSP
    public void delete(Long id) { throw new UnsupportedOperationException("read-only"); } // <- LSP
}
```

Пример воспроизводит реальную иерархию CRUD-сервисов из внутреннего
разбора SOLID (read-only сервисы выбрасывали исключения из write-методов
базового класса); там эти же места были найдены вручную - здесь
они ловятся автоматически.

### Границы алгоритма (сознательные)

- **Скрытый LSP не ловим** (наследник «работает», но возвращает неверный
  результат без исключений) - это отдельная тема, требующая анализа
  инвариантов, а не синтаксиса. Не путать: громкий LSP (throw) мы ловим.
- Пустым телом бывает только `void`-метод (компилятор требует `return`),
  поэтому для методов с возвращаемым значением вырожденные реализации
  (`return null;`, `return 0;`, `return List.of();`) в v1 не размечаются -
  кандидат в v2, там нужны аккуратные исключения для легитимных дефолтов.
- SRP, OCP, DIP - правила другой природы (файлы и импорты, модель
  методического пособия, раздел 7), в этот плагин не входят.

### Ложные срабатывания и подавление

Осознанные пустые реализации существуют (Null Object, хуки шаблонного
метода). Пути гашения:

- аннотация `@SuppressWarnings("<репозиторий>:<ключ>")` на методе -
  для наших правил формат строго полный, например
  `@SuppressWarnings("solid:isp-empty-override")` (проверено: работает;
  короткая форма без репозитория не парсится - в `RuleKey.parse`
  формат `репозиторий:ключ` обязателен);
- штатные механизмы SonarQube: статус False Positive / Won't Fix на issue.

## 3. Плагин

Стандартная архитектура custom rules для SonarJava: плагин регистрирует
репозиторий правил и связывает check-классы с java-анализатором.
Весь обход иерархии - в одном базовом классе; два правила - два тонких
наследника (каждому - свой ключ, severity и статистика в SQ).
Названия пакета и ключей - `ru.company.*` / `solid:*` - рабочие,
при внедрении заменим на корпоративные.

### pom.xml (существенное)

```xml
<groupId>ru.company.sonar</groupId>
<artifactId>sonar-solid-plugin</artifactId>
<version>0.1.0</version>
<packaging>sonar-plugin</packaging>

<properties>
  <maven.compiler.release>17</maven.compiler.release>
  <sonar.pluginClass>ru.company.sonar.solid.SolidPlugin</sonar.pluginClass>
</properties>

<dependencies>
  <!-- Версии: API - та, против которой собран штатный sonar-java
       8.2.0.36672 (поставляется в SonarQube 10.7); сам sonar-java -
       точно версии сборки сервера. -->
  <dependency>
    <groupId>org.sonarsource.api.plugin</groupId>
    <artifactId>sonar-plugin-api</artifactId>
    <version>10.2.0.1908</version>
    <scope>provided</scope>
  </dependency>
  <dependency>
    <groupId>org.sonarsource.java</groupId>
    <artifactId>sonar-java-plugin</artifactId>
    <version>8.2.0.36672</version>
    <type>sonar-plugin</type>
    <scope>provided</scope>
  </dependency>
</dependencies>

<build>
  <plugins>
    <plugin>
      <groupId>org.sonarsource.sonar-packaging-maven-plugin</groupId>
      <artifactId>sonar-packaging-maven-plugin</artifactId>
      <version>1.25.1.3002</version>
      <extensions>true</extensions>
      <configuration>
        <!-- Обязательно: без этого атрибута манифеста scanner CLI
             не загружает плагин в фазе анализа java (CNFE на
             CheckRegistrar). Выяснено экспериментально. -->
        <requiredForLanguages>java</requiredForLanguages>
      </configuration>
    </plugin>
  </plugins>
</build>
```

### SolidPlugin.java - точка входа

```java
package ru.company.sonar.solid;

import org.sonar.api.Plugin;

public class SolidPlugin implements Plugin {

    @Override
    public void define(Context context) {
        context.addExtension(SolidRulesDefinition.class);
        context.addExtension(SolidCheckRegistrar.class);
    }
}
```

### SolidCheckRegistrar.java - связь с java-анализатором

```java
package ru.company.sonar.solid;

import java.util.Collections;
import org.sonar.plugins.java.api.CheckRegistrar;

public class SolidCheckRegistrar implements CheckRegistrar {

    @Override
    public void register(RegistrarContext registrarContext) {
        registrarContext.registerClassesForRepository(
                SolidRulesDefinition.REPOSITORY_KEY,
                SolidRulesDefinition.checkClasses(),
                Collections.emptyList());
    }
}
```

### SolidRulesDefinition.java - метаданные правил

```java
package ru.company.sonar.solid;

import java.util.List;
import org.sonar.api.issue.impact.SoftwareQuality;
import org.sonar.api.rule.Severity;
import org.sonar.api.server.rule.RulesDefinition;
import org.sonar.plugins.java.api.JavaCheck;
import ru.company.sonar.solid.checks.IspEmptyOverrideCheck;
import ru.company.sonar.solid.checks.LspThrowOnlyCheck;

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
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY,
                        org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design")
                .setHtmlDescription("""
                        <p>Наследник реализует метод родителя (класса или интерфейса)
                        пустым телом. Это сигнал, что контракт родителя навязывает
                        наследнику метод, который ему не нужен: интерфейс слишком
                        толстый, нарушен принцип разделения интерфейсов (ISP).</p>
                        <p>Лечение: разделить контракт по потребителям (read-only
                        наследник не должен реализовывать write-методы), композиция
                        вместо наследования.</p>
                        <p>Осознанные пустые реализации (Null Object, хуки шаблонного
                        метода) гасятся аннотацией
                        <code>@SuppressWarnings("solid:isp-empty-override")</code>.</p>
                        """);
        isp.setDebtRemediationFunction(
                isp.debtRemediationFunctions().constantPerIssue("20min"));

        NewRule lsp = repository.createRule(LspThrowOnlyCheck.KEY);
        lsp.setName("SOLID: метод наследника только бросает исключение (LSP)")
                .setSeverity(Severity.MINOR)
                .addDefaultImpact(SoftwareQuality.MAINTAINABILITY,
                        org.sonar.api.issue.impact.Severity.LOW)
                .addTags("solid", "design")
                .setHtmlDescription("""
                        <p>Метод наследника, переопределяющий метод родителя, ничего
                        не делает, а только бросает исключение (любое, не только
                        <code>UnsupportedOperationException</code>). Контракт базового
                        типа нарушен: клиент, работающий с базовым типом, получит отказ
                        там, где ожидал выполнение, - нарушен принцип подстановки
                        Лисков (LSP).</p>
                        <p>Лечение: разделить контракт (ISP) или исключить невозможную
                        операцию из иерархии; композиция вместо наследования.</p>
                        """);
        lsp.setDebtRemediationFunction(
                lsp.debtRemediationFunctions().constantPerIssue("30min"));

        repository.done();
    }
}
```

### checks/HierarchyMethodCheck.java - весь алгоритм (один обход)

```java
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
            return;                              // abstract / native
        }
        List<Symbol.MethodSymbol> overridden = method.symbol().overriddenSymbols();
        if (overridden.isEmpty()) {
            return;                              // не переопределяет - вне алгоритма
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
```

### checks/IspEmptyOverrideCheck.java и checks/LspThrowOnlyCheck.java - правила

```java
package ru.company.sonar.solid.checks;

import org.sonar.check.Rule;
import org.sonar.plugins.java.api.semantic.Symbol;
import org.sonar.plugins.java.api.tree.BlockTree;
import org.sonar.plugins.java.api.tree.MethodTree;

@Rule(key = IspEmptyOverrideCheck.KEY)
public class IspEmptyOverrideCheck extends HierarchyMethodCheck {

    public static final String KEY = "isp-empty-override";

    @Override
    protected void reportIfViolated(MethodTree method, BlockTree body,
                                     Symbol.MethodSymbol overridden) {
        if (isDegenerateEmpty(body)) {
            reportIssue(
                    method.simpleName(),
                    String.format(
                            "Нарушение ISP: пустая реализация метода \"%s\" (переопределение "
                                    + "\"%s\" из \"%s\") - контракт навязывает наследнику метод, "
                                    + "который ему не нужен. Разделите контракт по потребителям.",
                            method.simpleName().name(),
                            overridden.name(),
                            overridden.owner().name()));
        }
    }
}
```

```java
package ru.company.sonar.solid.checks;

import org.sonar.check.Rule;
import org.sonar.plugins.java.api.semantic.Symbol;
import org.sonar.plugins.java.api.tree.BlockTree;
import org.sonar.plugins.java.api.tree.MethodTree;

@Rule(key = LspThrowOnlyCheck.KEY)
public class LspThrowOnlyCheck extends HierarchyMethodCheck {

    public static final String KEY = "lsp-throw-only";

    @Override
    protected void reportIfViolated(MethodTree method, BlockTree body,
                                     Symbol.MethodSymbol overridden) {
        if (isThrowOnly(body)) {
            reportIssue(
                     method.simpleName(),
                     String.format(
                             "Нарушение LSP: метод \"%s\" не выполняет контракт родителя, а только "
                                     + "бросает исключение (переопределение \"%s\" из \"%s\"). "
                                     + "Клиент базового типа получит отказ в ожидаемой операции. "
                                     + "Разделите контракт или уберите операцию из иерархии.",
                             method.simpleName().name(),
                             overridden.name(),
                             overridden.owner().name()));
        }
    }
}
```

### checks/SrpStereotypeBindingCheck.java - SRP (2026-12-08)

```java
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
```

### checks/OcpValueOutsideConfigCheck.java - OCP (2026-12-08)

```java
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
```

### checks/DipClassHierarchyCheck.java - DIP (2026-12-08)

```java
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
```

Метаданные трёх новых правил в `SolidRulesDefinition` создаются по той же схеме,
что и ISP/LSP (имя, MINOR, impact LOW, HTML-описание с лечением и способом
подавления); у DIP дополнительно объявлен параметр `ownPackagePrefix`
(`dip.createParam(...)`).

## 4. Развёртывание

```bash
mvn package -DskipTests          # -> target/sonar-solid-plugin-0.1.0.jar
cp target/sonar-solid-plugin-0.1.0.jar $SONARQUBE_HOME/extensions/plugins/
# перезапуск SonarQube, затем в Quality Profile (копия Sonar way):
#   активировать пять правил репозитория solid
```

Через API (как в проверке прототипа):

```bash
# копия профиля
curl -u $TOKEN: -X POST "$SQ/api/qualityprofiles/copy" \
     -d "fromKey=<sonar-way-java>&toName=Sonar way SOLID"
# активация правил
for rule in isp-empty-override lsp-throw-only srp-stereotype-binding \
            ocp-value-outside-config dip-class-hierarchy; do
  curl -u $TOKEN: -X POST "$SQ/api/qualityprofiles/activate_rule" \
       -d "key=<profile-key>&rule=solid:$rule&severity=MINOR"
done
# привязка проекта
curl -u $TOKEN: -X POST "$SQ/api/qualityprofiles/add_project" \
     -d "qualityProfile=Sonar way SOLID&language=java&project=<key>"
```

Сканер ничего не меняет: правила подхватываются штатным java-анализатором
при обычном анализе проекта.

## 5. Результат проверки прототипа

Демо-проект (`sonar-solid-plugin-demo/`, 11 файлов): CRUD-иерархия из
примера раздела 2, реализация через интерфейс, полностью реализованный
наследник (контроль чистоты), хук с `@SuppressWarnings` (контроль
подавления), Spring-кейсы для SRP/OCP (@Service-сервис с `@Value`,
`@ConfigurationProperties`-класс без `@Configuration`, контрольный
`@Configuration`-класс с `@Value` внутри - все чисто) и классовые
иерархии для DIP. Демо - обычный Maven-проект (spring-boot-starter-parent),
скан: `mvn clean verify sonar:sonar`; classpath для резолюции аннотаций
плагин получает из зависимостей Maven автоматически.

Результат (SonarQube 10.7.0.96327, Community, полный комплект):
все правила - MINOR / Maintainability impact LOW.

| Файл | Место | Правило | Статус |
| --- | --- | --- | --- |
| ScengineCrudServiceImpl | save / update / delete | solid:isp-empty-override | 3 OPEN |
| InMemoryAuditProcessor | export (метод интерфейса) | solid:isp-empty-override | 1 OPEN |
| OperationCrudServiceImpl | update / delete | solid:lsp-throw-only | 2 OPEN |
| RuleCrudServiceImpl, ScengineCrudServiceImpl, OperationCrudServiceImpl, MonthlyReportGenerator | классы - наследники своих классов | solid:dip-class-hierarchy | 4 OPEN |
| ReportNotificationService | @Service | solid:srp-stereotype-binding | 1 OPEN |
| ReportNotificationService | @Value на поле | solid:ocp-value-outside-config | 1 OPEN |
| PaymentSettings | @ConfigurationProperties без @Configuration | solid:ocp-value-outside-config | 1 OPEN |
| MonthlyReportGenerator | beforeBuild (хук, `@SuppressWarnings`) | solid:isp-empty-override | suppressed |
| PaymentConfig | @Configuration + @Value внутри конфигурации | - | чисто |
| RuleCrudServiceImpl (по LSP/ISP) | все методы реализованы | - | чисто |

13 срабатываний, все точные; ни одного ложного на контрольных классах.
Демонстрационно: RuleCrudServiceImpl полностью реализует контракт
родителя - по LSP/ISP чисто, но наследует класс проекта - DIP-правило
показывает, что даже «хорошая» реализация в классовой иерархии
остаётся нарушением стандарта чистых интерфейсов.
Сообщения называют контекст (метод/класс/аннотацию и родителя):

```
solid:isp-empty-override | ScengineCrudServiceImpl.java:18
  Нарушение ISP: пустая реализация метода "save" (переопределение "save"
  из "BaseCrudService") - контракт навязывает наследнику метод, который
  ему не нужен. Разделите контракт по потребителям.

solid:lsp-throw-only | OperationCrudServiceImpl.java:28
  Нарушение LSP: метод "delete" не выполняет контракт родителя, а только
  бросает исключение (переопределение "delete" из "BaseCrudService")...

solid:dip-class-hierarchy | RuleCrudServiceImpl.java:5
  Нарушение DIP: класс "RuleCrudServiceImpl" наследует "BaseCrudService" -
  зависимость от реализации. Верхушка иерархии - чистый интерфейс...
```

Дополнительно: собственный код плагина (9 классов) прогнан через тот же
SonarQube - 0 замечаний.

## 6. Ограничения и требования к окружению

- **Только Java.** Правила идут в семантической модели SonarJava;
  Kotlin-проекты анализирует sonar-kotlin, у него нет API custom rules -
  для Kotlin отдельное решение (детект-правило или импорт external
  issues), это следующий вопрос.
- Разрешение иерархии требует родительские типы в classpath анализа:
  для Maven/Gradle-сборок это штатно (`sonar.java.libraries`), для
  scanner CLI надо указать `sonar.java.binaries` / `sonar.java.libraries`;
  недоступный родитель -> правило молчит (ложноотрицательное
  консервативное поведение).
- Сканер загружает плагин благодаря `Plugin-RequiredForLanguages: java`
  в манифесте; атрибут обязателен (без него scanner CLI падает с
  CNFE на `CheckRegistrar` - проверено).
- `Plugin-Base` (легаси-механизм наследования classloader) использовать
  нельзя - контейнер SonarQube 10 падает с NPE (проверено).
- При подавлении встроенных правил аннотацией формат значения -
  legacy `squid:S####`; для наших правил - полный `solid:<ключ>`.

## 7. Гармонизация профиля с дефолтными правилами SonarQube

Найдено при проверке прототипа (2026-12-08): часть дефолтных правил
противоречит SOLID-модели, которую несёт плагин.

### 7.1. java:S1186 «Methods should not be empty» - прямой конфликт, деактивировано

Сообщение правила на пустой метод-переопределение:

```
Add a nested comment explaining why this method is empty,
throw an UnsupportedOperationException or complete the implementation.
```

А «compliant»-пример в описании правила - дословно:

```java
public void notImplemented() {
    throw new UnsupportedOperationException("notImplemented() cannot be performed because ...");
}
```

То есть официальное «исправление» пустого метода по дефолтному профилю -
безусловный throw. Для метода, который переопределяет родительский,
это ровно то, что наше правило помечает как нарушение LSP. Два правила
одного анализатора гоняются по кругу: S1186 советует «пусто -> бросай
UnsupportedOperationException», наше правило ловит результат совета
как LSP-нарушение. На одном и том же методе оба срабатывают одновременно
и дают противоречащие указания разработчику.

В профиле прототипа («Sonar way SOLID») S1186 деактивирован
(`api/qualityprofiles/deactivate_rule`), проект пересканирован:

| Правило | До | После |
| --- | --- | --- |
| java:S1186 | 5 OPEN | 0 (закрыты) |
| solid:isp-empty-override + solid:lsp-throw-only | 6 | 6 |

### 7.2. Честная цена деактивации - и её закрытие третьим правилом

S1186 ловил и пустые методы, которые **ничего не переопределяют**
(забытая реализация, незаконченный код). Наше правило смотрит только
на переопределения, этот сигнал при отключении терялся. Альтернативы
были такие:

- деактивировать полностью (как в прототипе) - чисто, но без страховки
  на «забытые» пустые методы;
- снизить severity до MINOR вместо отключения - сигнал остаётся,
  но сообщение-совет «throw an UnsupportedOperationException» всё равно
  вводит в заблуждение.

**Решение (2026-12-08):** компромисс не нужен. По стандарту компании
(модель методического пособия: каждому сервису - чистый интерфейс +
`Impl`) верхушка любой иерархии - интерфейс, и случай «пустой метод,
который ничего не переопределяет» в такой структуре невозможен: любой
метод `Impl`-а переопределяет объявление интерфейса, первое же пустое
тело - срабатывание правила ISP. Оставалось одно окно: иерархии,
у которых наверху класс (абстрактный или конкретный) - их закрывает
третье правило «чистота интерфейсов», раздел 8. Пока оно не реализовано,
вопрос severity S1186 остаётся открытым для обсуждения.

### 7.3. Проверено: java:S1172 «Unused method parameters» - конфликта нет

Кандидат на ревью из-за UOE-throw в примерах описания. Разбор (2026-12-10):
исключения правила - overrides и реализации интерфейсов, default-методы,
не-private методы с пустым телом или throw-only, аннотированные методы.
При стандарте чистых интерфейсов все методы `Impl` - overrides, то есть
вне зоны правила. Срабатывает S1172 только на неиспользуемых параметрах
**private-методов**, где сигнатуру можно править свободно - это детектор
незаконченного кода, а не SOLID-кейс. UOE-throw в описании - не совет
(в отличие от S1186), а пункт «не ругаемся». Решение: оставить активным,
не деактивировать.

### 7.4. Открытый вопрос для архитекторов

Провести аудит дефолтного профиля «Sonar way» на другие правила,
рекомендации по исправлению или исключения которых противоречат SOLID
(советуют throw-UOE, навязывают наследование вместо композиции и т.п.).
Механизм: корпоративный профиль для Java = копия «Sonar way» минус
выявленные конфликты плюс правила репозитория `solid`. Список правил
к обсуждению - в таблице выше (S1186 деактивирован, S1172 проверен
и оставлен активным - см. 7.3).

## 8. Комплект «пять принципов = пять правил» (затравка)

> Зафиксировано 2026-12-08, все пять правил **реализованы** в плагине
> и проверены сквозным прогоном (раздел 5).

### 8.1. Идея

Минимальный набор из пяти правил, закрывающий все пять принципов SOLID,
применимый к **любому** Spring-Java проекту без предварительной
перестройки структуры. В отличие от модели статьи (правила над файлами:
кластеры, импорты, пакеты - требует, чтобы структура уже была), эти
правила работают над аннотациями и иерархией - они видны в любом
проекте как есть. Для архитекторов это два уровня внедрения:
универсальные пять правил сразу везде, файловая модель статьи -
следующим этапом.

### 8.2. Состав комплекта

| Принцип | Правило | Статус | Severity |
| --- | --- | --- | --- |
| LSP | тело переопределяющего метода - единственный `throw` (любое исключение) | реализовано | MINOR |
| ISP | пустое тело (в т.ч. `return;`) у переопределяющего метода | реализовано | MINOR |
| DIP | верхушка иерархии - чистый интерфейс; `extends` своего класса запрещён | реализовано | MINOR |
| SRP | `@Service`/`@Component`/`@Repository` - composition root не в классе | реализовано | MINOR |
| OCP | `@Value`/`@ConfigurationProperties` вне `@Configuration` | реализовано | MINOR |
| (+) | отключение SOLID-конфликтных дефолтных правил (раздел 7) | частично (S1186) | - |

Решение по severity (2026-12-08): **все правила комплекта - MINOR**
по умолчанию. Обоснование - в 8.7.

### 8.3. SRP: аннотации-стереотипы вне composition root

Аннотация `@Service`/`@Component`/`@Repository` в классе - класс совмещает
две ответственности: бизнес-логику и собственную регистрацию в контейнере.
Скрытый binding вне composition root; стандарт пособия - сборка графа
только в `@Configuration` + `@Bean` по имени, без исключений.

- Флаг: любая из трёх аннотаций на классе в пакетах проекта.
- Детекция: visitor по `Tree.Kind.CLASS`; аннотации из
  `modifiers().annotations()`; FQN аннотации (семантическая модель,
  Spring в classpath анализа) в наборе
  `org.springframework.stereotype.{Service,Component,Repository}` ->
  issue на имени класса. Ключ правила: `srp-stereotype-binding`.
- Детекция бинарная - нарушение либо есть, либо нет. Объём на живом
  проекте огромный (все сервисы) - срабатывания читаются как план
  миграции на composition root, поэтому MINOR.
- Осознанный компромисс: `@RestController`, листенеры и прочий «тонкий
  слой» адаптеров с аннотациями Spring **в правило не входят** - это
  рамки правила, о них прямо сказать в описании. Включение - отдельное
  решение после пилота.
- Подавление: `@SuppressWarnings("solid:...")`, exclusions по пакетам.

### 8.4. OCP: `@Value` и `@ConfigurationProperties` вне конфигурации

`@Value` в бизнес-классе вшивает механизм конфигурации в логику: каждое
изменение доставки настройки - правка бизнес-классов. Стандарт пособия
(кейс 4.2): properties -> `@Value` только в `@Configuration` ->
`SettingsImpl` по интерфейсу `Settings` -> сервис через конструктор.

- Флаг: `@Value` или `@ConfigurationProperties` на поле/методе класса,
  не помеченного `@Configuration` (обе аннотации - решение 2026-12-08;
  `@ConfigurationProperties` запрещена и внутри конфигураций по
  Приложению Д пособия, но v1 проверяет только «вне @Configuration»).
- Детекция: visitor по `Tree.Kind.CLASS`; класс с аннотацией
  `org.springframework.context.annotation.Configuration` пропускается
  целиком; в остальных классах проверяются: class-level аннотация
  `org.springframework.boot.context.properties.ConfigurationProperties`,
  аннотации `org.springframework.beans.factory.annotation.Value` на
  полях, методах и параметрах конструкторов (члены обходятся из
  `ClassTree.members()`, состояние не накапливаем). Ключ правила:
  `ocp-value-outside-config`.
- Самое дешёвое правило комплекта: чисто синтаксическое, ~60-80 строк.

### 8.5. DIP: чистые интерфейсы наверху иерархии

Стандарт компании (модель пособия): каждому сервису - чистый интерфейс,
реализация - `Impl`; сборка - в composition root. Отсюда правило:
**верхушка иерархии сервиса - чистый интерфейс**, не абстрактный класс
и не конкретный класс. Иерархии вида `interface -> abstract class ->
наследники` (реальный кейс FSS: `CrudServiceDb` навязывал read-only
сервисам write-методы) - корень тех самых LSP/ISP-нарушений, которые
ловят первые два правила. Правило-«корень»: симптомы запрещает пара
LSP/ISP, конструкцию, которая их порождает, - это правило.

- Флаг: класс (в т.ч. абстрактный), чей родитель - класс из пакетов
  проекта (`extends` своего класса). Родитель-JDK/библиотека
  (`extends RuntimeException` и т.п.) - не трогаем, иначе шум.
- Детекция: visitor по `Tree.Kind.CLASS`; `symbol().superClass()`
  семантической модели; если тип класса (не unknown, не Object) и его
  FQN начинается с префикса пакетов проекта -> issue на имени класса.
  Параметр правила `ownPackagePrefix` (аннотация `@RuleProperty` на
  поле check-класса, значение задаётся в профиле без пересборки).
  Ключ правила: `dip-class-hierarchy`.
- Параметр правила: префикс «своих» пакетов (как белый список в
  ArchUnit-правилах статьи).
- Подавление: тот же механизм `@SuppressWarnings("solid:...")`.
- Закрывает вопрос 7.2 (цена деактивации S1186): в мире чистых
  интерфейсов «пустой метод без переопределения» структурно невозможен.
- v2: чистота самого интерфейса - без default-методов (в т.ч.
  throw-only - уже в роадмапе), констант, static-членов, сторонних
  типов в сигнатурах - по определению «чистый интерфейс» из глоссария
  пособия. «Интерфейс каждому классу» - тоже v2.

### 8.6. Оценка трудозатрат (каждое - по сегодняшней схеме: код + демо + сквозной прогон)

| Правило | Сложность | Оценка |
| --- | --- | --- |
| SRP (аннотации) | синтаксическая, проще существующих | ~3 часа |
| OCP (@Value) | синтаксическая, самая простая | ~3 часа |
| DIP (иерархия) | семантическая, как существующие | 3-4 часа |
| v2 чистоты интерфейса | по мере надобности | +2-3 часа |

API SonarJava всё необходимое даёт напрямую (аннотации - из
модификаторов, суперкласс/пакеты - из семантической модели). Основное
время - не код, а решения по формулировке (границы, пакеты-исключения,
сгенерированный код).

### 8.7. Severity и «предупреждение, но не блок»

Уровни SonarQube: `BLOCKER > CRITICAL > MAJOR > MINOR > INFO`.
Ключевой факт: **«блок» - это не severity, а Quality Gate**.

- Дефолтный гейт SonarQube 10.7 («Sonar way», CAYC): условие
  `Issues on New Code > 0` - **любой** новый issue валит гейт,
  независимо от severity (проверено на локальном инстансе; первый
  анализ проекта - baseline, его issues не считаются).
- «Sonar way (legacy)»: блокирует по рейтингам - фактически
  Critical/Blocker на новом коде.
- Severity правится админом в Quality Profile без пересборки плагина;
  дефолт задаёт плагин.

Отсюда схема комплекта: severity **MINOR** у всех (SonarSource-конвенция:
MINOR = Maintainability impact LOW; «предупреждение» - минимальный
след в UI), а неблокируемость гарантируется не severity, а гейтом
пилота: без условия «любые issues» (или условия только по
Critical/Blocker на новом коде). Правила меряют, но не блокируют;
решение о жёсткости - после пилота, ручкой гейта или severity в
профиле.

## 9. Предлагаемые следующие шаги

1. ~~Реализовать правила SRP, OCP, DIP~~ - выполнено 2026-12-08, комплект
   «пять принципов = пять правил» собран и проверен (раздел 5).
2. Пилот: включить комплект в профиль одного Java-проекта компании,
   оценить выгрузку (сколько срабатываний, сколько из них реальные);
   пилотному проекту - Quality Gate без условия «любые issues»
   (см. 8.7), правила меряют, но не блокируют.
3. По результатам пилота - решение о включении в общий профиль,
   о порогах New Code и о том, переводить ли какие-то правила
   в блокирующие (severity в профиле или условия гейта).
4. Обсуждение с архитекторами: список дефолтных правил, противоречащих
   SOLID (раздел 7) - что деактивировать в корпоративном профиле,
   что оставить с пониженным severity (вопрос S1186 закрыт правилом
   DIP - раздел 8.5, но до его включения в гейты severity S1186
   обсуждается).
5. v2 правил (по мере надобности): вырожденные `return null/0/false`,
   throw-only default-методы в интерфейсах (толстый контракт на корню),
   чистота самого интерфейса (8.5).
6. Дальше по плану методических материалов: правила модели ядра
   (импорты, статические вызовы) - как замена ArchUnit на SonarQube.

---

Приложение к внутренним материалам трека SOLID: методическое пособие
«SOLID при framework-driven design» и статья для Хабра (готовятся к публикации).
Дата: 2026-12-08.
