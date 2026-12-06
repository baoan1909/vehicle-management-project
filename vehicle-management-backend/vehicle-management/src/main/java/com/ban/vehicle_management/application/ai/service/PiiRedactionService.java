package com.ban.vehicle_management.application.ai.service;

import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class PiiRedactionService {

    private static final Pattern EMAIL = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:\\+?84|0)(?:\\d[ .-]?){8,10}\\d(?!\\d)");
    private static final Pattern TOKEN = Pattern.compile("(?i)\\b(?:bearer|token|password|refresh_token|access_token)\\s*[:=]\\s*\\S+");
    private static final Pattern ID_NUMBER = Pattern.compile("\\b\\d{9,12}\\b");
    private static final Pattern PAYMENT_CARD = Pattern.compile("\\b(?:\\d[ -]*?){13,19}\\b");
    private static final Pattern UUID_IDENTIFIER = Pattern.compile(
            "(?i)(?<![a-z0-9_-])[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?![a-z0-9_-])");
    private static final Pattern LICENSE_PLATE = Pattern.compile(
            "(?<![A-Z0-9])(?:80[- .]?\\d{3}[- .]?(?:NG|QT|CV|NN)[- .]?\\d{2,3}"
                    + "|\\d{2}[A-Z](?:[A-Z]|\\d)?[- .]?(?:\\d{4}|\\d{3}(?:[ .]?\\d{2})))(?![A-Z0-9])",
            Pattern.CASE_INSENSITIVE
    );

    public RedactionResult redact(String value) {
        if (value == null || value.isBlank()) {
            return new RedactionResult("", false, false);
        }
        String redacted = value;
        boolean sensitivePayment = !replaceOutsideUuid(redacted, PAYMENT_CARD, "[PAYMENT_DATA_REDACTED]").equals(redacted);
        redacted = TOKEN.matcher(redacted).replaceAll("[SECRET_REDACTED]");
        redacted = EMAIL.matcher(redacted).replaceAll("[EMAIL_REDACTED]");
        redacted = replaceOutsideUuid(redacted, PHONE, "[PHONE_REDACTED]");
        redacted = replaceOutsideUuid(redacted, PAYMENT_CARD, "[PAYMENT_DATA_REDACTED]");
        redacted = replaceOutsideUuid(redacted, ID_NUMBER, "[ID_REDACTED]");
        redacted = replaceOutsideUuid(redacted, LICENSE_PLATE, "[LICENSE_PLATE_REDACTED]");
        return new RedactionResult(redacted, !redacted.equals(value), sensitivePayment);
    }

    /** Public contact values remain visible only in grounded output with cited evidence.
     * Input/tool redaction continues to use the strict redact method above. */
    public RedactionResult redactGroundedPublicContacts(String value, java.util.Set<String> approved,
            java.util.List<String> citedEvidence) {
        if (value == null || value.isBlank() || approved == null || approved.isEmpty()
                || citedEvidence == null || citedEvidence.isEmpty()) return redact(value);
        java.util.Set<String> allowed = new java.util.HashSet<>();
        for (String item : approved) {
            if (item != null && (EMAIL.matcher(item).matches() || PHONE.matcher(item).matches()))
                allowed.add(item.toLowerCase(java.util.Locale.ROOT));
        }
        java.util.Set<String> evidenced = new java.util.HashSet<>();
        for (String source : citedEvidence) {
            if (source == null) continue;
            for (Pattern pattern : java.util.List.of(EMAIL, PHONE)) {
                var matcher = pattern.matcher(source);
                while (matcher.find()) {
                    if (standaloneContact(source, matcher.start(), matcher.end()))
                        evidenced.add(matcher.group().toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        allowed.retainAll(evidenced);
        boolean payment = !replaceOutsideUuid(value, PAYMENT_CARD, "[PAYMENT_DATA_REDACTED]").equals(value);
        // Secrets and payment data are never eligible for the contact exception.
        String prepared = TOKEN.matcher(value).replaceAll("[SECRET_REDACTED]");
        prepared = replaceOutsideUuid(prepared, PAYMENT_CARD, "[PAYMENT_DATA_REDACTED]");
        java.util.Map<String, String> protectedValues = new java.util.LinkedHashMap<>();
        for (Pattern pattern : java.util.List.of(EMAIL, PHONE)) {
            var matcher = pattern.matcher(prepared);
            StringBuffer output = new StringBuffer();
            while (matcher.find()) {
                String candidate = matcher.group();
                if (!allowed.contains(candidate.toLowerCase(java.util.Locale.ROOT))
                        || !standaloneContact(prepared, matcher.start(), matcher.end())) continue;
                String placeholder;
                do {
                    placeholder = "PUBLICCONTACT" + java.util.UUID.randomUUID().toString()
                            .replace("-", "").replace('0', 'g').replace('1', 'h').replace('2', 'i')
                            .replace('3', 'j').replace('4', 'k').replace('5', 'l').replace('6', 'm')
                            .replace('7', 'n').replace('8', 'o').replace('9', 'p');
                } while (value.contains(placeholder) || protectedValues.containsKey(placeholder));
                protectedValues.put(placeholder, candidate);
                matcher.appendReplacement(output, java.util.regex.Matcher.quoteReplacement(placeholder));
            }
            matcher.appendTail(output);
            prepared = output.toString();
        }
        String result = redact(prepared).value();
        for (var entry : protectedValues.entrySet()) result = result.replace(entry.getKey(), entry.getValue());
        return new RedactionResult(result, !result.equals(value), payment);
    }

    /** A canonical business identifier is not a PAN, phone, plate or identity number.
     * Secret assignments are still redacted before this exception is applied. */
    private static String replaceOutsideUuid(String value, Pattern pattern, String replacement) {
        var matches = pattern.matcher(value);
        StringBuffer output = new StringBuffer();
        while (matches.find()) {
            var identifiers = UUID_IDENTIFIER.matcher(value);
            boolean identifierPart = false;
            while (identifiers.find()) {
                if (identifiers.start() <= matches.start() && identifiers.end() >= matches.end()) {
                    identifierPart = true;
                    break;
                }
            }
            if (!identifierPart) matches.appendReplacement(output, replacement);
        }
        return matches.appendTail(output).toString();
    }

    private static boolean standaloneContact(String value, int start, int end) {
        return (start == 0 || !identifierCharacter(value.charAt(start - 1)))
                && (end == value.length() || !identifierCharacter(value.charAt(end)));
    }

    private static boolean identifierCharacter(char value) {
        return Character.isLetterOrDigit(value) || value == '_' || value == '-';
    }

    public record RedactionResult(String value, boolean redacted, boolean sensitivePayment) {
    }
}
