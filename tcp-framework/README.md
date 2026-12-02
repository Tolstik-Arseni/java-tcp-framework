# TCP framework

Фреймворк регистрирует контроллеры при сборке, подготавливает аргументы методов и ищет маршруты в дереве. Сервер слушает только loopback; TLS не включён.

## Без Spring

```java
@RoutePrefix(pathPattern = "/users")
public class UserController {
    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
    public String find(@PathVariable("id") Long id) {
        return "user=" + id;
    }
}

try (Framework framework = Framework.builder()
        .port(8080)
        .controller(new UserController())
        .build()) {
    framework.start();
}
```

`start()` блокирует вызывающий поток до закрытия сервера. Для остановки из другого потока вызывается `close()`. Builder используется для одной сборки.

Для собственного `PathVariableProcessor` можно зарегистрировать экземпляр по умолчанию для нестандартного типа через `pathVariableProcessor(Type.class, processor)` или указать класс через `@ProcessedBy`. Процессор, указанный аннотацией, должен иметь доступный конструктор без аргументов. Общие процессоры не должны хранить состояние запроса.

## Протокол

Каждый запрос и ответ — отдельная строка JSON в UTF-8. Поля запроса: `method`, `path`, `query`, `body`, `token`. Поле `body` — строка с JSON тела, а `token` содержит сам токен, без префикса Bearer. Пример:

```json
{"method":"GET","path":"/users/42"}
```

Поля ответа: `status`, `message`, `body`. Несколько строк можно передать в одном соединении.

## Spring IoC

`@TcpController` не является Spring-стереотипом. Контроллер необходимо самостоятельно зарегистрировать как Spring-бин, например через `@Bean`. Контекст создаёт и закрывает приложение.

```java
try (var context = new AnnotationConfigApplicationContext(AppConfig.class);
     var framework = Framework.builder()
             .plugin(new SpringPlugin(context))
             .build()) {
    framework.start();
}
```

## Spring Security

Приложение создаёт и настраивает `AuthenticationManager`, включая `JwtAuthenticationProvider`, `JwtDecoder`, алгоритмы и проверки claims. Фреймворк передаёт ему токен и не проверяет подпись самостоятельно. Требуемые зависимости Spring Security приложение добавляет в runtime.

```java
Framework framework = Framework.builder()
        .plugin(new SpringPlugin(context))
        .plugin(new SpringSecurityPlugin(authenticationManager))
        .build();
```

При подключённой интеграции маршруты защищены по умолчанию; `@PublicRoute` обозначает публичный маршрут. `@Auth("sub")` получает claim проверенного JWT. Для `@PreAuthorize` приложение включает Spring Method Security и передаёт контроллер через подходящий AOP-прокси. Публичный маршрут не отключает защиту `@PreAuthorize`.

## Проверка

Из корня Gradle-проекта: `gradlew.bat :tcp-framework:test`. Если тестовый процесс Gradle не загружает классы из пути с кириллицей, необходимо устранить проблему окружения или выполнить те же тесты через JUnit Platform с корректным classpath; компиляция тестов сама по себе не означает успешного выполнения.

На Windows с поддержкой коротких имён для обхода проблемы пути можно запустить из папки модуля:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-tests-windows.ps1
```

Скрипт передаёт тестовому процессу короткий путь Windows и не меняет общие настройки Gradle.
