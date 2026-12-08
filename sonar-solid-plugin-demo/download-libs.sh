#!/bin/sh
# Скачивает Spring-записи в libs/: нужны анализатору для резолюции
# FQN аннотаций @Service, @Value, @Configuration, @ConfigurationProperties.
# В git не коммитятся (см. .gitignore).
set -e
cd "$(dirname "$0")"
mkdir -p libs
curl -sSf -o libs/spring-context-6.1.14.jar \
  https://repo1.maven.org/maven2/org/springframework/spring-context/6.1.14/spring-context-6.1.14.jar
curl -sSf -o libs/spring-beans-6.1.14.jar \
  https://repo1.maven.org/maven2/org/springframework/spring-beans/6.1.14/spring-beans-6.1.14.jar
curl -sSf -o libs/spring-boot-3.4.0.jar \
  https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/3.4.0/spring-boot-3.4.0.jar
echo "Готово: 3 jar в libs/"
