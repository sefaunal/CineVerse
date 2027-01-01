package com.sefaunal.cineverse.auth;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.HexFormat;

final class ClientNetwork {

    private ClientNetwork() {
    }

    /**
     * Sayaç anahtarı. IPv6'da bir ev ya da sunucu en az /64 alır ve içinde sınırsız adres değiştirebilir; bu yüzden
     * ilk 64 bit sayılır. IPv4'e eşlenmiş adresler ("::ffff:1.2.3.4") Java tarafından IPv4'e çevrilir.
     */
    static String of(String address) {
        try {
            InetAddress parsed = InetAddress.ofLiteral(address);
            return parsed instanceof Inet6Address
                    ? HexFormat.of().formatHex(Arrays.copyOf(parsed.getAddress(), 8)) + "/64"
                    : parsed.getHostAddress();
        } catch (IllegalArgumentException e) {
            // Ters vekil adres yerine başka bir şey yazmış olabilir; hepsi tek anahtarda toplanır.
            return "bilinmeyen";
        }
    }
}
