package com.dan.homelense.service.utility;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Provider parsers operate only on bill text, never on customer identifiers. */
final class BillText {
    private BillText() {}
    static final String DATE = "(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\\.?[ \\t]+\\d{1,2},[ \\t]*\\d{4}";
    static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?";
    static Matcher match(String text, String regex, String label) {
        Matcher m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.MULTILINE).matcher(text);
        if (!m.find()) throw new IllegalArgumentException("Cannot identify " + label + ". Review or enter the bill manually.");
        return m;
    }
    static LocalDate date(String value) {
        // Providers use both full and abbreviated English month names, sometimes with periods.
        String v = value.replace(".", "").replaceAll("[ \\t]+", " ").trim();
        v = (v.substring(0,3) + v.substring(v.indexOf(' '))).replaceAll(",\\s*", ", ");
        return LocalDate.parse(v, new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMM d, uuuu")
                .toFormatter(Locale.ENGLISH));
    }
    static BigDecimal number(String value) {
        return new BigDecimal(value.replace(",", "").replace("$", "").replace(" ", "").replace("\t",""));
    }
    static LocalDate[] period(String text) {
        var m = match(text, "Billing Period[ \\t]*:?[ \\t]*("+DATE+")[ \\t]*[-–—][ \\t]*("+DATE+")", "billing period");
        return new LocalDate[]{date(m.group(1)), date(m.group(2))};
    }
    static BigDecimal charge(String section, String label) {
        // A PDF may put a sidebar on the same extracted line as the totals.
        return signedAmount(section, "(?:^|[ \\t])"+label+"[ \\t.]+", "[0-9,]+\\.[0-9]{2}", label);
    }
    static BigDecimal signedAmount(String text, String prefix, String digits, String label) {
        var m = match(text, prefix+"(-?\\$?[ \\t]*"+digits+")(?![0-9.])[ \\t]*(CR\\b)?\\*?(?=$|\\r?\\n|[ \\t]|[A-Za-z])", label);
        var value = number(m.group(1));
        return m.group(2) == null ? value : value.abs().negate();
    }
    static boolean contains(String text,String value) {
        return text.toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT));
    }
    static String normalize(String t) {
        return t.replace('\u00a0',' ').replace('\u202f',' ').replace("\r\n","\n");
    }
}
