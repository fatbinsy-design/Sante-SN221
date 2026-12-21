package sn.santesn.api.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DataSourceConfigTest {

    @Test
    void conversionUrlNeonVersJdbc() {
        var p = DataSourceConfig.parse("postgresql://user:p%40ss@ep-cool-1.eu-central-1.aws.neon.tech/neondb?sslmode=require&pgbouncer=true");
        assertEquals("jdbc:postgresql://ep-cool-1.eu-central-1.aws.neon.tech:5432/neondb?sslmode=require", p.jdbcUrl());
        assertEquals("user", p.user());
        assertEquals("p@ss", p.password());
    }

    @Test
    void ajoutDuParametreStringtype() {
        assertEquals("jdbc:postgresql://h:5432/db?a=1&stringtype=unspecified",
                DataSourceConfig.withParam("jdbc:postgresql://h:5432/db?a=1", "stringtype", "unspecified"));
    }
}
