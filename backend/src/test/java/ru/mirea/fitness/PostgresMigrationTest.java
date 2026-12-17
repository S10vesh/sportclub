package ru.mirea.fitness;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Real PostgreSQL: both a new database and a copy of an existing KR1 schema. */
@EnabledIfEnvironmentVariable(named="KR3_TEST_JDBC_URL",matches="jdbc:postgresql:.*")
class PostgresMigrationTest {
    @Test void emptyAndLegacySchemaMigrateWithoutLosingRecords() throws Exception {
        String url=System.getenv("KR3_TEST_JDBC_URL"),user=System.getenv("KR3_TEST_DB_USER"),password=System.getenv("KR3_TEST_DB_PASSWORD");
        for(boolean legacy:new boolean[]{false,true}) {
            String schema="kr3_test_"+UUID.randomUUID().toString().replace("-","");
            try(Connection connection=DriverManager.getConnection(url,user,password);Statement s=connection.createStatement()) {
                s.execute("CREATE SCHEMA "+schema);
                try {
                    s.execute("SET search_path TO "+schema);
                    if(legacy) {
                        String sql=new String(getClass().getResourceAsStream("/db/migration/V1__kr1_schema.sql").readAllBytes(),StandardCharsets.UTF_8);
                        s.execute(sql.replace("\uFEFF",""));
                        s.execute("INSERT INTO members(id,full_name,phone,email,membership_type) VALUES(42,'Legacy Member','+79001112233','legacy@example.org','BASIC')");
                        s.execute("INSERT INTO training_registrations(id,member_id,training_name,trainer_name,training_date,start_time,duration_minutes,status,category) VALUES(77,42,'Legacy Training','Coach',CURRENT_DATE,TIME '10:00',60,'PLANNED','YOGA')");
                    }
                    var config=Flyway.configure().dataSource(url,user,password).schemas(schema).defaultSchema(schema);
                    if(legacy)config.baselineOnMigrate(true).baselineVersion("1");
                    config.load().migrate();
                    try(ResultSet result=s.executeQuery("SELECT count(*) FROM flyway_schema_history WHERE success=true")) {
                        assertTrue(result.next());assertEquals(4,result.getInt(1));
                    }
                    if(legacy) {
                        try(ResultSet result=s.executeQuery("SELECT t.id,t.member_id,t.uuid,t.code,m.uuid FROM training_registrations t JOIN members m ON m.id=t.member_id WHERE t.id=77")) {
                            assertTrue(result.next());assertEquals(77,result.getLong(1));assertEquals(42,result.getLong(2));
                            assertNotNull(result.getObject(3,UUID.class));assertEquals("FIT-77",result.getString(4));assertNotNull(result.getObject(5,UUID.class));
                        }
                    }
                    try(ResultSet result=s.executeQuery("SELECT count(*) FROM roles")) { assertTrue(result.next());assertEquals(4,result.getInt(1)); }
                } finally {
                    s.execute("SET search_path TO public");
                    // schema is generated above, never derived from a request or user-provided identifier.
                    s.execute("DROP SCHEMA "+schema+" CASCADE");
                }
            }
        }
    }
}
