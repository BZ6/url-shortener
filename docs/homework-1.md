# Отчёт о настройке GitHub Actions для URL Shortener

## 1. Выбранный проект

**URL Shortener** — сервис сокращения ссылок на Java 11. Пользователь создаёт короткую ссылку через консольный клиент. HTTP-сервер контролирует срок действия ссылки и ограничивает количество переходов. Maven собирает клиент и сервер в отдельные JAR-файлы. Модульные и интеграционные тесты написаны на JUnit 5.

- [Открытый репозиторий BZ6/url-shortener](https://github.com/BZ6/url-shortener)
- [Исходный код в ветке dev-tech-pipe](https://github.com/BZ6/url-shortener/tree/dev-tech-pipe)
- [История запусков во вкладке Actions](https://github.com/BZ6/url-shortener/actions/workflows/ci-cd.yml)

Для проекта настроена автоматическая проверка каждого обновления ветки `dev-tech-pipe`. После успешной сборки GitHub Actions сохраняет клиент, сервер и библиотеки в одном архиве.

## 2. Код файла ci-cd.yml

Конфигурация [`.github/workflows/ci-cd.yml`](https://github.com/BZ6/url-shortener/blob/0070290789fbd848cd57a7befb28d36740f5c2d4/.github/workflows/ci-cd.yml) приведена в версии, прошедшей проверку во втором запуске.

```yaml
name: URL Shortener CI/CD

on:
  push:
    branches: [dev-tech-pipe]

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v5
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '11'
          cache: maven
          cache-dependency-path: pom.xml
      - name: Check formatting, test and package
        run: mvn -B -ntp spotless:check verify
      - name: Upload client, server and libraries
        uses: actions/upload-artifact@v6
        with:
          name: url-shortener
          path: |
            target/*-client.jar
            target/*-server.jar
            target/lib/*.jar
          if-no-files-found: error
```

## 3. Задача build

**Триггер.** GitHub Actions запускает workflow `URL Shortener CI/CD` при каждом событии `push` в ветку `dev-tech-pipe`. Создание pull request, отправка тегов и изменения других веток этот workflow не запускают.

**Среда выполнения.** Единственная задача `build` выполняется на виртуальной машине GitHub с Ubuntu (`ubuntu-latest`). Для доступа к содержимому репозитория задано разрешение `contents: read`.

| Шаг | Инструмент | Что происходит |
| --- | --- | --- |
| 1. Получение кода | `actions/checkout@v5` | Загружает исходный код коммита, вызвавшего запуск. |
| 2. Подготовка Java и кэша | `actions/setup-java@v5` | Устанавливает Eclipse Temurin JDK 11 и восстанавливает локальный репозиторий Maven из доступного кэша. |
| 3. Проверка и сборка | `mvn -B -ntp spotless:check verify` | Maven загружает недостающие зависимости. Spotless проверяет форматирование. Maven компилирует код, запускает тесты JUnit 5 и собирает JAR-файлы. |
| 4. Сохранение артефакта | `actions/upload-artifact@v6` | Сохраняет клиент, сервер и библиотеки из `target/lib/` в артефакт `url-shortener`. |

**Кэширование.** Параметр `cache: maven` включает кэширование зависимостей. В ключ кэша входит хеш файла `pom.xml`. После первого успешного запуска зависимости сохраняются в кэше. При совпадении ключа следующий запуск может повторно использовать сохранённые файлы. Изменение `pom.xml` меняет ключ.

**Обработка ошибок.** Если форматирование, тесты или сборка завершаются ошибкой, шаг загрузки артефакта пропускается. Если по всем указанным путям не найдено ни одного файла, параметр `if-no-files-found: error` завершает задачу с ошибкой.

## 4. Результаты проверки в GitHub Actions

Оба запуска 27 декабря 2026 года завершились успешно. Во втором запуске прошли **все 28 тестов**, GitHub Actions восстановил кэш Maven и сохранил артефакт сборки.

| Запуск | Коммит | Событие | Результат |
| --- | --- | --- | --- |
| [№ 1 — Create ci-cd.yml](https://github.com/BZ6/url-shortener/actions/runs/52099914836) | `8e73f98` | `push` в `dev-tech-pipe` | Success |
| [№ 2 — Upgrade actions](https://github.com/BZ6/url-shortener/actions/runs/52101506555) | `0070290` | `push` в `dev-tech-pipe` | Success |

### Первый запуск

Задача `build` завершилась за 18 секунд. GitHub выдал два предупреждения об устаревших версиях Actions. Перед вторым запуском версии `checkout` и `setup-java` обновлены до v5, а `upload-artifact` — до v6.

![Первый запуск задачи build со статусом Success и двумя предупреждениями](../screenshots/Снимок%20экрана%202026-12-27%20141444.png)

*Рисунок 1. Первый запуск до обновления версий Actions.*

### Повторная сборка и восстановление кэша

В журнале второго запуска на шаге `actions/setup-java@v5` появилась запись `Cache restored successfully`. Следующая строка показывает ключ восстановленного кэша Maven.

![Сообщения Cache restored successfully и Cache restored from key](../screenshots/Снимок%20экрана%202026-12-27%20142024.png)

*Рисунок 2. Подтверждение восстановления кэша зависимостей.*

На шаге `Check formatting, test and package` Maven вывел итог тестирования и сборки.

```text
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Сохранение и скачивание артефакта

Во втором запуске GitHub Actions сохранил [артефакт url-shortener](https://github.com/BZ6/url-shortener/actions/runs/52101506555/artifacts/17973390151) размером 292 196 байт (285 КБ). Архив можно скачать в разделе **Artifacts** на странице запуска в течение срока хранения.

В архив входят `url-shortener-1.0-client.jar`, `url-shortener-1.0-server.jar` и каталог `lib/` с библиотекой Gson.

![Артефакт url-shortener размером 285 КБ и кнопка скачивания](../screenshots/Снимок%20экрана%202026-12-27%20141708.png)

*Рисунок 3. Артефакт сборки в разделе Artifacts.*
