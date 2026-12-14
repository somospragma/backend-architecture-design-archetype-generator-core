package com.pragma.archetype.infrastructure.adapter.out.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Templates can come from any repository configured in .cleanarch.yml, so they
 * must not be able to run code on the machine that generates the project.
 */
@DisplayName("FreemarkerTemplateRepository sandbox")
class FreemarkerTemplateRepositorySandboxTest {

  @TempDir
  Path tempDir;

  @Test
  @DisplayName("rejects ?new, so a template cannot run OS commands")
  void rejectsNewBuiltin() throws IOException {
    Path marker = tempDir.resolve("pwned");
    Files.writeString(tempDir.resolve("evil.ftl"),
        "<#assign ex = \"freemarker.template.utility.Execute\"?new()>${ex(\"touch " + marker + "\")}");
    FreemarkerTemplateRepository repository = new FreemarkerTemplateRepository(tempDir);

    Map<String, Object> context = Map.of();
    assertThrows(RuntimeException.class, () -> repository.processTemplate("evil.ftl", context));
    assertFalse(Files.exists(marker), "the template must not have run the command");
  }

  @Test
  @DisplayName("rejects ?new from inline templates too")
  void rejectsNewBuiltinInline() throws IOException {
    Files.writeString(tempDir.resolve("ok.ftl"), "ok");
    FreemarkerTemplateRepository repository = new FreemarkerTemplateRepository(tempDir);

    Map<String, Object> context = Map.of();
    assertThrows(RuntimeException.class, () -> repository.processInlineTemplate(
        "<#assign o = \"freemarker.template.utility.ObjectConstructor\"?new()>${o(\"java.io.File\", \"x\")}",
        context));
  }

  @Test
  @DisplayName("still renders regular templates")
  void rendersRegularTemplates() throws IOException {
    Files.writeString(tempDir.resolve("hello.ftl"), "Hello ${name}!");
    FreemarkerTemplateRepository repository = new FreemarkerTemplateRepository(tempDir);

    assertEquals("Hello World!", repository.processTemplate("hello.ftl", Map.of("name", "World")));
  }
}
