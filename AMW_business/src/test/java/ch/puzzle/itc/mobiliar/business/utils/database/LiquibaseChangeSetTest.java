package ch.puzzle.itc.mobiliar.business.utils.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.sql.DriverManager;
import java.util.List;

import org.junit.jupiter.api.Test;

import ch.puzzle.itc.mobiliar.business.database.control.EntityManagerProducerIntegrationTestImpl;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;

public class LiquibaseChangeSetTest {

    private Database database;
    private java.sql.Connection conn = null;

    @Test
    public void shouldEnforceNullSafeGrantUniquenessWhenPreparedMigrationIsEnabled() throws Exception {
        try (java.sql.Connection connection = DriverManager.getConnection("jdbc:h2:mem:uniqueRestrictions", "sa", "");
                java.sql.Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE TAMW_RESTRICTION (ID INT PRIMARY KEY, ROLE_ID INT, USER_ID INT, "
                    + "PERMISSION_ID INT, ACTION VARCHAR(255), CONTEXT_ID INT, RESOURCEGROUP_ID INT, "
                    + "RESOURCETYPE_ID INT, RESOURCETYPEPERMISSION VARCHAR(255))");
            statement.execute("INSERT INTO TAMW_RESTRICTION VALUES (1, 1, NULL, 1, 'ALL', NULL, NULL, NULL, 'ANY')");
            Database testDatabase = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase(
                    "liquibase/changesets/model/newPermissions/unique_restrictions.xml",
                    new ClassLoaderResourceAccessor(), testDatabase)) {
                liquibase.update(new Contexts(), new LabelExpression());

                java.sql.SQLException duplicate = assertThrows(java.sql.SQLException.class, () -> statement.execute(
                        "INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID, ACTION, RESOURCETYPEPERMISSION) "
                                + "VALUES (2, 1, 1, 'ALL', 'ANY')"));
                assertEquals("23505", duplicate.getSQLState());
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, USER_ID, PERMISSION_ID, ACTION) VALUES (3, 1, 1, 'ALL')");
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, USER_ID, PERMISSION_ID, ACTION) VALUES (4, 2, 1, 'ALL')");
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID, ACTION) VALUES (5, 1, 1, 'READ')");
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID) VALUES (6, 1, 1)");
                assertEquals("23505", assertThrows(java.sql.SQLException.class, () -> statement.execute(
                        "INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID) VALUES (7, 1, 1)")).getSQLState());
            }
        }
    }

    @Test
    public void shouldRemoveAngularEditResourcePermissionAndOnlyItsRestrictions() throws Exception {
        try (java.sql.Connection connection = DriverManager.getConnection("jdbc:h2:mem:angularPermission", "sa", "");
                java.sql.Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE TAMW_PERMISSION (ID INT PRIMARY KEY, VALUE VARCHAR(255))");
            statement.execute("CREATE TABLE TAMW_RESTRICTION (ID INT PRIMARY KEY, PERMISSION_ID INT "
                    + "REFERENCES TAMW_PERMISSION(ID))");
            statement.execute("INSERT INTO TAMW_PERMISSION VALUES (1, 'ANGULAR_EDIT_RESOURCE'), (2, 'RESOURCE')");
            statement.execute("INSERT INTO TAMW_RESTRICTION VALUES (1, 1), (2, 1), (3, 2)");

            Database testDatabase = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase(
                    "liquibase/changesets/model/refactoring/remove_angular_edit_resource_permission.xml",
                    new ClassLoaderResourceAccessor(), testDatabase)) {
                liquibase.update(new Contexts(), new LabelExpression());

                try (java.sql.ResultSet permissions = statement.executeQuery("SELECT VALUE FROM TAMW_PERMISSION")) {
                    assertTrue(permissions.next());
                    assertEquals("RESOURCE", permissions.getString(1));
                    assertFalse(permissions.next());
                }
                try (java.sql.ResultSet restrictions = statement.executeQuery("SELECT ID FROM TAMW_RESTRICTION")) {
                    assertTrue(restrictions.next());
                    assertEquals(3, restrictions.getInt(1));
                    assertFalse(restrictions.next());
                }
            }
        }
    }

    @Test
    public void shouldLoadInitialDataSetInEmptyDatabase() throws Exception {
        // given
        Class.forName("org.h2.Driver");
        conn = DriverManager.getConnection("jdbc:h2:mem:testdata", "sa", "");

        database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(conn));
        Liquibase liquibase = new Liquibase("liquibase/auto.db.changelog.xml", new ClassLoaderResourceAccessor(),
                database);

        // when
        liquibase.update(new Contexts(), new LabelExpression());

        liquibase.close();
        // then must not fail
        if (conn != null) {
            conn.close();
        }
    }

    @Test
    public void shouldNotHaveAnyOpenChangeSets() throws Exception {
        // given
        File testDB = EntityManagerProducerIntegrationTestImpl
                .copyIntegrationTestDB("amwFileDbIntegrationOpenChangeSets.mv.db");
        conn = DriverManager.getConnection(
                "jdbc:h2:file:" + testDB.getParent().toString() + "/amwFileDbIntegrationOpenChangeSets", "sa", "");
        database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(conn));
        Liquibase liquibase = new Liquibase("liquibase/auto.db.changelog.xml", new ClassLoaderResourceAccessor(),
                database);

        // when
        List<ChangeSet> unrunChangeSets = liquibase.listUnrunChangeSets(new Contexts(), new LabelExpression());

        // if there are open Changesets apply them and look for errors
        if (unrunChangeSets.size() > 0) {
            try {
                liquibase.update(new Contexts(), new LabelExpression());
            } catch (LiquibaseException e) {
                fail("There are open Database Changesets on the local H2 Database, which fail when you apply them, you need to fix that and apply them afterwards with: AMW_db_scripts/update_h2_test_db.sh");
            } finally {
                if (conn != null) {
                    conn.close();
                }
            }
            fail("There are open Database Changesets on the local H2 Database, that can be applied without error, run AMW_db_scripts/update_h2_test_db.sh to apply them directly");
        }

        liquibase.close();
        if (conn != null) {
            conn.close();
        }
    }

}
