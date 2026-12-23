package com.web.automation.database.connection;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.concurrent.atomic.AtomicReference;

public class DataSourceRegistryTest {

    @AfterMethod(alwaysRun = true)
    public void restoreFactory() {
        DataSourceRegistry.useFactory(null);
    }

    @Test
    public void poolsRunEveryQueryInAReadOnlyTransaction() {
        HikariConfig config = configOf(DbTarget.custom("jdbc:postgresql://localhost/none", "reader", ""));

        Assert.assertTrue(config.isReadOnly(), "read-only");
        Assert.assertFalse(config.isAutoCommit(), "auto-commit would make read-only a session default that a SELECT can switch off");
    }

    @Test
    public void sessionSettingsAreCommittedSoARollbackKeepsThem() {
        HikariConfig config = configOf(DbTarget.custom("jdbc:postgresql://localhost/none", "reader", "", "app.tenant_id=1"));

        Assert.assertEquals(config.getConnectionInitSql(), "SELECT set_config('app.tenant_id', '1', false)");
        Assert.assertTrue(config.isIsolateInternalQueries(), "the init SQL must be committed");
    }

    // The settings the registry gives to the pool of a target
    private static HikariConfig configOf(DbTarget target) {
        AtomicReference<HikariConfig> created = new AtomicReference<>();
        DataSourceRegistry.useFactory(config -> {
            created.set(config);
            return new HikariDataSource();     // never connects
        });

        DataSourceRegistry.dataSource(target, new DataSourceRegistry.PoolSettings(1, 1_000));
        return created.get();
    }
}
