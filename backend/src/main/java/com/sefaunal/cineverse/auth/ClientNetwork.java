package com.sefaunal.cineverse.auth;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.HexFormat;

final class ClientNetwork {

    private ClientNetwork() {
    }

    /**
     * Key for the counters. With IPv6 a home or a server gets at least a /64 and can switch addresses inside it
     * freely, so only the first 64 bits count. Java turns IPv4-mapped addresses ("::ffff:1.2.3.4") into IPv4.
     */
    static String of(String address) {
        try {
            InetAddress parsed = InetAddress.ofLiteral(address);
            return parsed instanceof Inet6Address
                    ? HexFormat.of().formatHex(Arrays.copyOf(parsed.getAddress(), 8)) + "/64"
                    : parsed.getHostAddress();
        } catch (IllegalArgumentException e) {
            // A reverse proxy may have written something other than an address; all of those share one key.
            return "unknown";
        }
    }
}
