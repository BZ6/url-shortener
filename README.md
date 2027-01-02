# URL Shortener · от проверки кода до деплоя на VPS

## 1. Проект и результаты проверок

[URL Shortener](https://github.com/BZ6/url-shortener/tree/dev-tech-pipe) — сервис на Java 11 с HTTP-сервером и консольным клиентом. Пользователь создаёт короткую ссылку, задаёт лимит переходов и получает список своих ссылок. Сервер хранит данные в памяти и сохраняет их в JSON при штатной остановке.

[Workflow ci-cd.yml](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/.github/workflows/ci-cd.yml) запускается при каждом `push` в ветку `dev-tech-pipe`. Три независимые проверки безопасности выполняются параллельно. Если хотя бы одна из них завершается ошибкой, сборка и последующие этапы пропускаются.

| Задача и журнал | Что проверяется | Результат |
| --- | --- | --- |
| [Semgrep](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165081702487) | SAST исходников Java по правилам `p/java`. Блокирующие уровни — HIGH, CRITICAL и ERROR. | Пройдена |
| [Trivy](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165081702774) | SCA прямых и транзитивных зависимостей Maven. HIGH и CRITICAL блокируют сборку. | Пройдена |
| [Gitleaks](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165081702728) | Поиск секретов в отправленных изменениях. Любая находка блокирует сборку. | Пройдена |
| [build](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165081836276) | Spotless, компиляция, модульные и интеграционные тесты, упаковка JAR. | Пройдена |
| [docker](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165081965680) | Сборка клиента и сервера, E2E через HTTP, публикация в GHCR. | Пройдена |
| [deploy](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165082281689) | Деплой сервера через Ansible по SSH и проверка API на VPS. | Пройдена |

### Тестирование и отчёты

В задаче `build` шаги `actions/checkout` и `actions/setup-java` получают код и настраивают Temurin 11 с кэшем Maven. Набор из 28 тестов охватывает логику ссылок, JSON, файловое хранилище и взаимодействие клиента с HTTP-сервером.

Отдельный [LinkListE2E](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/src/test/java/shortener/LinkListE2E.java) создаёт две ссылки одного владельца и одну другого. Через `POST /list` тест получает ссылки первого владельца и сверяет точный набор кодов и адресов. Ошибка теста блокирует публикацию образов.

В [артефактах запуска](https://github.com/BZ6/url-shortener/actions/runs/53305824044) доступны `dependency-scan`, `junit-reports`, `e2e-reports` и `url-shortener`. Шаги сохранения XML-отчётов выполняются и при ошибке тестов.

## 2. Сборка и публикация образов

[Dockerfile](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/Dockerfile) использует многоэтапную сборку. Maven и JDK 11 собирают проект. В финальные образы попадают JRE 11, библиотека Gson и JAR нужного компонента. Сервер запускается командой `java -jar server.jar`, клиент — `java -jar client.jar`.

Этап `e2e` запускает сервер с JRE и файлами из `server-runtime` внутри BuildKit. Этап `e2e-reports` экспортирует XML и код завершения. Так отчёт можно получить даже при падении теста. Запуск финального контейнера дополнительно проверяется на VPS.

GHCR выбран за интеграцию с GitHub и возможность скачивать публичные образы без авторизации. Docker CLI присваивает каждому образу теги `latest` и `sha-<полный SHA>`. После E2E отдельный шаг публикует оба тега. Для деплоя используется SHA, чтобы последующее обновление `latest` не изменило выбранную версию.

- [Сервер](https://github.com/users/BZ6/packages/container/package/url-shortener-server) — `ghcr.io/bz6/url-shortener-server`
- [Клиент](https://github.com/users/BZ6/packages/container/package/url-shortener-client) — `ghcr.io/bz6/url-shortener-client`
- Проверенный тег — `sha-24764639bcdf9376024c81e27b51676847836590`

### Как запустить проверенную версию локально

Команды для Bash на машине с Docker и свободным портом 8080. Используется отдельная сеть и тестовый том. В клиенте выполните `create https://example.com 5`, затем `list` и `exit`.

```bash
tag=sha-24764639bcdf9376024c81e27b51676847836590
repo=ghcr.io/bz6/url-shortener
docker pull "$repo-server:$tag"
docker pull "$repo-client:$tag"
docker network create hw3-demo
docker run -d --name hw3-server --network hw3-demo \
  -p 127.0.0.1:8080:8080 -v hw3-data:/app/data "$repo-server:$tag"
docker run --rm -it --network hw3-demo "$repo-client:$tag" http://hw3-server:8080
```

### Условия деплоя

После успешной публикации задача `deploy` выполняется при `DEPLOY_ENABLED=true`. Группа `shortener-vps` исключает одновременное обновление сервера двумя задачами. На VPS нужны Docker Engine, Python 3 и SSH-пользователь с правами для `become`. GitHub Actions передаёт адрес, пользователя, ключ и проверенный ключ хоста через Secrets. Учётные данные GHCR также хранятся в Secrets.

## 3. Развёртывание и проверка на VPS

Action `dawidd6/action-ansible-playbook` запускает [deploy.yml](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/ansible/deploy.yml) с [inventory.yml](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/ansible/inventory.yml). Ansible скачивает серверный образ перед остановкой старой версии. Том `shortener-data` подключён к `/app/data`. API слушает порт 8080 на локальном интерфейсе VPS.

![Контейнер shortener-server со статусом Up и тегом коммита](screenshots/Снимок%20экрана%202027-01-02%20165546.png)

*Рисунок 1. На VPS запущен образ с SHA проверенного коммита.*

![Журнал сервера с ответом 200 на запрос списка ссылок](screenshots/Снимок%20экрана%202027-01-02%20165604.png)

*Рисунок 2. Сервер запущен на порту 8080. Запрос списка ссылок выполнен успешно.*

[Контрольная проверка](https://github.com/BZ6/url-shortener/blob/24764639bcdf9376024c81e27b51676847836590/ansible/check-api.yml) требует HTTP 200 и массив `links` в JSON. Дополнительно на VPS выполнен запрос создания ссылки. Ниже приведены команда и фрагмент фактического ответа без идентификатора владельца.

```bash
curl -fsS http://127.0.0.1:8080/create -H 'Content-Type: application/json' \
  -d '{"url":"https://example.com","limit":5}'
```

```json
{"code":"JvOWJx","url":"https://example.com","clicks":0,"maxClicks":5}
```

## 4. Идемпотентность и откат

Для проверки повторно запущена только задача деплоя с тем же SHA. В обоих случаях API вернул HTTP 200. При повторной проверке Ansible сохранил действующий контейнер.

| Запуск Ansible | ok | changed | unreachable | failed | rescued |
| --- | ---: | ---: | ---: | ---: | ---: |
| [Первичный деплой](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165082281689) | 15 | 3 | 0 | 0 | 0 |
| [Повторный деплой](https://github.com/BZ6/url-shortener/actions/runs/53305824044/job/165085975787) | 10 | **0** | 0 | 0 | 0 |

![Успешная повторная проверка API и итог Ansible с changed=0](screenshots/Снимок%20экрана%202027-01-02%20170205.png)

*Рисунок 3. Повторный запуск deploy. Ansible пропустил замену контейнера и проверил API.*

### Восстановление при ошибке

При обновлении Playbook сохраняет старый контейнер и копию `links.json`. При ошибке запуска или проверки API он восстанавливает данные и предыдущий контейнер, проверяет API и сообщает об ошибке деплоя. Откат проверен локально с имитацией Docker и HTTP API. На VPS аварийный сценарий не воспроизводился.
