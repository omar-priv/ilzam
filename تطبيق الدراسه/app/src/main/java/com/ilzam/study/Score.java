package com.ilzam.study;

/**
 * حساب خالص بلا أي اعتماد على Android — قابل للاختبار على JVM (src/test).
 * كل الأرقام هون، و Store/Achieve بس بيمرّروا البيانات.
 */
public final class Score {

    public static final String[] RANKS = {"مبتدئ", "ملتزم", "منضبط", "فولاذي", "أسطورة"};
    public static final int[] RANK_AT = {0, 100, 300, 600, 1000};

    public static final int PENALTY_BREAK = 15;
    public static final int PENALTY_FAIL = 5;
    public static final int PENALTY_DIRTY = 5;
    public static final int BONUS_STREAK = 10;

    private Score() {
    }

    /**
     * نقاط الالتزام الإجمالية.
     * dirtySessions = جلسات مكتملة فيها ٣ خروجات أو أكثر (وقتها بينحسب، بس بتنقص من النقاط).
     * أي مجموع سالب بيرجع صفر — ما في نقاط سلبية.
     */
    public static int points(int minutes, int breaks, int fails, int streak, int dirtySessions) {
        int p = minutes
                - breaks * PENALTY_BREAK
                - fails * PENALTY_FAIL
                - Math.max(0, dirtySessions) * PENALTY_DIRTY
                + streak * BONUS_STREAK;
        return Math.max(0, p);
    }

    /** جلسة نظيفة ١٠٠٪: مكتملة، ناجحة، بلا خروج، بلا تعطيل قفل، وبلا تلاعب. */
    public static boolean clean(boolean finished, boolean failed,
                                int exits, int guardOff, boolean tampered) {
        return finished && !failed && exits == 0 && guardOff == 0 && !tampered;
    }

    public static int rankIndex(int points) {
        for (int i = RANK_AT.length - 1; i >= 0; i--) {
            if (points >= RANK_AT[i]) return i;
        }
        return 0;
    }

    public static String rankName(int points) {
        return RANKS[rankIndex(points)];
    }

    public static int rankFloor(int points) {
        return RANK_AT[rankIndex(points)];
    }

    public static int rankNext(int points) {
        int i = rankIndex(points);
        return i >= RANK_AT.length - 1 ? RANK_AT[RANK_AT.length - 1] : RANK_AT[i + 1];
    }

    public static float rankProgress(int points) {
        int floor = rankFloor(points);
        int next = rankNext(points);
        if (next <= floor) return 1f;
        return Math.max(0f, Math.min(1f, (points - floor) / (float) (next - floor)));
    }

    /**
     * نقاط جلسة واحدة (بطاقة النهاية). الجلسة الفاشلة = صفر، والحد الأدنى صفر.
     */
    public static int sessionPoints(int doneMin, boolean failed, boolean clean,
                                    boolean hasEndPhoto, int exits, int guardOff, boolean tampered) {
        if (failed) return 0;
        int p = Math.max(0, doneMin);
        if (clean) p += 15;
        if (hasEndPhoto) p += 5;
        p -= Math.max(0, exits) * 5;
        p -= Math.max(0, guardOff) * 10;
        if (tampered) p -= 15;
        return Math.max(0, p);
    }
}
