# CRM-система — инфраструктура этапа 1

В каталоге находится многомодульный Gradle-проект; серверная часть находится в разработке. Сервер — единое приложение; предметные области размещаются в пакетах. Собственная маршрутизация TCP-команд относится к модулю `tcp-framework`, создание компонентов, транзакции и планирование — к Spring. Настроены компоненты доступа к данным; точка входа сервера, сетевой сервер и интерфейс ещё не реализованы.

## Открытие в IntelliJ IDEA на Windows

1. Установите JDK 21 и IntelliJ IDEA. Выберите **File → Open**, укажите папку `crm-system` с `settings.gradle.kts` и согласитесь открыть её как проект Gradle (Trust Project, если появится запрос). Дождитесь загрузки Wrapper, зависимостей и окончания Gradle Sync; потребуется доступ в интернет.
2. В **File → Project Structure → Project** выберите Project SDK: установленный JDK 21, язык — 21. В **Settings → Build, Execution, Deployment → Build Tools → Gradle** выберите Gradle JVM: тот же JDK 21 и использование Gradle Wrapper. При необходимости повторите синхронизацию кнопкой Reload All Gradle Projects в окне Gradle.
3. В окне Gradle проверьте подпроекты `common`, `tcp-framework`, `server`, `client`. В представлении Project проверьте, что `src/main/java` и `src/test/java` распознаны как исходные и тестовые каталоги, а `src/main/resources` и `src/test/resources` — как ресурсы и тестовые ресурсы. При проблеме перезагрузите Gradle-проект.
4. Для Lombok включите **Settings → Build, Execution, Deployment → Compiler → Annotation Processors → Enable annotation processing**; если подсказки IDE отсутствуют, установите или включите поддержку Lombok в вашей версии IDEA. Gradle уже настроен на annotation processor.

Gradle-модуль — единица сборки со своим `build.gradle.kts` и зависимостями; Java-пакет — пространство имён и расположение классов внутри исходных каталогов модуля. Функциональные области сервера — пакеты, а не отдельные приложения.

## Куда помещать файлы

В каждом модуле `src/main/java` содержит Java-пакеты и классы, `src/main/resources` — ресурсы приложения, `src/test/java` — тесты, `src/test/resources` — данные тестов. Создавайте пакет в IDEA через правую кнопку на `src/main/java` → **New → Package**, затем класс через **New → Java Class**. Тестовые пакеты создаются аналогично под `src/test/java`.

- `common/src/main/java/crm/common/dto` и `protocol`: только общие DTO и контракты.
- `tcp-framework/src/main/java`: исходники собственного TCP-фреймворка, с их реальной структурой пакетов.
- `server/src/main/java/crm/server`: пакеты `config`, `auth`, `lead`, `customer`, `deal`, `task`, `interaction`, `notification`, `analytics`, `security`, `persistence`.
- `client/src/main/java/crm/client`: `screen`, `controller`, `navigation`, `network`; FXML, CSS и изображения — соответственно в `client/src/main/resources/fxml`, `css`, `images`.

`.gitkeep` сохраняет пустые каталоги; при добавлении файлов его можно удалить. Для общей библиотеки используется `java-library`; `tcp-framework` зависит от `common`, сервер — от обоих, клиент — только от `common`. Зависимости объявляются в `build.gradle.kts` соответствующего модуля через каталог версий `gradle/libs.versions.toml`; после изменения выполните Reload All Gradle Projects. Используйте `implementation` для внутренних зависимостей, `api` для типов, являющихся частью открытого API библиотеки; для процессоров аннотаций используйте `annotationProcessor`, для зависимостей только времени выполнения — `runtimeOnly`.

## Перенос TCP-фреймворка

Пример: существующий файл `старый-проект/src/main/java/org/example/net/Router.java` содержит строку `package org.example.net;`. Его место здесь — `tcp-framework/src/main/java/org/example/net/Router.java`. В IDEA откройте исходный проект или найдите файл в проводнике; в целевом проекте в окне Project раскройте `tcp-framework/src/main/java`, создайте пакет `org.example.net` через **New → Package**, затем скопируйте `Router.java` в этот пакет. Скопируйте остальные связанные исходники и ресурсы в соответствующие каталоги, сохраняя структуру пакетов. Проверьте импорты и добавьте действительно необходимые зависимости в `tcp-framework/build.gradle.kts`, затем обновите Gradle. Исходный код фреймворка дорабатывается отдельно.

Если путь соответствует существующему `package`, объявление менять не нужно. Если сознательно переименовываете пакет, используйте **Refactor → Rename/Move** в IDEA и проверьте все импорты и ссылки. Не переносите файл в `crm.tcp-framework`: дефис недопустим в имени Java-пакета. Не подменяйте маршрутизацию TCP средствами MVC; собственный DI-контейнер не используется.

