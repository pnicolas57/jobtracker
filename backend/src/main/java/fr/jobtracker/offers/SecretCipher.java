package fr.jobtracker.offers;

import fr.jobtracker.web.ConflictException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Chiffrement des mots de passe des boîtes mail (AES-256-GCM).
 * <p>
 * La clé vient de la variable d'environnement {@code APP_ENCRYPTION_KEY} (une longue phrase ou chaîne
 * aléatoire, 16 caractères minimum), passée par SHA-256 pour obtenir 256 bits. Sans clé, l'application
 * démarre normalement mais refuse d'enregistrer ou de lire un mot de passe de boîte mail.
 * Changer la clé rend illisibles les mots de passe déjà enregistrés : il faut alors les ressaisir.
 * <p>
 * Format stocké : {@code v1:<base64(IV de 12 octets + texte chiffré + tag)>}.
 */
@Component
public class SecretCipher {

    static final int MIN_KEY_LENGTH = 16;
    private static final String PREFIX = "v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SecretCipher(@Value("${app.mail.encryption-key:}") String passphrase) {
        this.key = passphrase == null || passphrase.isBlank() ? null : new SecretKeySpec(sha256(passphrase), "AES");
        if (key != null && passphrase.length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException("APP_ENCRYPTION_KEY trop courte : " + MIN_KEY_LENGTH
                    + " caractères minimum");
        }
    }

    public boolean configured() {
        return key != null;
    }

    public String encrypt(String plain) {
        requireKey();
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Chiffrement impossible", e);
        }
    }

    public String decrypt(String stored) {
        requireKey();
        if (stored == null || !stored.startsWith(PREFIX)) {
            throw new ConflictException("Mot de passe enregistré dans un format inconnu : ressaisissez-le");
        }
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
            return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new ConflictException(
                    "Mot de passe illisible (la clé APP_ENCRYPTION_KEY a changé ?) : ressaisissez-le");
        }
    }

    private void requireKey() {
        if (key == null) {
            throw new ConflictException("Clé de chiffrement absente : définissez la variable d'environnement "
                    + "APP_ENCRYPTION_KEY (" + MIN_KEY_LENGTH + " caractères minimum) puis redémarrez l'application");
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
