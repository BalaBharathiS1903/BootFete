package com.bhc.bootfeet.config;

import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** V10 drops legacy tables and event columns. Never run that DDL on populated legacy data. */
@Component
public class LegacyMigrationGuard implements Callback {
    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.BEFORE_EACH_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return true;
    }

    @Override
    public String getCallbackName() {
        return "preserve-legacy-bootfete-data";
    }

    @Override
    public void handle(Event event, Context context) {
        if ("10".equals(context.getMigrationInfo().getVersion().toString())) {
            checkLegacyTables(context.getConnection());
        }
    }

    private void checkLegacyTables(Connection connection) {
        try (var statement = connection.createStatement()) {
            for (String table : List.of("admins", "events", "registrations", "registration_events",
                    "team_leads", "team_lead_events", "student_verifications", "approval_messages")) {
                try (var rows = statement.executeQuery("SELECT 1 FROM " + table + " LIMIT 1")) {
                    if (rows.next()) {
                        throw new FlywayException("Stopped before V10. Populated legacy table " + table
                                + " requires backup and a reviewed data conversion.");
                    }
                }
            }
            try (var rows = statement.executeQuery(
                    "SELECT 1 FROM users u JOIN roles r ON r.id=u.role_id WHERE r.name='TEAM_LEAD' LIMIT 1")) {
                if (rows.next()) throw new FlywayException("Convert legacy TEAM_LEAD accounts before V10");
            }
            try (var rows = statement.executeQuery(
                    "SELECT 1 FROM students GROUP BY email HAVING COUNT(*) > 1 LIMIT 1")) {
                if (rows.next()) throw new FlywayException("Resolve duplicate student emails before V10");
            }
        } catch (SQLException ex) {
            throw new FlywayException("Cannot verify legacy schema before V10", ex);
        }
    }
}
