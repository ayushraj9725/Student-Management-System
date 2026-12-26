package com.student.management.students.util;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

public final class BirthDateWords {
    private static final String[] SMALL = {"", "one", "two", "three", "four", "five", "six", "seven", "eight",
            "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
    private static final String[] DAYS = {"", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth",
            "ninth", "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth", "seventeenth",
            "eighteenth", "nineteenth", "twentieth", "twenty-first", "twenty-second", "twenty-third", "twenty-fourth",
            "twenty-fifth", "twenty-sixth", "twenty-seventh", "twenty-eighth", "twenty-ninth", "thirtieth", "thirty-first"};

    private BirthDateWords() {}

    public static String format(LocalDate date) {
        String day = DAYS[date.getDayOfMonth()];
        return Character.toUpperCase(day.charAt(0)) + day.substring(1) + " "
                + date.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + words(date.getYear());
    }

    private static String words(int n) {
        if (n <= 0) return "";
        if (n < 20) return SMALL[n];
        if (n < 100) return TENS[n / 10] + (n % 10 == 0 ? "" : "-" + SMALL[n % 10]);
        int unit = n < 1000 ? 100 : 1000;
        return words(n / unit) + (unit == 100 ? " hundred" : " thousand")
                + (n % unit == 0 ? "" : " " + words(n % unit));
    }
}
