package com.student.management.students;

import org.hibernate.SessionFactory;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import jakarta.persistence.Entity;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs migration V7 on a temporary in-memory H2 database and lets Hibernate validate the Student Directory
 * entities against it, the same check production does at startup (ddl-auto=validate).
 * H2 stores TEXT as a large object, so TEXT columns are read as long VARCHAR here; the real PostgreSQL
 * run of the same script is checked separately.
 */
class StudentSchemaMigrationTest {

    private static final String ENTITY_PACKAGE = "com.student.management.students.entity";

    /**
     * Creates the stub parent tables and applies V7. The returned connection must stay open while the test runs:
     * H2 binds "IN (...)" check constraints to the session that created them.
     */
    private static Connection createDatabase(String name) throws Exception {
        Connection c = connect(name);
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE organizations (id BIGSERIAL PRIMARY KEY, name VARCHAR(150))");
            s.execute("CREATE TABLE users (id BIGSERIAL PRIMARY KEY, username VARCHAR(100))");
        }
        runMigration(c);
        return c;
    }

    private static Connection connect(String name) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
    }

    private static void runMigration(Connection c) throws Exception {
        String sql = new String(new ClassPathResource("db/migration/V7__student_directory.sql")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .replaceAll("(?<!')\\bTEXT\\b(?!')", "VARCHAR(100000)");
        ScriptUtils.executeSqlScript(c, new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V10__school_class_defaults.sql"));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V11__student_guardian_relationships.sql"));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V12__student_documents.sql"));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V13__student_field_settings.sql"));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V14__student_lookup_defaults.sql"));
        ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V15__student_entry_drafts.sql"));
    }

    private static SessionFactory validatingSessionFactory(String dbName) {
        return validatingSessionFactory("jdbc:h2:mem:" + dbName + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
    }

    private static SessionFactory validatingSessionFactory(String url, String user, String password) {
        return validatingSessionFactory(url, user, password, ENTITY_PACKAGE, 23);
    }

    private static SessionFactory validatingSessionFactory(String url, String user, String password,
                                                           String entityPackage, int expectedEntities) {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", url)
                .applySetting("hibernate.connection.username", user)
                .applySetting("hibernate.connection.password", password)
                .applySetting("hibernate.hbm2ddl.auto", "validate")
                .build();
        MetadataSources sources = new MetadataSources(registry);
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return true;
            }
        };
        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
        scanner.findCandidateComponents(entityPackage).forEach(def -> {
            try {
                sources.addAnnotatedClass(Class.forName(def.getBeanClassName()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });
        Metadata metadata = sources.buildMetadata();
        if (expectedEntities > 0) {
            assertEquals(expectedEntities, metadata.getEntityBindings().size(), "one entity per sd_ table");
        }
        return metadata.buildSessionFactory();
    }

    @Test
    void entitiesMatchTheMigration() throws Exception {
        try (Connection ignored = createDatabase("sd_validate_ok");
             SessionFactory factory = validatingSessionFactory("sd_validate_ok")) {
            assertNotNull(factory);
        }
    }

    /**
     * Optional, off by default: validates the entities against a PostgreSQL that already has the migrations applied.
     * Only for a local temporary PostgreSQL (for example an in-memory PGlite served on 127.0.0.1), never a shared one.
     * Run with -Dsd.pg.url=jdbc:postgresql://127.0.0.1:PORT/postgres?prepareThreshold=0
     */
    @Test
    @EnabledIfSystemProperty(named = "sd.pg.url", matches = "jdbc:postgresql://(127\\.0\\.0\\.1|localhost):.*")
    void entitiesMatchTheMigrationOnRealPostgres() {
        try (SessionFactory factory = validatingSessionFactory(System.getProperty("sd.pg.url"), "postgres", "postgres")) {
            assertNotNull(factory);
        }
    }

    /**
     * Optional, same switch: ALL entities of the application against a PostgreSQL built only by Flyway
     * migrations. Catches a table that only works on a database older local runs had already patched.
     */
    @Test
    @EnabledIfSystemProperty(named = "sd.pg.url", matches = "jdbc:postgresql://(127\\.0\\.0\\.1|localhost):.*")
    void everyEntityMatchesAFlywayOnlyPostgres() {
        try (SessionFactory factory = validatingSessionFactory(System.getProperty("sd.pg.url"), "postgres", "postgres",
                "com.student.management", 0)) {
            assertNotNull(factory);
        }
    }

    @Test
    void validationReallyDetectsADifferenceBetweenEntitiesAndTables() throws Exception {
        try (Connection c = createDatabase("sd_validate_bad"); Statement s = c.createStatement()) {
            s.execute("DROP INDEX ix_sd_parent_org_mobile");
            s.execute("ALTER TABLE sd_parent DROP COLUMN mobile");
            assertThrows(SchemaManagementException.class, () -> validatingSessionFactory("sd_validate_bad").close());
        }
    }

    @Test
    void migrationCanRunTwiceAndKeepsExistingRows() throws Exception {
        try (Connection c = createDatabase("sd_twice"); Statement s = c.createStatement()) {
            s.execute("INSERT INTO organizations (name) VALUES ('A')");
            s.execute("INSERT INTO sd_standard (organization_id, name) VALUES (1, 'Class 5')");
            s.execute("INSERT INTO sd_document_type (organization_id, name, requirement) VALUES (1, 'Existing', 'O')");
            runMigration(c);
            try (ResultSet rs = s.executeQuery("SELECT name FROM sd_document_type WHERE organization_id=1")) {
                assertTrue(rs.next());
                assertEquals("Existing", rs.getString(1));
                assertFalse(rs.next());
            }
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM sd_standard")) {
                rs.next();
                assertEquals(1, rs.getInt(1));
            }
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) LIKE 'sd\\_%'")) {
                rs.next();
                assertEquals(23, rs.getInt(1));
            }
        }
    }

    @Test
    void existingOrganizationsBecomeSchools() throws Exception {
        try (Connection c = connect("sd_orgtype"); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE organizations (id BIGSERIAL PRIMARY KEY, name VARCHAR(150))");
            s.execute("CREATE TABLE users (id BIGSERIAL PRIMARY KEY)");
            s.execute("INSERT INTO organizations (name) VALUES ('Old school')");
            runMigration(c);
            try (ResultSet rs = s.executeQuery("SELECT institution_type FROM organizations")) {
                rs.next();
                assertEquals("SCHOOL", rs.getString(1));
            }
            try (ResultSet rs = s.executeQuery("SELECT count(*) FROM sd_standard WHERE organization_id=1")) {
                rs.next();
                assertEquals(15, rs.getInt(1));
            }
            try (ResultSet rs = s.executeQuery("SELECT count(*) FROM sd_document_type WHERE organization_id=1")) {
                assertTrue(rs.next());
                assertEquals(7, rs.getInt(1));
            }
        }
    }

    @Test
    void databaseRulesAreEnforced() throws Exception {
        try (Connection c = createDatabase("sd_rules"); Statement s = c.createStatement()) {
            s.execute("INSERT INTO organizations (name) VALUES ('A'), ('B')");
            s.execute("INSERT INTO sd_standard (organization_id, name) VALUES (1, 'Class 5'), (2, 'Class 5')");
            String cols = "(organization_id, student_code, admission_number, standard_id, first_name, full_name, date_of_birth, gender)";
            s.execute("INSERT INTO sd_student " + cols + " VALUES (1, 'S1', NULL, 1, 'A', 'A', '2016-01-01', 'MALE')");
            s.execute("INSERT INTO sd_student " + cols + " VALUES (1, 'S2', NULL, 1, 'A', 'A', '2016-01-01', 'MALE')");
            s.execute("INSERT INTO sd_student " + cols + " VALUES (1, 'S3', '10', 1, 'A', 'A', '2016-01-01', 'MALE')");
            s.execute("INSERT INTO sd_student " + cols + " VALUES (2, 'S4', '10', 2, 'A', 'A', '2016-01-01', 'MALE')");
            assertThrows(SQLException.class, () -> s.execute(
                    "INSERT INTO sd_student " + cols + " VALUES (1, 'S5', '10', 1, 'A', 'A', '2016-01-01', 'MALE')"));
            assertThrows(SQLException.class, () -> s.execute(
                    "INSERT INTO sd_student " + cols + " VALUES (2, 'S1', NULL, 2, 'A', 'A', '2016-01-01', 'MALE')"));
            s.execute("INSERT INTO sd_parent (organization_id, student_id, relationship) VALUES (1, 1, 'FATHER')");
            s.execute("INSERT INTO sd_parent (organization_id, student_id, relationship) VALUES (1, 1, 'MOTHER')");
            assertThrows(SQLException.class, () -> s.execute(
                    "INSERT INTO sd_parent (organization_id, student_id, relationship) VALUES (1, 1, 'FATHER')"));
            for (var role : com.student.management.students.enums.ParentRelationship.values()) {
                s.execute("INSERT INTO sd_parent (organization_id, student_id, relationship) VALUES (1, 2, '" + role.name() + "')");
            }
            assertThrows(SQLException.class, () -> s.execute(
                    "INSERT INTO sd_parent (organization_id, student_id, relationship) VALUES (1, 2, 'INVALID')"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE sd_student SET status = 'GONE' WHERE id = 1"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE sd_student SET completion_percent = 101 WHERE id = 1"));
        }
    }
}
