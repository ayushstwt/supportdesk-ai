package com.ayushstwt.supportdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeysTest {

    @Test
    void generatesUniqueKeysOfTheDocumentedForm() {
        ApiKeys.Generated generated = ApiKeys.generate();

        assertThat(generated.key()).matches("sd_[A-Za-z0-9]{8}_[A-Za-z0-9_-]{43}")
                .startsWith("sd_" + generated.prefix() + "_");
        assertThat(ApiKeys.prefixOf(generated.key())).contains(generated.prefix());
        assertThat(generated.toString()).doesNotContain(generated.key());
        assertThat(IntStream.range(0, 500).mapToObj(i -> ApiKeys.generate().key()).distinct()).hasSize(500);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "sd_", "sd_abcdefgh_short", "xx_abcdefgh_0123456789012345678901234567890123456789012",
            "sd_abcdefgh_012345678901234567890123456789012345678901!"})
    void rejectsTextThatIsNotAKey(String text) {
        assertThat(ApiKeys.prefixOf(text)).isEmpty();
    }

    @Test
    void storesAndComparesSha256Hashes() {
        // Published SHA-256 test vector
        assertThat(ApiKeys.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(ApiKeys.matchesHash("abc", ApiKeys.hash("abc"))).isTrue();
        assertThat(ApiKeys.matchesHash("abd", ApiKeys.hash("abc"))).isFalse();
        assertThat(ApiKeys.sameSecret("secret", "secret")).isTrue();
        assertThat(ApiKeys.sameSecret("secret", "secret ")).isFalse();
    }
}
