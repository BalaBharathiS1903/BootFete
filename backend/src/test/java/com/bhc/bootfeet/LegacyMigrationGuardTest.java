package com.bhc.bootfeet;

import com.bhc.bootfeet.config.LegacyMigrationGuard;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

class LegacyMigrationGuardTest {
    @Test
    void deliveryUpgradePreservesReceiptsAndBlocksAmbiguousKeys() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:delivery_upgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).target("23").load().migrate();
        var db = new JdbcTemplate(source);
        for (String key : java.util.List.of("same", "mixed")) {
            for (int event = 1; event <= 2; event++) {
                db.update("INSERT INTO form_delivery_receipts(delivery_id,event_id,payload_hash) VALUES (?,?,?)",
                        key, event, ("mixed".equals(key) && event == 2 ? "b" : "a").repeat(64));
            }
        }
        Flyway.configure().dataSource(source).load().migrate();
        assertEquals(4, db.queryForObject("SELECT COUNT(*) FROM form_delivery_receipts", Integer.class));
        String query = "SELECT TRIM(payload_hash) FROM form_delivery_keys WHERE delivery_id=?";
        assertEquals("a".repeat(64), db.queryForObject(query, String.class, "same"));
        assertEquals("ambiguous", db.queryForObject(query, String.class, "mixed"));
    }

    @Test
    void v14PreservesExistingRegistrationsAndEnforcesUniquePlacesWithinEachEvent() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:v14_upgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(source).target("13").load().migrate();
        var db = new JdbcTemplate(source);
        for (int i = 1; i <= 2; i++) {
            db.update("INSERT INTO events (id,title,created_at) VALUES (?,?,CURRENT_TIMESTAMP)", i, "Event " + i);
            db.update("INSERT INTO students (id,register_no,name,department,`year`,email,phone,created_at)"
                    + " VALUES (?,?,?,'MCA','I MCA',?,'9000000000',CURRENT_TIMESTAMP)",
                    i, "ID" + i, "Student " + i, "test" + i + "@example.org");
        }
        String insert = "INSERT INTO registrations (registration_code,event_id,student_id,status,created_at,updated_at)"
                + " VALUES (?,?,?,'CONFIRMED',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)";
        db.update(insert, "A", 1, 1);
        db.update(insert, "B", 1, 2);
        db.update(insert, "C", 2, 1);

        var upgrade = Flyway.configure().dataSource(source).target("14").load().migrate();
        assertEquals(1, upgrade.migrationsExecuted);
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM events WHERE completed_at IS NULL"
                + " AND registration_form IS NULL", Integer.class));
        assertEquals(3, db.queryForObject("SELECT COUNT(*) FROM registrations WHERE status='CONFIRMED'"
                + " AND form_answers IS NULL AND prelims_score IS NULL AND finals_score IS NULL AND winner_place IS NULL",
                Integer.class));
        assertEquals(2, db.update("UPDATE registrations SET winner_place=1 WHERE registration_code IN ('A','C')"));
        assertThrows(org.springframework.dao.DuplicateKeyException.class,
                () -> db.update("UPDATE registrations SET winner_place=1 WHERE registration_code='B'"));
    }

    @Test
    void upgradePreservesPendingWorkAndRetiresObsoleteIdentities() {
        var source=new DriverManagerDataSource("jdbc:h2:mem:head_upgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
        Flyway.configure().dataSource(source).target("20").load().migrate();
        var db=new JdbcTemplate(source);
        db.update("INSERT INTO users(id,username,email,role_id,created_at) SELECT 101,'former','old@example.org',id,CURRENT_TIMESTAMP FROM roles WHERE name='STAFF_COORDINATOR'");
        db.update("INSERT INTO users(id,username,email,role_id,created_at) SELECT 102,'head','head@example.org',id,CURRENT_TIMESTAMP FROM roles WHERE name='EVENT_LEAD'");
        db.update("INSERT INTO events(id,title,created_at,staff_coordinator_user_id,event_lead_user_id) VALUES (80,'Debugging',CURRENT_TIMESTAMP,101,102)");
        db.update("INSERT INTO students(id,name,register_no,department,`year`,email,phone,created_at) VALUES (81,'Test','R81','MCA','I','test@example.org','9000000000',CURRENT_TIMESTAMP)");
        db.update("INSERT INTO registrations(id,registration_code,event_id,student_id,status,created_at,updated_at) VALUES (82,'E82',80,81,'SENT_TO_COORDINATOR',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
        db.update("INSERT INTO student_event(student_id,event_id,registration_id,status,created_at,updated_at) VALUES (81,80,82,'SENT_TO_COORDINATOR',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
        db.update("INSERT INTO audit_logs(actor_user_id,actor_role,action,created_at) VALUES(101,'STAFF_COORDINATOR','STAFF_APPROVED',CURRENT_TIMESTAMP)");
        Flyway.configure().dataSource(source).load().migrate();
        assertEquals(java.util.List.of("ADMIN","EVENT_HEAD","STUDENT"),db.queryForList("SELECT name FROM roles ORDER BY name",String.class));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM users WHERE id=101 AND role_id IS NULL AND active=FALSE",Integer.class));
        assertEquals("EVENT_HEAD",db.queryForObject("SELECT r.name FROM users u JOIN roles r ON r.id=u.role_id WHERE u.id=102",String.class));
        assertEquals("PENDING",db.queryForObject("SELECT status FROM registrations WHERE id=82",String.class));
        assertEquals("PENDING",db.queryForObject("SELECT status FROM student_event WHERE registration_id=82",String.class));
        assertEquals(150,db.queryForObject("SELECT price FROM events WHERE id=80",Integer.class));
        assertEquals("K. Mohamed Amanullah",db.queryForObject("SELECT staff_coordinator_name FROM events WHERE id=80",String.class));
        assertNull(db.queryForObject("SELECT actor_role FROM audit_logs WHERE actor_user_id=101",String.class));
    }

    @Test
    void stopsBeforeDroppingLegacyRecords() {
        verifyGuard(new DriverManagerDataSource(
                "jdbc:h2:mem:upgrade_guard;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", ""));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
            named = "BOOTFETE_GUARD_SCHEMA", matches = "test[a-f0-9]{10}")
    void stopsBeforeDroppingLegacyRecordsOnLocalMySql() {
        String schema = System.getenv("BOOTFETE_GUARD_SCHEMA");
        int port = Integer.parseInt(System.getenv().getOrDefault("BOOTFETE_GUARD_PORT","13316"));
        var source = new DriverManagerDataSource(
                "jdbc:mysql://127.0.0.1:" + port + "/" + schema + "?useSSL=false&allowPublicKeyRetrieval=true",
                "bootfeet_app", System.getenv("SPRING_DATASOURCE_PASSWORD"));
        assertEquals(0, new JdbcTemplate(source).queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class));
        verifyGuard(source);
    }

    private void verifyGuard(DriverManagerDataSource source) {
        Flyway.configure().dataSource(source).target("9").load().migrate();
        var db = new JdbcTemplate(source);
        db.update("INSERT INTO events (title,event_date,event_time,venue,coordinator_name,coordinator_phone,created_at)"
                + " VALUES ('Legacy event',CURRENT_DATE,'12:00','Main Hall','Test','9876543210',CURRENT_TIMESTAMP)");
        var upgrade = Flyway.configure().dataSource(source).callbacks(new LegacyMigrationGuard()).load();
        var failure = assertThrows(FlywayException.class, upgrade::migrate);
        assertTrue(failure.getMessage().contains("V10"), failure.getMessage());
        assertEquals("Main Hall", db.queryForObject("SELECT venue FROM events",String.class));
    }
}
