package com.web.automation.droplink_web.helpers;

import com.web.automation.utils.TestDataFactory;

/**
 * A client address for one test. The server counts its limits per address and, run locally, takes the address from
 * {@code CF-Connecting-IP}; an address of its own keeps one test from using up another test's allowance.
 */
public final class ClientAddress {

    private ClientAddress() {
    }

    // An address from 198.18.0.0/15, the range reserved for tests of network equipment (RFC 2544)
    public static String random() {
        return "198." + TestDataFactory.randomIntInRange(18, 20) + "." + TestDataFactory.randomIntInRange(0, 256)
                + "." + TestDataFactory.randomIntInRange(1, 255);
    }
}
