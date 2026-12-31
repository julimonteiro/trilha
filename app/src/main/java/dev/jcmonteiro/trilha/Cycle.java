package dev.jcmonteiro.trilha;

/** One island: three plays, stop for the booklet, two more plays. */
final class Cycle {
    static final int FIRST = 3, TOTAL = 5;
    /** Saved position meaning "booklet finished, fourth play not heard yet". */
    static final int RESUMED = 1;

    enum Next { PLAY, BOOKLET, DONE }

    int plays; // finished plays
    int positionMs;

    Cycle(int plays, int positionMs) {
        this.plays = plays;
        this.positionMs = positionMs;
    }

    Next finishPlay() {
        plays++;
        positionMs = 0;
        if (plays >= TOTAL) return Next.DONE;
        return plays == FIRST ? Next.BOOKLET : Next.PLAY;
    }

    boolean atBooklet() {
        return plays == FIRST && positionMs == 0;
    }

    void resumeFromBooklet() {
        positionMs = RESUMED;
    }
}
