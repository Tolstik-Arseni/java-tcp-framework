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

Каждый запрос и ответ — отдельная строка JSON в UTF-8. Поля запроса: `method`, `path`, `body`, `token`; query передаётся в `path`. Поле `body` — строка с JSON тела, а `token` содержит сам токен, без префикса Bearer. Пример:

Необязательное поле `metadata` содержит строковые пары имя–значение, доступные приложению через `RequestContext.getRequestFrame().metadata()`. При отсутствии поля используется пустая неизменяемая карта; назначение отдельных метаданных определяется приложением.

```json
{"method":"GET","path":"/users/42?tag=java&tag=tcp"}
```

Поля ответа: `status`, `message`, `body`. Несколько строк можно передать в одном соединении.

`@RequestParam(name = "tag") List<String> tags` получает все значения query. Для скалярного аргумента при повторении используется первое значение. Пустое значение отличается от отсутствующего; необязательный отсутствующий параметр без `defaultValue` разрешается в `null`. Значение по умолчанию делает параметр необязательным. Поддерживаются списки с конкретным типом элемента; необобщённые, вложенные и неразрешимые обобщённые списки отклоняются при запуске. Для пользовательского query-преобразователя используется `@ProcessedBy` или регистрация экземпляра через `valueParser(Type.class, parser)`.

Имя `@PathVariable` можно не указывать, если класс контроллера скомпилирован с `-parameters`; иначе имя необходимо указать явно. Оконечные `/` удаляются, пустые промежуточные сегменты и пробелы в сегментах отклоняются.

## Spring IoC

`@TcpController` не является Spring-стереотипом. Контроллер необходимо самостоятельно зарегистрировать как Spring-бин, например через `@Bean`. Контекст создаёт и закрывает приложение.

Для ленивого `@Bean`, объявленного с возвращаемым типом интерфейса, если `@TcpController` присутствует только на классе реализации, автоматическое обнаружение может пропустить бин: до его создания исходный класс контейнеру неизвестен. Для такого случая аннотация должна быть доступна на объявленном типе либо контроллер следует предоставить явно через `ControllerProvider`.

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

Если интеграция безопасности не подключена, ядро не проверяет аннотации Spring Security и не применяет их защиту. За подключение и настройку интеграции отвечает приложение.

## Jakarta Bean Validation

Проверки аргументов подключаются явно. Приложение предоставляет провайдер Bean Validation и управляет жизненным циклом `ValidatorFactory`:

```java
try (var factory = Validation.buildDefaultValidatorFactory();
     var framework = Framework.builder()
             .plugin(new JakartaValidationPlugin(factory.getValidator()))
             .controller(new UserController())
             .build()) {
    framework.start();
}
```

Плагин подготавливает проверку для аргументов с `@Valid`, в том числе DTO из `@RequestBody`. При нарушении ограничений возвращается ответ 400 с путём поля, названием ограничения и его числовыми параметрами, без содержимого проверяемого поля. Например: `Ошибки валидации: name: не выполнено ограничение Size (max=6, min=3)`. Для элементов `Iterable` в путь добавляется индекс: `[0].name`; значения ключей Map заменяются на `[*]`. Неинтерполируемый текст `message`, явно заданный в аннотации ограничения, также добавляется к ошибке; шаблоны с `{...}` или `$` не раскрываются, поскольку могут содержать значение поля. Без плагина валидация не выполняется; само наличие `@Valid` не включает её автоматически. При необходимости другие проверки аргументов регистрируются через `argumentValidator(...)`.

## Проверка

Из корня Gradle-проекта: `gradlew.bat :tcp-framework:test`. Если тестовый процесс Gradle не загружает классы из пути с кириллицей, необходимо устранить проблему окружения или выполнить те же тесты через JUnit Platform с корректным classpath; компиляция тестов сама по себе не означает успешного выполнения.

На Windows с поддержкой коротких имён для обхода проблемы пути можно запустить из папки модуля:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-tests-windows.ps1
```

Скрипт передаёт тестовому процессу короткий путь Windows и не меняет общие настройки Gradle.
