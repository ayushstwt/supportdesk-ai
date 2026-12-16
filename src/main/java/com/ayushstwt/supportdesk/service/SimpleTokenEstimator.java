package com.ayushstwt.supportdesk.service;

import org.springframework.stereotype.Component;

/** Assumes about four characters per token. This undercounts many non-Latin scripts. */
@Component
public class SimpleTokenEstimator implements TokenEstimator {

    private static final int CHARS_PER_TOKEN = 4;

    @Override
    public int estimate(String text) {
        return text == null ? 0 : Math.ceilDiv(text.length(), CHARS_PER_TOKEN);
    }
}
