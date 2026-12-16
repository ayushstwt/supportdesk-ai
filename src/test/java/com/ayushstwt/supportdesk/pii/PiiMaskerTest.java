package com.ayushstwt.supportdesk.pii;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayushstwt.supportdesk.config.PiiProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PiiMaskerTest {

    private final PiiMasker masker = new PiiMasker(new PiiProperties(true, true, true, true, true, true));

    // All numbers are made up; 4111... is a published test card and the Aadhaar has a valid check digit
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            mail riya@example.com now          | mail [EMAIL] now
            call 9876543210                    | call [PHONE]
            call +91 98765 43210.              | call [PHONE].
            call +919876543210                 | call [PHONE]
            call 91-9876543210                 | call [PHONE]
            call 09876543210                   | call [PHONE]
            call 987-654-3210                  | call [PHONE]
            card 4111 1111 1111 1111           | card [CARD]
            card 4111-1111-1111-1111 ok        | card [CARD] ok
            card 4111111111111111 123          | card [CARD] 123
            amex 3782 822463 10005             | amex [CARD]
            aadhaar 2345 6789 0124             | aadhaar [AADHAAR]
            aadhaar 234567890124               | aadhaar [AADHAAR]
            pan ABCDE1234F                     | pan [PAN]
            pan abcde1234f                     | pan [PAN]
            """)
    void masksPersonalData(String text, String expected) {
        assertThat(masker.mask(text).text()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "my order is 1234",
            "order 12345678 of 2026-12-16",
            "invoice 1234567890",
            "card 4111 1111 1111 1112",
            "number 2345 6789 0125",
            "tracking 1234567890123456789012",
            "ref ABCDE12345"})
    void leavesOrdinaryNumbersAlone(String text) {
        assertThat(masker.mask(text)).isEqualTo(new PiiMasker.Result(text, 0));
    }

    @Test
    void countsEveryMaskedValue() {
        PiiMasker.Result result = masker.mask("a@b.co, c@d.co and 9876543210");

        assertThat(result.text()).isEqualTo("[EMAIL], [EMAIL] and [PHONE]");
        assertThat(result.count()).isEqualTo(3);
    }

    @Test
    void honoursTheSwitches() {
        String text = "a@b.co 9876543210";

        assertThat(new PiiMasker(new PiiProperties(true, false, true, true, true, true)).mask(text).text())
                .isEqualTo("a@b.co [PHONE]");
        assertThat(new PiiMasker(new PiiProperties(false, true, true, true, true, true)).mask(text).text())
                .isEqualTo(text);
    }
}
