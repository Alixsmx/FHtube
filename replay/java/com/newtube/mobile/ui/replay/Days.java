package com.newtube.mobile.ui.replay;

import java.util.Calendar;

/** Days counted from 1 January 1970: java.time needs Android 8 and the app runs on 7. */
final class Days {
    static final String[] MONTHS = {"styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec", "lipiec", "sierpień", "wrzesień", "październik", "listopad", "grudzień"};
    static final String[] MONTHS_OF = {"stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia"};
    static final String[] MONTHS_SHORT = {"sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru"};
    static final String[] WEEKDAYS = {"poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela"};
    static final String[] WEEKDAYS_ON = {"w poniedziałki", "we wtorki", "w środy", "w czwartki", "w piątki", "w soboty", "w niedziele"};

    private Days() {
    }

    static int today() {
        Calendar now = Calendar.getInstance();
        return of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
    }

    /** {@code month} from 1. Proleptic Gregorian, as java.time counts. */
    static int of(int year, int month, int day) {
        int y = month <= 2 ? year - 1 : year;
        int era = Math.floorDiv(y, 400);
        int ofEra = y - era * 400;
        int ofYear = (153 * (month + (month > 2 ? -3 : 9)) + 2) / 5 + day - 1;
        return era * 146_097 + ofEra * 365 + ofEra / 4 - ofEra / 100 + ofYear - 719_468;
    }

    /** {year, month from 1, day of the month}. */
    static int[] parts(int day) {
        int z = day + 719_468;
        int era = Math.floorDiv(z, 146_097);
        int ofEra = z - era * 146_097;
        int yearOfEra = (ofEra - ofEra / 1460 + ofEra / 36_524 - ofEra / 146_096) / 365;
        int ofYear = ofEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100);
        int m = (5 * ofYear + 2) / 153;
        int month = m < 10 ? m + 3 : m - 9;
        return new int[] {yearOfEra + era * 400 + (month <= 2 ? 1 : 0), month, ofYear - (153 * m + 2) / 5 + 1};
    }

    /** 0 for Monday. */
    static int weekday(int day) {
        return Math.floorMod(day + 3, 7);
    }

    static int length(int year, int month) {
        return month == 12 ? 31 : of(year, month + 1, 1) - of(year, month, 1);
    }

    /** "3 grudnia". */
    static String say(int day) {
        int[] p = parts(day);
        return p[2] + " " + MONTHS_OF[p[1] - 1];
    }
}
