# TCP-фреймворк

Фреймворк принимает строковые JSON-сообщения по TCP и направляет их в методы Java-контроллеров. Он состоит из транспорта, реестра маршрутов, диспетчера и набора подключаемых интеграций. Общие типы ответа находятся в модуле `common`, поэтому при использовании исходников нужны оба модуля; отдельного опубликованного артефакта в проекте нет.

## Контроллеры и запуск

Внутри этого Gradle-проекта подключите `implementation(project(":tcp-framework"))`. Если приложение напрямую использует общие типы, например `Response`, добавьте также `implementation(project(":common"))`. Пример контроллера и точка входа:

```java
import annotations.Endpoint;
import annotations.PathVariable;
import annotations.RoutePrefix;
import core.Framework;
import enums.RequestMethod;

public class Example {
    @RoutePrefix(pathPattern = "/users")
    public static class UserController {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
        public String find(@PathVariable("id") Long id) {
            return "user=" + id;
        }
    }

    public static void main(String[] args) throws Exception {
        try (Framework framework = Framework.builder()
                .port(8080)
                .controller(new UserController())
                .build()) {
            framework.start();
        }
    }
}
```

`@RoutePrefix` задаёт общий префикс контроллера, `@Endpoint` — метод и шаблон пути. Поддерживаются `GET`, `POST`, `PUT`, `PATCH` и `DELETE`; это обозначения команд собственного протокола, а не реализация HTTP. Метод обработчика должен быть публичным. Ядру передаются готовые экземпляры контроллеров; `@TcpController` нужен интеграции для обнаружения Spring-бинов.

При `build()` фреймворк подготавливает методы и их аргументы, регистрирует маршруты и фиксирует дерево. Дублирующиеся маршруты и ряд ошибок в объявлениях приводят к ошибке сборки. Экземпляр builder рассчитан на одну сборку. `start()` блокирует вызывающий поток до закрытия сервера; для остановки из другого потока вызывается `close()`.

## Протокол и обработка запроса

Каждый запрос и ответ — одна строка JSON в UTF-8, завершённая переводом строки. Одно соединение может последовательно передавать несколько сообщений. Например:

```json
{"method":"GET","path":"/users/42?tag=java&tag=tcp","metadata":{"requestId":"7b4e14d3-077f-4e50-bd48-818ed477c029"}}
```

У запроса есть `method`, `path`, необязательные `body`, `token` и `metadata`. Query-строка передаётся внутри `path`. `body` — строка, содержащая JSON тела; токен передаётся без префикса `Bearer`. `metadata` — карта строковых значений, смысл которых определяет приложение. При отсутствии используется пустая карта. Например, тело объекта в запросе выглядит так:

```json
{"method":"POST","path":"/users","body":"{\"name\":\"Анна\"}"}
```

Ответ содержит `status`, `message` и `body`. Обычное значение обработчика становится телом ответа `200`, `null` даёт `204`; для собственного статуса метод может вернуть `crm.common.protocol.Response`. Некорректный запрос получает `400`, ненайденный маршрут — `404`, необработанная ошибка — `500` без подробностей внутреннего исключения.

Путь разбивается на сегменты. Поиск сначала рассматривает статический сегмент, затем подходящие типизированные параметры и в конце строковый параметр. При неудаче поиск может вернуться к другой ветви. Завершающий `/` удаляется, пустые промежуточные сегменты и пробелы в сегментах отклоняются.

- `@PathVariable("id")` получает и преобразует сегмент пути. Имя можно опустить, если класс скомпилирован с `-parameters`.
- `@RequestParam(name = "tag") List<String> tags` получает все значения query. Для скаляра при повторении используется первое значение. Имя query-параметра задаётся явно. Отсутствующий необязательный параметр без `defaultValue` даёт `null`; значение по умолчанию делает параметр необязательным. Для `List` нужен конкретный тип элемента.
- `@RequestBody` десериализует строку тела через Jackson с учётом типа параметра.
- `RequestContext` даёт доступ к исходному запросу, параметрам и найденному маршруту.

