package com.dan.homelense.service.impl;

import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import static com.dan.homelense.service.impl.Rules.check;

record FormattedNotes(String text, String format) {
    private static final JsonMapper JSON = new JsonMapper();
    private static final String INVALID = "Check the formatting of your notes.";
    private record Styles(String marks, String lists, List<Link> links) {}
    private record Link(int from, int to, String href) {}

    static FormattedNotes validate(String input, String format) {
        String text = input == null ? "" : input;
        check(text.length() <= 10000, "Keep notes within 10,000 characters.");
        if (format == null || format.isEmpty()) return new FormattedNotes(text, null);
        check(format.length() <= 100000, "Reduce the number or length of links in your notes.");

        // V10 stores just the per-character marks. Lists and links use a JSON envelope.
        Styles styles = format.startsWith("{") ? parse(format) : new Styles(format, null, null);
        if (styles.marks != null) {
            check(styles.marks.length() == text.length() && styles.marks.matches("[0-7]*"), INVALID);
        }
        if (styles.lists != null) {
            long lines = text.chars().filter(c -> c == '\n').count() + 1;
            check(styles.lists.length() == lines && styles.lists.matches("[-bn+]+")
                    && !styles.lists.startsWith("+") && !styles.lists.contains("-+"), INVALID);
        }
        if (styles.links != null) {
            int end = 0;
            for (Link link : styles.links) {
                check(link != null && link.from >= end && link.from < link.to && link.to <= text.length(), INVALID);
                check(validUrl(link.href), "Enter a valid HTTP or HTTPS link.");
                end = link.to;
            }
        }
        return new FormattedNotes(text, format);
    }

    private static Styles parse(String format) {
        try {
            return JSON.readValue(format, Styles.class);
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID);
        }
    }

    private static boolean validUrl(String value) {
        if (value == null || value.length() > 2048) return false;
        try {
            URI url = URI.create(value);
            return url.getHost() != null && ("https".equalsIgnoreCase(url.getScheme())
                    || "http".equalsIgnoreCase(url.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
