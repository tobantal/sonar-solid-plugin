# sonar-solid-plugin-demo

Учебный проект для проверки плагина sonar-solid-plugin: 11 классов
с заранее известными нарушениями всех пяти SOLID-правил
(CRUD-иерархия «как в жизни», Spring-кейсы) и контрольными классами,
которые обязаны остаться чистыми. Комментарий над каждым классом
указывает, что он демонстрирует: нарушение или контрольный случай.

Обычный Maven-проект (spring-boot-starter-parent), собирается
и сканируется штатно:

```bash
mvn clean verify sonar:sonar -Dsonar.host.url=<url> -Dsonar.token=<token>
```

Ожидаемый результат после скана - ровно 13 issues по правилам
репозитория `solid`:

| Правило | Срабатываний |
| --- | --- |
| solid:isp-empty-override | 4 |
| solid:lsp-throw-only | 2 |
| solid:dip-class-hierarchy | 4 |
| solid:ocp-value-outside-config | 2 |
| solid:srp-stereotype-binding | 1 |

Подробности - в README корня репозитория.
