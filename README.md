# SonarQube SOLID Plugin

Пять custom rules для SonarQube (анализатор SonarJava), которые
программно проверяют все пять принципов SOLID. Применимо к любому
Spring-Java проекту: правила работают по аннотациям и иерархии
классов, не требуют предварительной перестройки структуры проекта.

Проверено на SonarQube 10.7.0.96327 (Community, docker) с штатным
SonarJava 8.2.0.36672; плагин собран против sonar-plugin-api 10.2
(та же версия, против которой собран SonarJava). Оба проекта -
независимые Maven-проекты, общего pom нет, каждый собирается сам:
`mvn package` для плагина, `mvn clean verify sonar:sonar` для демо.

## Пять правил

| Принцип | Ключ SonarQube | Что ищет |
| --- | --- | --- |
| LSP | `solid:lsp-throw-only` | метод наследника, переопределяющий метод родителя, ничего не делает, а только бросает исключение (любое, не только `UnsupportedOperationException`) |
| ISP | `solid:isp-empty-override` | пустое тело (в т.ч. одиночный `return;`) у метода, переопределяющего/реализующего метод родителя |
| DIP | `solid:dip-class-hierarchy` | класс наследует (`extends`) другой класс из пакетов проекта - верхушка иерархии обязана быть чистым интерфейсом |
| SRP | `solid:srp-stereotype-binding` | аннотации `@Service`/`@Component`/`@Repository`: класс сам себя регистрирует в контейнере, composition root не в классе |
| OCP | `solid:ocp-value-outside-config` | `@Value` или `@ConfigurationProperties` вне класса `@Configuration` - механизм конфигурации вшит в бизнес-логику |

Правила про иерархию (LSP, ISP, DIP) и про аннотации (SRP, OCP)
восстанавливают структуру кода статически - один обход каждого класса.
Подробные алгоритмы детекции, тексты сообщений и обоснование каждого
правила - в [`docs/proposal.md`](docs/proposal.md).

## Сборка и установка

Требования: Java 17+, Maven 3.9+.

Если под рукой нет SonarQube - тестовый инстанс поднимается одной
командой:

```bash
docker run -d --name sonarqube -p 9000:9000 sonarqube:10.7-community
# http://127.0.0.1:9000, первый вход admin/admin -> смена пароля
```

Токен для сканера: **My Account** -> **Security** -> **Generate Tokens**.

Сборка плагина и установка:

```bash
cd sonar-solid-plugin
mvn package -DskipTests
# -> target/sonar-solid-plugin-0.1.0.jar

cp target/sonar-solid-plugin-0.1.0.jar $SONARQUBE_HOME/extensions/plugins/
# для docker-инстанса:
#   docker cp target/sonar-solid-plugin-0.1.0.jar sonarqube:/opt/sonarqube/extensions/plugins/
#   docker restart sonarqube
# перезапустить SonarQube (плагины подхватываются только на старте)
```

В SonarQube: **Rules** -> поиск по репозиторию `solid`; затем в
**Quality Profiles** скопировать «Sonar way» и активировать пять
правил в копии (все - MINOR), назначить профиль проекту. Дальше
командам ничего менять не нужно - правила подхватываются штатным
java-анализатором.

Через API:

```bash
for rule in isp-empty-override lsp-throw-only srp-stereotype-binding \
            ocp-value-outside-config dip-class-hierarchy; do
  curl -u $TOKEN: -X POST "$SQ/api/qualityprofiles/activate_rule" \
       -d "key=<profile-key>&rule=solid:$rule&severity=MINOR"
done
```

## Демо-проект

`sonar-solid-plugin-demo/` - 11 файлов с известным набором нарушений
(CRUD-иерархия «как в жизни», Spring-кейсы) и контрольными классами,
которые обязаны остаться чистыми.

```bash
cd sonar-solid-plugin-demo
mvn clean verify sonar:sonar -Dsonar.host.url=http://127.0.0.1:9000 -Dsonar.token=<token>
```

Обычный Maven-проект (spring-boot-starter-parent): `sonar.projectKey`
зашит в pom (`solid-plugin-demo`), classpath для резолюции Spring-аннотаций
анализатор получает из зависимостей автоматически. Хост и токен
задаются параметрами командной строки, в pom не зашиваются.

Ожидаемый результат - ровно 13 issues, все точные:

| Правило | Срабатываний |
| --- | --- |
| solid:isp-empty-override | 4 |
| solid:lsp-throw-only | 2 |
| solid:dip-class-hierarchy | 4 |
| solid:ocp-value-outside-config | 2 |
| solid:srp-stereotype-binding | 1 |

Контрольные случаи: класс с полным набором реализаций - чист по
LSP/ISP (но помечен DIP: классовая иерархия сама по себе нарушение
стандарта чистых интерфейсов); `@Configuration`-класс с `@Value`
внутри - чист по OCP; хук шаблонного метода с
`@SuppressWarnings("solid:isp-empty-override")` - подавлен.

## Severity и блокировка

Все правила - **MINOR / Maintainability impact LOW**: «предупреждение,
а не блок». В SonarQube блокирует не severity, а Quality Gate:
дефолтный гейт 10.x (CAYC) падает от любого нового issue независимо
от severity, поэтому пилотным проектам нужен гейт без условия
«Issues on New Code». Severity правится в Quality Profile без
пересборки плагина.

## Подавление и рамки правил

- `@SuppressWarnings("<репозиторий>:<ключ>")` - формат строго полный,
  например `@SuppressWarnings("solid:isp-empty-override")`;
- осознанные пустые реализации (Null Object, хуки шаблонного метода)
  гасятся аннотацией; тонкий слой адаптеров Spring (контроллеры,
  листенеры) в правило SRP осознанно не входит;
- DIP не флагает наследование от JDK и библиотек (`extends RuntimeException`
  и т.п.) и настраивается параметром `ownPackagePrefix` в профиле.

## Ограничения

- только Java: правила идут в SonarJava, для Kotlin нужен отдельный
  инструмент (у sonar-kotlin нет API custom rules);
- иерархия и аннотации должны резолвиться анализатором: для Maven/Gradle
  это автоматически, для scanner CLI - вручную через `sonar.java.binaries`/
  `sonar.java.libraries`; недоступный родитель - правило молчит;
- дефолтные правила SonarQube местами противоречат SOLID: `java:S1186`
  официально советует «исправить» пустой методом через
  `throw new UnsupportedOperationException` - то есть рекомендует
  LSP-нарушение, которое ловит этот плагин. Разбор конфликта и
  предложение по деактивации - в [`docs/proposal.md`](docs/proposal.md),
  раздел 7.
