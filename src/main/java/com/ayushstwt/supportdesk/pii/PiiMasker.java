package com.ayushstwt.supportdesk.pii;

import com.ayushstwt.supportdesk.config.PiiProperties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Replaces personal data with placeholders. Short numbers, such as order numbers, are left alone. */
@Component
@RequiredArgsConstructor
public class PiiMasker {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    // American Express grouping, 16 or 19 digits in fours, or an unbroken run
    private static final Pattern CARD = Pattern.compile("(?<!\\d)(?:\\d{4}[ -]?\\d{6}[ -]?\\d{5}"
            + "|\\d{4}[ -]?\\d{4}[ -]?\\d{4}[ -]?\\d{4}(?:[ -]?\\d{3})?|\\d{13,19})(?!\\d)");
    private static final Pattern AADHAAR =
            Pattern.compile("(?<![+\\d])(?<!\\d )\\d{4} ?\\d{4} ?\\d{4}(?!\\d)(?! \\d{4})");
    // Indian mobile numbers, with an optional +91, 91 or 0 prefix
    private static final Pattern PHONE = Pattern.compile("(?<![\\w+])(?:\\+91[ -]?|91[ -]?|0)?"
            + "(?:[6-9]\\d{4}[ -]?\\d{5}|[6-9]\\d{2}[ -]\\d{3}[ -]\\d{4})(?!\\d)");
    private static final Pattern PAN = Pattern.compile("(?i)\\b[A-Z]{5}\\d{4}[A-Z]\\b");

    private final PiiProperties properties;

    public record Result(String text, int count) {
    }

    public Result mask(String text) {
        if (!properties.enabled() || text == null) {
            return new Result(text, 0);
        }
        AtomicInteger count = new AtomicInteger();
        String masked = text;
        // Longer number formats go first, so that a phone pattern cannot take part of them
        if (properties.email()) {
            masked = replace(EMAIL, masked, match -> "[EMAIL]", count);
        }
        if (properties.card()) {
            masked = replace(CARD, masked, PiiMasker::maskCard, count);
        }
        if (properties.aadhaar()) {
            masked = replace(AADHAAR, masked,
                    match -> Checksums.verhoeff(digits(match)) ? "[AADHAAR]" : match, count);
        }
        if (properties.phone()) {
            masked = replace(PHONE, masked, match -> "[PHONE]", count);
        }
        if (properties.pan()) {
            masked = replace(PAN, masked, match -> "[PAN]", count);
        }
        return new Result(masked, count.get());
    }

    private static String maskCard(String match) {
        String digits = digits(match);
        if (Checksums.luhn(digits)) {
            return "[CARD]";
        }
        // A 16 digit card may be followed by an unrelated three digit number
        if (digits.length() == 19 && Checksums.luhn(digits.substring(0, 16))) {
            int end = 0;
            for (int seen = 0; seen < 16; end++) {
                if (Character.isDigit(match.charAt(end))) {
                    seen++;
                }
            }
            return "[CARD]" + match.substring(end);
        }
        return match;
    }

    private static String replace(Pattern pattern, String text, UnaryOperator<String> replacement,
                                  AtomicInteger count) {
        return pattern.matcher(text).replaceAll((MatchResult match) -> {
            String result = replacement.apply(match.group());
            if (!result.equals(match.group())) {
                count.incrementAndGet();
            }
            return java.util.regex.Matcher.quoteReplacement(result);
        });
    }

    private static String digits(String value) {
        return value.replaceAll("\\D", "");
    }
}
