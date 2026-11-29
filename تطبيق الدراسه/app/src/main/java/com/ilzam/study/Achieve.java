package com.ilzam.study;

/** حسابات التحفيز: نقاط الجلسة، الشارة النظيفة، والملاحظة الصادقة. */
public final class Achieve {

    private Achieve() {
    }

    /** نقاط الجلسة: الوقت + مكافأة النظافة + مكافأة صورة النهاية − العقوبات. */
    public static int sessionPoints(Store.Rec r) {
        if (r == null) return 0;
        boolean clean = Store.clean(r);
        boolean endPhoto = r.photoEnd != null && !r.photoEnd.isEmpty();
        return Score.sessionPoints(r.doneMin, r.failed, clean, endPhoto,
                r.exits, r.guardOff, r.tampered);
    }

    public static boolean clean(Store.Rec r) {
        return Store.clean(r);
    }

    /** ملاحظة قصيرة صادقة حسب أداء الجلسة. */
    public static String note(Store store, Store.Rec r) {
        if (r == null) return "";

        if (r.failed) {
            if (r.exits >= 3) return "وقفت قبل الوقت وخرجت " + r.exits + " مرات. "
                    + "الجلسة الجاية: قصّرها ٢٥ دقيقة وخلّي التلفون بغرفة تانية.";
            if (r.guardOff > 0) return "انطفت خدمة القفل — بلا حجب الجلسة بتصير وعد، مو نظام.";
            return "وقفت قبل الوقت. الوقت اللي انحسب " + Ui.span(r.doneMin)
                    + "، بس السلسلة رجعت صفر.";
        }

        if (r.tampered) {
            return "الوقت انحسب من ساعة التشغيل، بس ساعة الجهاز تغيّرت أثناء الجلسة. "
                    + "ما بينفع نقصّص الجلسة من إعدادات النظام.";
        }
        if (r.guardOff > 0) {
            return "خلصت الجلسة، بس خدمة القفل انطفت " + r.guardOff
                    + " مرة. الإنجاز محسوب، والحماية كانت ناقصة.";
        }
        if (r.exits == 0) {
            return "جلسة نظيفة ١٠٠٪: ما خرجت ولا مرة، ولا حاولت تكسر القفل. "
                    + "هاي الجلسة النموذج اللي بتبني عليه.";
        }
        if (r.exits <= 2) {
            return "خرجت " + r.exits + " مرة بس رجعت وكمّلت — لهيك الجلسة محسوبة. "
                    + "قلّل مرة وحدة المرة الجاية.";
        }
        return "خرجت " + r.exits + " مرة. الوقت محسوب، بس جلسة فيها هالعدد ما بتحسب للسلسلة. "
                + "جرّب تبدأ بـ ٢٥ دقيقة بلا خروج.";
    }

    /** عنوان بطاقة النهاية. */
    public static String title(Store.Rec r) {
        if (r == null) return "خلصت";
        if (r.failed) return "جلسة مكسورة";
        return "خلصت " + Ui.span(r.doneMin);
    }
}
