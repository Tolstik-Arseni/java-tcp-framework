import core.Framework;
import org.junit.jupiter.api.Test;

import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParameterNameTest {
    @Test
    void rejectsImplicitNameWhenClassWasCompiledWithoutParameters() throws Exception {
        Path directory = Files.createTempDirectory(Path.of("build"), "no-parameter-names-");
        Path source = directory.resolve("ControllerWithoutNames.java");
        Files.writeString(source, """
                import annotations.Endpoint;
                import annotations.PathVariable;
                import enums.RequestMethod;
                public class ControllerWithoutNames {
                    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
                    public String get(@PathVariable String id) { return id; }
                }
                """, StandardCharsets.UTF_8);
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler);
        String frameworkClasses = Path.of(Framework.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        int result = compiler.run(null, null, null, "-proc:none", "-encoding", "UTF-8", "-classpath", frameworkClasses,
                "-d", directory.toString(), source.toString());
        assertTrue(result == 0);

        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{directory.toUri().toURL()}, getClass().getClassLoader())) {
            Object controller = loader.loadClass("ControllerWithoutNames").getDeclaredConstructor().newInstance();
            RuntimeException error = assertThrows(RuntimeException.class, () -> Framework.builder().controller(controller).build());
            assertTrue(error.getMessage().contains("-parameters"));
        }
    }
}
