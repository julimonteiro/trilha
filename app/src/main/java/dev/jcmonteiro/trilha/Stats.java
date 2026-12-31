package dev.jcmonteiro.trilha;

import java.util.Set;

final class Stats {
    /** Consecutive days ending today, or yesterday (today can still be done). */
    static int streak(Set<Long> days, long today) {
        long day = days.contains(today) ? today : today - 1;
        int n = 0;
        while (days.contains(day - n)) n++;
        return n;
    }
}
