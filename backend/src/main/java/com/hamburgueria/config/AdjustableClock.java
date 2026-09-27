package com.hamburgueria.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

public final class AdjustableClock extends Clock {

    private final ZoneId zone;
    private volatile Clock delegate;

    public AdjustableClock(ZoneId zone) {
        this.zone = zone;
        this.delegate = Clock.system(zone);
    }

    public void resetToSystem() {
        this.delegate = Clock.system(zone);
    }

    public void fix(Instant instant) {
        this.delegate = Clock.fixed(instant, zone);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return delegate.withZone(zone);
    }

    @Override
    public Instant instant() {
        return delegate.instant();
    }
}
