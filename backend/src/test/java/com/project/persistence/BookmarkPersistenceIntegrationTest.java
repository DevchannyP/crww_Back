package com.project.persistence;

import com.project.ProjectApplication;
import com.project.modules.automation.adapter.persistence.BookmarkEntity;
import com.project.modules.automation.adapter.persistence.BookmarkJpaRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

class BookmarkPersistenceIntegrationTest {

  private ConfigurableApplicationContext startContextWithDb(String dbPath) throws Exception {
    Files.createDirectories(Path.of(dbPath).getParent());
    System.setProperty("server.port", "0");
    Map<String, Object> props = new HashMap<>();
    props.put("spring.datasource.url", "jdbc:h2:file:" + dbPath + ";DB_CLOSE_DELAY=-1");
    props.put("spring.datasource.driverClassName", "org.h2.Driver");
    props.put("spring.datasource.username", "sa");
    props.put("spring.datasource.password", "");
    props.put("spring.jpa.hibernate.ddl-auto", "update");
    props.put("spring.main.web-application-type", "servlet");
    props.put("spring.jpa.open-in-view", "false");
    SpringApplication app = new SpringApplication(ProjectApplication.class);
    app.setDefaultProperties(props);
    return app.run();
  }

  @Test
  void bookmarksPersistAcrossContextRestart() throws Exception {
    String dbFile = Path.of("build", "testdb", "bookmark-persist").toAbsolutePath().toString();

    Long savedId;
    String userId = "user-test-" + System.nanoTime();
    try (ConfigurableApplicationContext ctx1 = startContextWithDb(dbFile)) {
      BookmarkJpaRepository repo = ctx1.getBean(BookmarkJpaRepository.class);
      BookmarkEntity e = new BookmarkEntity(123L, userId);
      e.setNotes("n");
      e.setCategory("cat");
      e.setPriority(5);
      e.setIsActive(true);
      savedId = repo.save(e).getId();
      Assertions.assertNotNull(savedId);
    }

    try (ConfigurableApplicationContext ctx2 = startContextWithDb(dbFile)) {
      BookmarkJpaRepository repo = ctx2.getBean(BookmarkJpaRepository.class);
      var list = repo.findByUserIdAndIsActiveTrueOrderByPriorityDescCreatedAtDesc(userId);
      Assertions.assertFalse(list.isEmpty());
      Assertions.assertTrue(list.stream().anyMatch(b -> savedId.equals(b.getId())));
    }
  }
}
