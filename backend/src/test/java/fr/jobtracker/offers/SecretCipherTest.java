package fr.jobtracker.offers;

import fr.jobtracker.web.ConflictException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretCipherTest {

    private static final String KEY = "une phrase de test assez longue";

    @Test
    void chiffreEtDechiffre() {
        SecretCipher cipher = new SecretCipher(KEY);
        String stored = cipher.encrypt("abcd efgh ijkl mnop");

        assertThat(stored).startsWith("v1:").doesNotContain("abcd");
        assertThat(cipher.decrypt(stored)).isEqualTo("abcd efgh ijkl mnop");
    }

    @Test
    void vecteurAleatoireAChaqueChiffrement() {
        SecretCipher cipher = new SecretCipher(KEY);
        assertThat(cipher.encrypt("secret")).isNotEqualTo(cipher.encrypt("secret"));
    }

    @Test
    void autreCleIllisible() {
        String stored = new SecretCipher(KEY).encrypt("secret");
        assertThatThrownBy(() -> new SecretCipher(KEY + " modifiée").decrypt(stored))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("APP_ENCRYPTION_KEY");
    }

    @Test
    void sansCleRefuseMaisNeBloquePasLeDemarrage() {
        SecretCipher cipher = new SecretCipher("");
        assertThat(cipher.configured()).isFalse();
        assertThatThrownBy(() -> cipher.encrypt("secret")).isInstanceOf(ConflictException.class);
    }

    @Test
    void cleTropCourteRefusee() {
        assertThatThrownBy(() -> new SecretCipher("court")).isInstanceOf(IllegalStateException.class);
    }
}
