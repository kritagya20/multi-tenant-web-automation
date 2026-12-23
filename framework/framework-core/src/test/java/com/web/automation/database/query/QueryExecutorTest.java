package com.web.automation.database.query;

import org.testng.Assert;
import org.testng.annotations.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class QueryExecutorTest {

    @Test
    public void rollsBackAfterASuccessfulRead() throws SQLException {
        List<String> calls = new ArrayList<>();

        String result = QueryExecutor.readAndRollBack(connection(calls, null), () -> {
            calls.add("read");
            return "row";
        });

        Assert.assertEquals(result, "row");
        Assert.assertEquals(calls, List.of("read", "rollback"));
    }

    @Test
    public void rollsBackAfterAFailedReadAndKeepsItsError() {
        List<String> calls = new ArrayList<>();
        SQLException readFailure = new SQLException("read failed");
        SQLException rollbackFailure = new SQLException("rollback failed");

        SQLException thrown = Assert.expectThrows(SQLException.class,
                () -> QueryExecutor.readAndRollBack(connection(calls, rollbackFailure), () -> {
                    throw readFailure;
                }));

        Assert.assertSame(thrown, readFailure);
        Assert.assertEquals(thrown.getSuppressed(), new Throwable[]{rollbackFailure});
        Assert.assertEquals(calls, List.of("rollback"));
    }

    // A connection that records the methods called on it and can fail them
    private static Connection connection(List<String> calls, SQLException failure) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    calls.add(method.getName());
                    if (failure != null) {
                        throw failure;
                    }
                    return null;
                });
    }
}
