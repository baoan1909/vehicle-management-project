package com.ban.vehicle_management.testsupport;

import org.hibernate.resource.jdbc.spi.StatementInspector;

/** Counts the measured request's SQL across sessions, excluding background threads. */
public final class ThreadBoundSqlStatementCounter implements StatementInspector {
    private static final long serialVersionUID = 1L;
    private static final ThreadLocal<Measurement> ACTIVE = new ThreadLocal<>();

    public static Measurement measure() {
        if (ACTIVE.get() != null) throw new IllegalStateException("SQL measurement already active on this thread");
        Measurement measurement = new Measurement();
        ACTIVE.set(measurement);
        return measurement;
    }

    @Override
    public String inspect(String sql) {
        Measurement measurement = ACTIVE.get();
        if (measurement != null) measurement.count++;
        return sql;
    }

    public static final class Measurement implements AutoCloseable {
        private long count;

        private Measurement() {}

        public long count() {
            return count;
        }

        @Override
        public void close() {
            ACTIVE.remove();
        }
    }
}
