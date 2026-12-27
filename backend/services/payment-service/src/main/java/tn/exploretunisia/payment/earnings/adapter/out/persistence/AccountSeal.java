package tn.exploretunisia.payment.earnings.adapter.out.persistence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

/**
 * AES-256-GCM with a key that only this program has. The provider is part of the seal, so a row that is copied to another
 * provider cannot be opened: nobody can redirect money through the database.
 */
@Component
class AccountSeal {

    private static final byte FORMAT = 1;
    private static final int NONCE = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    AccountSeal(@Value("${etx.payment.accounts.key}") String hexKey) {
        byte[] bytes = HexFormat.of().parseHex(hexKey.strip());
        if (bytes.length != 32) {
            throw new IllegalStateException("etx.payment.accounts.key must have 64 hexadecimal digits");
        }
        this.key = new SecretKeySpec(bytes, "AES");
    }

    byte[] seal(UUID provider, String text) {
        byte[] nonce = new byte[NONCE];
        random.nextBytes(nonce);
        byte[] sealed = run(Cipher.ENCRYPT_MODE, provider, nonce, text.getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.allocate(1 + NONCE + sealed.length).put(FORMAT).put(nonce).put(sealed).array();
    }

    String open(UUID provider, byte[] stored) {
        ByteBuffer parts = ByteBuffer.wrap(stored);
        if (stored.length < 1 + NONCE + TAG_BITS / 8 || parts.get() != FORMAT) {
            throw new IllegalStateException("Unknown format of sealed bank details");
        }
        byte[] nonce = new byte[NONCE];
        parts.get(nonce);
        byte[] sealed = new byte[parts.remaining()];
        parts.get(sealed);
        return new String(run(Cipher.DECRYPT_MODE, provider, nonce, sealed), StandardCharsets.UTF_8);
    }

    private byte[] run(int mode, UUID provider, byte[] nonce, byte[] text) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(provider.toString().getBytes(StandardCharsets.US_ASCII));
            return cipher.doFinal(text);
        } catch (AEADBadTagException ex) {
            throw new IllegalStateException("The bank details of provider " + provider + " were changed outside the program, or the key is another one");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Bank details cannot be encrypted", ex);
        }
    }
}
