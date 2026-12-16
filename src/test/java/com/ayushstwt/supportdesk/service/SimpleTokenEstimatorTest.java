package com.ayushstwt.supportdesk.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SimpleTokenEstimatorTest {

    private final SimpleTokenEstimator estimator = new SimpleTokenEstimator();

    @ParameterizedTest
    @CsvSource({"'',0", "a,1", "abcd,1", "abcde,2", "abcdefgh,2"})
    void roundsCharactersDividedByFourUp(String text, int expected) {
        assertThat(estimator.estimate(text)).isEqualTo(expected);
    }

    @Test
    void treatsNullAsEmpty() {
        assertThat(estimator.estimate(null)).isZero();
    }
}
