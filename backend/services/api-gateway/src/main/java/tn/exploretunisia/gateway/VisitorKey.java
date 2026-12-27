package tn.exploretunisia.gateway;

import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Who sends a request, without a login: a number made from the address, which cannot be turned back into it.
 *
 * <p>The server of the public site calls us for many visitors from one address. It hands back the signed number that
 * came with the page request, so each visitor keeps a limit of their own. Nobody else can make a valid one.</p>
 */
@Component
class VisitorKey {

    static final String HEADER = "X-Etx-Visitor";

    /** Lives as long as this process: a restart only starts the limits again. */
    private final byte[] secret = new byte[32];

    VisitorKey() {
        new SecureRandom().nextBytes(secret);
    }

    String of(ServerHttpRequest request) {
        String given = request.getHeaders().getFirst(HEADER);
        if (given != null) {
            int dot = given.indexOf('.');
            if (dot > 0 && MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8),
                    signed(given.substring(0, dot)).getBytes(StandardCharsets.UTF_8))) {
                return given.substring(0, dot);
            }
        }
        // X-Forwarded-For is never read here: a caller could invent it. Spring does, when a known proxy sits in front.
        return mac("address", address(request.getRemoteAddress()));
    }

    /** For the server of the public site only. */
    void passOn(ServerHttpRequest request, HttpHeaders headers) {
        headers.set(HEADER, signed(of(request)));
    }

    private String signed(String visitor) {
        return visitor + "." + mac("visitor", visitor.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] address(InetSocketAddress remote) {
        if (remote == null) {
            return new byte[0];
        }
        InetAddress address = remote.getAddress();
        if (address == null) {
            // Behind the proxy Spring only fills in the text. Without this, everybody would share one limit.
            String text = remote.getHostString();
            try {
                address = InetAddress.ofLiteral(text);
            } catch (IllegalArgumentException notAnAddress) {
                return text.getBytes(StandardCharsets.UTF_8);
            }
        }
        // One IPv6 connection owns a whole /64 and could change its address for every request.
        return address instanceof Inet6Address ? Arrays.copyOf(address.getAddress(), 8) : address.getAddress();
    }

    private String mac(String purpose, byte[] value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            mac.update(purpose.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) 0);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(value));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