Для стандартных преобразований предусмотрены `String`, `Integer`, `Long`, `Float`, `Double` и соответствующие примитивные числовые типы. Для других типов можно зарегистрировать `pathVariableProcessor(Type.class, processor)` или `valueParser(Type.class, parser)`, либо указать класс через `@ProcessedBy`. Процессору из аннотации нужен доступный конструктор без аргументов; общие экземпляры не должны хранить состояние конкретного запроса.

## Расширение и интеграции

Builder принимает `middleware`, `argumentResolver`, `argumentValidator`, `exceptionMapper`, `controllerMethodValidator` и `controllerProvider`. `FrameworkPlugin` объединяет регистрацию нескольких расширений. Middleware вызываются в порядке регистрации и могут передать управление дальше через `chain`; приложение может обработать исключения с помощью `ExceptionMapper`. Через `objectMapper(...)` передаётся настроенный Jackson `ObjectMapper`.

**Spring IoC.** `SpringPlugin` находит Spring-бины с `@TcpController` и предоставляет их фреймворку. Аннотация не является Spring-стереотипом: бин нужно зарегистрировать отдельно. Жизненным циклом контекста управляет приложение.

```java
try (var context = new AnnotationConfigApplicationContext(AppConfig.class);
     var framework = Framework.builder()
             .plugin(new SpringPlugin(context))
             .build()) {
    framework.start();
}
```

Для ленивого бина, объявленного с возвращаемым типом интерфейса, аннотация только на классе реализации может остаться недоступной до создания бина. В этом случае аннотация должна быть доступна на объявленном типе либо контроллер нужно предоставить явно через `ControllerProvider`.

**Spring Security.** Приложение создаёт `AuthenticationManager` и настраивает проверку JWT. `SpringSecurityPlugin` передаёт ему токен; подпись и claims проверяет настроенный приложением Spring Security. Требуемые зависимости должны быть доступны во время выполнения.

```java
Framework.builder()
        .plugin(new SpringPlugin(context))
        .plugin(new SpringSecurityPlugin(authenticationManager))
        .build();
```

При подключённой интеграции маршруты защищены по умолчанию; `@PublicRoute` открывает маршрут, `@Auth("sub")` получает claim проверенного JWT. Для `@PreAuthorize` приложение включает Spring Method Security и предоставляет подходящий AOP-прокси. `@PublicRoute` не отменяет проверку `@PreAuthorize`. Без плагина безопасности ядро не проверяет токен и не применяет аннотации Spring Security.

**Jakarta Bean Validation.** Приложение предоставляет валидатор и управляет жизненным циклом его фабрики:

```java
try (var factory = Validation.buildDefaultValidatorFactory();
     var framework = Framework.builder()
             .plugin(new JakartaValidationPlugin(factory.getValidator()))
             .controller(new UserController())
             .build()) {
    framework.start();
}
```

Плагин проверяет аргументы с `@Valid`, в том числе DTO из `@RequestBody`. При нарушении возвращается `400` с описанием ограничений без содержимого проверяемого поля. Без подключённого плагина наличие `@Valid` само по себе проверку не запускает.

Конфигурация всех трёх интеграций в работающем приложении находится в [`FrameworkConfig`](../server/src/main/java/crm/server/config/FrameworkConfig.java).

## Ограничения

Сокет слушает только loopback, TLS нет. Адрес, пул потоков и тайм-ауты сокетов через builder не настраиваются; используется `newCachedThreadPool()`. Протокол не ограничивает размер строки сообщения. Это нужно учитывать при дальнейшем развитии транспорта и перед использованием вне локального окружения.

В корне репозитория описаны [состав проекта и запуск примера](../README.md). Для проверки фреймворка выполните из корня `.\gradlew.bat :tcp-framework:test` или `./gradlew :tcp-framework:test`.
