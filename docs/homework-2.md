# URL Shortener · сборка и публикация Docker-образов

**Домашнее задание № 2.** Для Java-приложения URL Shortener настроена автоматическая сборка двух образов и их публикация в GitHub Container Registry (GHCR). [Запуск GitHub Actions для коммита `a735400`](https://github.com/BZ6/url-shortener/actions/runs/52130620170) завершился успешно. Оба образа скачаны из GHCR и проверены совместно в Docker Desktop.

[Репозиторий проекта](https://github.com/BZ6/url-shortener/tree/dev-tech-pipe) · [Инструкция по запуску](#run)

## 1. Проект и выбор реестра

URL Shortener состоит из HTTP-сервера и консольного клиента на Java 11. Пользователь создаёт короткую ссылку и задаёт лимит переходов. Сервер хранит ссылки, проверяет срок их действия и учитывает переходы. Компоненты упакованы отдельно, поэтому к одному серверу можно подключать несколько клиентов.

GHCR выбран за интеграцию с GitHub Actions. Код, история сборок и опубликованные версии доступны на GitHub. Оба пакета публичны, поэтому для скачивания не требуется вход в реестр.

| Компонент | Пакет в GHCR | Команда запуска внутри контейнера |
| --- | --- | --- |
| HTTP-сервер | [url-shortener-server](https://github.com/users/BZ6/packages/container/package/url-shortener-server) | `java -jar server.jar` |
| Консольный клиент | [url-shortener-client](https://github.com/users/BZ6/packages/container/package/url-shortener-client) | `java -jar client.jar` |

## 2. Многоэтапная сборка

В [Dockerfile](https://github.com/BZ6/url-shortener/blob/a73540044417a75aa6f2cc2f4b7602761cb019f8/Dockerfile) определены четыре этапа. Параметр `--target` выбирает один из двух финальных образов.

| Этап | Назначение |
| --- | --- |
| `build` | Maven 3.9 и JDK 11 компилируют проект, запускают тесты и собирают два JAR-файла. BuildKit кэширует зависимости Maven. |
| `runtime` | Общая основа на Eclipse Temurin JRE 11 получает библиотеки из `target/lib/`. Исходники, Maven и компилятор остаются на этапе сборки. |
| `client` | Копирует клиентский JAR и запускает консольное приложение. Адрес сервера передаётся аргументом. |
| `server` | Копирует серверный JAR и подготавливает каталог `/app/data` для тома с данными. |

Оба приложения запускаются от непривилегированного пользователя с UID 10001. При штатном завершении сервер записывает ссылки в `/app/data/links.json`. Именованный том позволяет подключить эти данные при пересоздании контейнера.

### Локальная сборка из корня проекта

```powershell
docker build --target server -t url-shortener-server:local .
docker build --target client -t url-shortener-client:local .
```

При локальной проверке сервер создал ссылку через `POST /create`. После пересоздания контейнера с тем же томом запрос `POST /open` вернул исходный URL. Клиент вывел справку по команде `help`.

## 3. Автоматизация в GitHub Actions

[Workflow ci-cd.yml](https://github.com/BZ6/url-shortener/blob/a73540044417a75aa6f2cc2f4b7602761cb019f8/.github/workflows/ci-cd.yml) запускается при каждом `push` в ветку `dev-tech-pipe`. Обе задачи выполняются на `ubuntu-latest`. Зависимость `needs: build` разрешает публикацию только после успешной проверки Java-проекта.

| Задача | Действия | Результат |
| --- | --- | --- |
| [build](https://github.com/BZ6/url-shortener/actions/runs/52130620170/job/161197538998) | `actions/checkout@v5` получает код. `actions/setup-java@v5` устанавливает Temurin 11 и включает кэш Maven. Spotless проверяет форматирование, Maven запускает тесты и собирает проект. `actions/upload-artifact@v6` сохраняет JAR-файлы и библиотеки. | Success |
| [docker](https://github.com/BZ6/url-shortener/actions/runs/52130620170/job/161197472329) | `actions/checkout@v5` получает тот же коммит. Docker CLI собирает цели `server` и `client` из исходников, присваивает теги, выполняет вход в GHCR и публикует образы. | Success |

### Тегирование и публикация

Каждая команда `docker build` присваивает образу два тега. Тег `latest` удобен для запуска актуальной версии. Тег `sha-<полный SHA коммита>` связывает образ с исходным кодом и позволяет скачать согласованную пару сервера и клиента. Для проверенной сборки это `sha-a73540044417a75aa6f2cc2f4b7602761cb019f8`.

Публикация выделена в отдельный шаг. Сначала `docker push` отправляет оба образа с тегом коммита, затем обновляет оба тега `latest`. Четыре вызова публикуют четыре ссылки на два собранных образа. Повторная сборка для второго тега не требуется.

**Авторизация и возникшая сложность.** При первых попытках GHCR возвращал `denied` после загрузки слоёв. В итоговой конфигурации токен хранится в секрете репозитория `GHCR_TOKEN` и передаётся в `docker login` через стандартный ввод. После повторного запуска публикация обоих образов завершилась успешно. Точную причину первоначального отказа установить не удалось.

<a id="run"></a>

## 4. Скачивание и проверка опубликованных образов

Команды рассчитаны на PowerShell и Docker Desktop в режиме Linux-контейнеров. Для запуска нужны свободный порт 8080 и свободные имена контейнеров. Устанавливать Java и Maven на компьютер не требуется.

### 4.1. Скачать оба образа

```powershell
docker pull ghcr.io/bz6/url-shortener-server:latest
docker pull ghcr.io/bz6/url-shortener-client:latest
docker images --filter "reference=ghcr.io/bz6/*"
```

Чтобы повторить проверку именно для коммита `a735400`, замените `latest` в командах скачивания и запуска на полный тег из раздела 3.

![Docker загрузил сервер и клиент из GHCR и показал оба образа в локальном списке](../screenshots/01-docker-pull.png)

*Рисунок 1. Оба образа скачаны из GHCR. Docker показывает размер 427 МБ для каждого.*

### 4.2. Запустить сервер

Общая сеть позволяет клиенту найти сервер по имени контейнера. Сеть создаётся один раз. Docker автоматически создаст том `shortener-data`, если он отсутствует.

```powershell
docker network create shortener-network
docker run -d --name shortener-server `
  --network shortener-network `
  -p 8080:8080 -v shortener-data:/app/data `
  ghcr.io/bz6/url-shortener-server:latest

docker ps --filter "name=shortener-server"
docker logs shortener-server
```

![Контейнер shortener-server в состоянии Up и журнал запуска HTTP-сервера](../screenshots/02-server-start.png)

*Рисунок 2. Сервер запущен из опубликованного образа. В журнале видна запись «Server started on port 8080».*

### 4.3. Проверить взаимодействие клиента и сервера

```powershell
docker run --rm -it --name shortener-client `
  --network shortener-network `
  ghcr.io/bz6/url-shortener-client:latest `
  http://shortener-server:8080
```

В консоли клиента выполните команды по очереди.

```text
help
create https://example.com 5
list
whoami
```

![Клиент показывает справку, создаёт ссылку и получает её в списке пользователя](../screenshots/03-client-test.png)

*Рисунок 3. После создания ссылки команда list вернула исходный адрес https://example.com и счётчик 0/5. Клиент успешно записал и прочитал данные через HTTP API сервера.*

Для выхода из клиента введите `exit`. Затем выполните в PowerShell `docker stop shortener-server`, чтобы сервер сохранил данные. Повторно запустить этот контейнер можно командой `docker start shortener-server`.

## 5. Код конфигурации проверенной сборки

### Dockerfile

```dockerfile
FROM maven:3.9-eclipse-temurin-11 AS build
WORKDIR /build
COPY pom.xml .
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp verify

FROM eclipse-temurin:11-jre AS runtime
WORKDIR /app
COPY --from=build /build/target/lib/ lib/

FROM runtime AS client
COPY --from=build /build/target/*-client.jar client.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "client.jar"]

FROM runtime AS server
COPY --from=build /build/target/*-server.jar server.jar
RUN mkdir /app/data && chown 10001:10001 /app/data
USER 10001:10001
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "server.jar"]
```

### .github/workflows/ci-cd.yml

```yaml
name: URL Shortener CI/CD

on:
  push:
    branches: [dev-tech-pipe]

permissions:
  contents: read

env:
  IMAGE_PREFIX: ghcr.io/bz6/url-shortener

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

  docker:
    needs: build
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    concurrency:
      group: ghcr-${{ github.ref }}
      cancel-in-progress: false
    steps:
      - uses: actions/checkout@v5
      - name: Build server and client images
        run: |
          for target in server client; do
            image="$IMAGE_PREFIX-$target"
            docker build --target "$target" \
              --label "org.opencontainers.image.source=$GITHUB_SERVER_URL/$GITHUB_REPOSITORY" \
              --label "org.opencontainers.image.revision=$GITHUB_SHA" \
              --tag "$image:sha-$GITHUB_SHA" --tag "$image:latest" .
          done
      - name: Sign in to GHCR
        env:
          GHCR_TOKEN: ${{ secrets.GHCR_TOKEN }}
        run: echo "$GHCR_TOKEN" | docker login ghcr.io -u "$GITHUB_ACTOR" --password-stdin
      - name: Publish both tags to GHCR
        run: |
          for tag in "sha-$GITHUB_SHA" latest; do
            for target in server client; do
              docker push "$IMAGE_PREFIX-$target:$tag"
            done
          done
```