## PostgreSQL и настройки

`config/server.properties.example` и `config/client.properties.example` — шаблоны. Локальные файлы в `config` исключены из Git. В `config/server.local.properties` укажите `db.url`, `db.username`, `db.password`, `db.driver` и `db.pool.maximumSize`; пароль и ключи не добавляйте в Git. `PersistenceConfig` читает файл при регистрации в Spring Context и настраивает HikariCP, Hibernate и Spring Data JPA. Файл по умолчанию ищется относительно рабочего каталога приложения (`config/server.local.properties`); задача `:server:run` использует корень проекта как рабочий каталог. Для другого пути передайте JVM-параметр `-Dcrm.config=C:/path/server.local.properties`. Системные свойства имеют приоритет над одноимёнными значениями файла.

Параметр `hibernate.hbm2ddl.auto=validate` проверяет схему при создании EntityManagerFactory и не создаёт таблицы. Скрипт `server/src/main/resources/db/schema.sql` содержит таблицы реализуемого пакета сделок и минимально необходимых связанных объектов. Он рассчитан на однократное выполнение в **пустой схеме** PostgreSQL и не обновляет существующие таблицы. Базу, пользователя и схему необходимо подготовить отдельно; перед применением скрипта проверьте настройки подключения. `hibernate.show_sql` управляет выводом SQL. Остальные серверные параметры и настройки клиента пока не загружаются. Точка входа и общий контекст сервера ещё не реализованы: для работы необходимо включить `crm.server.config.PersistenceConfig` в единый контекст сервера. Настройка не доказывает успешного подключения к вашей базе.

Интеграционные тесты PostgreSQL выполняются только при наличии `CRM_TEST_DB_URL`, `CRM_TEST_DB_USERNAME` и `CRM_TEST_DB_PASSWORD`. Указывайте отдельную тестовую базу: тесты создают случайную схему, применяют к ней `db/schema.sql` и удаляют эту схему после выполнения. Без переменных тесты пропускаются. Незавершённый TCP-фреймворк может препятствовать запуску задач основного проекта.

Пакет `deal` находится в разработке. Сервис проверяет пользователя, полученного из Spring Security Context, и его права на сделку; создание этого контекста после проверки JWT и сессии ещё не реализовано. Переходы в `NEGOTIATION` и `WON` временно блокируются до согласования проверки актуальности подтверждений изменённого предложения. Объявленный TCP-контроллер зависит от незавершённых регистрации маршрутов, парсинга UUID, валидации и обработки ошибок фреймворка и пока не проверен сквозным запуском.

## Команды и запуск

В терминале Windows из папки `crm-system`:

```powershell
.\\gradlew.bat --version
.\\gradlew.bat projects
.\\gradlew.bat javaToolchains
.\\gradlew.bat build
.\\gradlew.bat :server:dependencies --configuration runtimeClasspath
.\\gradlew.bat :client:dependencies --configuration runtimeClasspath
```

`build` компилирует имеющиеся исходники и запускает имеющиеся тесты; незавершённые исходники фреймворка могут мешать полной сборке. В окне Gradle задачи `server → application → run` и `client → application → run` появятся после синхронизации. После создания точек входа `crm.server.ServerApplication` и `crm.client.ClientApplication` и необходимой реализации их можно запустить отдельно также командами `.\\gradlew.bat :server:run` и `.\\gradlew.bat :client:run`. До этого запуск ожидаемо завершается ошибкой отсутствующего класса. Задачи дистрибутива предоставляет плагин application; сами приложения пока не готовы к запуску. JavaFX загружается Gradle-плагином с нативными библиотеками для платформы, ручная установка SDK в проект не нужна.

## Выбор версий

Точные прямые версии указаны в `gradle/libs.versions.toml`, версия Gradle — в `gradle/wrapper/gradle-wrapper.properties`. JavaFX 21 выбран вместо 24, поскольку [JavaFX 24 требует JDK 22](https://openjfx.io/highlights/24/), а проект использует JDK 21. [Spring 7 поддерживает Hibernate ORM 7](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/hibernate/package-summary.html); [Hibernate ORM 7.1](https://hibernate.org/orm/releases/7.1/) совместим с Java 21 и Persistence 3.2, а [Hibernate Validator 9.0](https://hibernate.org/community/integrations/) — с Validation 3.1. Для стандартной интерполяции сообщений валидатора включена реализация Jakarta EL. Security core, crypto и JOSE используются без веб-стека; реализация RS256, настройка аутентификации и авторизации будут выполняться в коде приложения.

Spring Data JPA 4.0.1 использует Spring Framework 7.0.2; Hibernate ORM 7.1.11.Final соответствует версии в метаданных Spring Data JPA. HikariCP 7.0.2 управляет пулом соединений. Репозитории и сущности сканируются внутри `crm.server`.
