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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @ValueSource(strings = {"missing", "scoped", "READ", "ALL", "no-viewer"})
    public void shouldGrantViewerOnlyMissingGlobalResourceTypeFunctionRead(String existingGrant) throws Exception {
        try (java.sql.Connection connection = DriverManager.getConnection("jdbc:h2:mem:viewerFunction" + existingGrant, "sa", "");
                java.sql.Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE TAMW_ROLE (ID INT PRIMARY KEY, NAME VARCHAR(255))");
            statement.execute("CREATE TABLE TAMW_PERMISSION (ID INT PRIMARY KEY, VALUE VARCHAR(255))");
            statement.execute("CREATE TABLE TAMW_RESTRICTION (ID INT PRIMARY KEY, ROLE_ID INT, USER_ID INT, "
                    + "PERMISSION_ID INT, ACTION VARCHAR(255), CONTEXT_ID INT, RESOURCEGROUP_ID INT, "
                    + "RESOURCETYPE_ID INT, RESOURCETYPEPERMISSION VARCHAR(255), V INT)");
            statement.execute("CREATE TABLE SAMW_SEQUENCES (SEQ_NAME VARCHAR(255), NEXT_VAL INT)");
            statement.execute("INSERT INTO SAMW_SEQUENCES VALUES ('restrictionId', 100)");
            statement.execute("INSERT INTO TAMW_ROLE VALUES (1, 'viewer'), (2, 'other')");
            statement.execute("INSERT INTO TAMW_PERMISSION VALUES (1, 'RESOURCETYPE_AMWFUNCTION'), (2, 'RESOURCE_AMWFUNCTION')");
            statement.execute("INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID, ACTION, RESOURCETYPEPERMISSION) "
                    + "VALUES (5, 2, 1, 'READ', 'ANY'), (6, 1, 2, 'READ', 'ANY')");
            if ("no-viewer".equals(existingGrant)) {
                statement.execute("DELETE FROM TAMW_ROLE WHERE NAME = 'viewer'");
            } else if ("scoped".equals(existingGrant)) {
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID, ACTION, RESOURCETYPE_ID, "
                        + "RESOURCETYPEPERMISSION) VALUES (7, 1, 1, 'READ', 42, 'ANY')");
                statement.execute("UPDATE SAMW_SEQUENCES SET NEXT_VAL = 7");
            } else if (!"missing".equals(existingGrant)) {
                statement.execute("INSERT INTO TAMW_RESTRICTION (ID, ROLE_ID, PERMISSION_ID, ACTION, RESOURCETYPEPERMISSION) "
                        + "VALUES (7, 1, 1, '" + existingGrant + "', 'ANY')");
            }

            Database testDatabase = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase(
                    "liquibase/changesets/data/viewer_add_resource_type_function_read.xml",
                    new ClassLoaderResourceAccessor(), testDatabase)) {
                liquibase.update(new Contexts(), new LabelExpression());

                try (java.sql.ResultSet grants = statement.executeQuery(
                        "SELECT ACTION FROM TAMW_RESTRICTION WHERE ROLE_ID = 1 AND PERMISSION_ID = 1 "
                                + "AND USER_ID IS NULL AND CONTEXT_ID IS NULL AND RESOURCEGROUP_ID IS NULL "
                                + "AND RESOURCETYPE_ID IS NULL AND RESOURCETYPEPERMISSION = 'ANY'")) {
                    if ("no-viewer".equals(existingGrant)) {
                        assertFalse(grants.next());
                    } else {
                        assertTrue(grants.next());
                        assertEquals("ALL".equals(existingGrant) ? "ALL" : "READ", grants.getString(1));
                        assertFalse(grants.next());
                    }
                }
                try (java.sql.ResultSet sequence = statement.executeQuery(
                        "SELECT NEXT_VAL FROM SAMW_SEQUENCES WHERE SEQ_NAME = 'restrictionId'")) {
                    assertTrue(sequence.next());
                    assertEquals("scoped".equals(existingGrant) ? 9 : 100, sequence.getInt(1));
                }
                try (java.sql.ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM TAMW_RESTRICTION")) {
                    assertTrue(count.next());
                    assertEquals("scoped".equals(existingGrant) ? 4 : "no-viewer".equals(existingGrant) ? 2 : 3,
                            count.getInt(1));
                }
            }
        }
    }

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

        assertViewerCanReadResourceTypeFunctions(conn);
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

        assertViewerCanReadResourceTypeFunctions(conn);
        liquibase.close();
        if (conn != null) {
            conn.close();
        }
    }

    private void assertViewerCanReadResourceTypeFunctions(java.sql.Connection connection) throws java.sql.SQLException {
        try (java.sql.Statement statement = connection.createStatement();
                java.sql.ResultSet grants = statement.executeQuery(
                        "SELECT restriction.ACTION FROM TAMW_RESTRICTION restriction "
                                + "JOIN TAMW_ROLE role ON role.ID = restriction.ROLE_ID "
                                + "JOIN TAMW_PERMISSION permission ON permission.ID = restriction.PERMISSION_ID "
                                + "WHERE role.NAME = 'viewer' AND permission.VALUE = 'RESOURCETYPE_AMWFUNCTION' "
                                + "AND restriction.USER_ID IS NULL AND restriction.CONTEXT_ID IS NULL "
                                + "AND restriction.RESOURCEGROUP_ID IS NULL AND restriction.RESOURCETYPE_ID IS NULL "
                                + "AND restriction.RESOURCETYPEPERMISSION = 'ANY'")) {
            assertTrue(grants.next(), "Viewer must be able to read resource type functions");
            assertEquals("READ", grants.getString(1));
            assertFalse(grants.next(), "Viewer must have only one global read grant");
        }
    }

}
