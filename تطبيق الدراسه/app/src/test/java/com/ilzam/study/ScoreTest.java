package com.ilzam.study;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * اختبارات منطق الحساب (نقاط/رتب/جلسة نظيفة) — JVM فقط، بلا Android.
 * ما بتلمس Store ولا SharedPreferences، فما بتغيّر أي عقد قديم.
 */
public class ScoreTest {

    @Test
    public void pointsFloorAtZero() {
        assertEquals(0, Score.points(0, 0, 0, 0, 0));
        // استغلال: كسر قفل كثير لازم يوصل صفر، مو سالب
        assertEquals(0, Score.points(10, 5, 0, 0, 0));
        assertEquals(0, Score.points(0, 0, 100, 0, 0));
    }

    @Test
    public void pointsFormula() {
        // ١٢٠ دقيقة + سلسلة ٣ أيام × ١٠
        assertEquals(150, Score.points(120, 0, 0, 3, 0));
        // ١٠٠ − فشلتين ×٥ − جلسة قذرة ×٥
        assertEquals(85, Score.points(100, 0, 2, 0, 1));
        // الكسر أغلى من الفشل
        assertEquals(70, Score.points(100, 2, 0, 0, 0));
    }

    @Test
    public void rankBoundaries() {
        assertEquals(0, Score.rankIndex(0));
        assertEquals(0, Score.rankIndex(99));
        assertEquals(1, Score.rankIndex(100));
        assertEquals(1, Score.rankIndex(299));
        assertEquals(2, Score.rankIndex(300));
        assertEquals(2, Score.rankIndex(599));
        assertEquals(3, Score.rankIndex(600));
        assertEquals(3, Score.rankIndex(999));
        assertEquals(4, Score.rankIndex(1000));
        assertEquals(4, Score.rankIndex(99999));
    }

    @Test
    public void rankNamesAndProgress() {
        assertEquals("مبتدئ", Score.rankName(0));
        assertEquals("ملتزم", Score.rankName(100));
        assertEquals("منضبط", Score.rankName(300));
        assertEquals("فولاذي", Score.rankName(600));
        assertEquals("أسطورة", Score.rankName(1000));

        assertEquals(0f, Score.rankProgress(100), 0.001f);
        assertEquals(0.5f, Score.rankProgress(200), 0.001f);
        assertEquals(1f, Score.rankProgress(1000), 0.001f);
        assertEquals(1f, Score.rankProgress(5000), 0.001f);
    }

    @Test
    public void cleanRules() {
        assertTrue(Score.clean(true, false, 0, 0, false));
        assertFalse(Score.clean(false, false, 0, 0, false));  // ما خلصت
        assertFalse(Score.clean(true, true, 0, 0, false));     // فاشلة
        assertFalse(Score.clean(true, false, 1, 0, false));    // خروج
        assertFalse(Score.clean(true, false, 0, 1, false));    // قفل مطفي
        assertFalse(Score.clean(true, false, 0, 0, true));     // تلاعب
    }

    @Test
    public void sessionPointsCases() {
        // نظيفة بلا صورة نهاية
        assertEquals(40, Score.sessionPoints(25, false, true, false, 0, 0, false));
        // نظيفة + صورة نهاية
        assertEquals(45, Score.sessionPoints(25, false, true, true, 0, 0, false));
        // خروجين
        assertEquals(15, Score.sessionPoints(25, false, false, false, 2, 0, false));
        // خروجات كثيرة → صفر، مو سالب
        assertEquals(0, Score.sessionPoints(10, false, false, false, 5, 0, false));
        // فاشلة = صفر مهما كان الوقت
        assertEquals(0, Score.sessionPoints(60, true, false, true, 0, 0, false));
        // تعطيل القفل مرتين
        assertEquals(5, Score.sessionPoints(25, false, false, false, 0, 2, false));
        // تلاعب بالساعة
        assertEquals(10, Score.sessionPoints(25, false, false, false, 0, 0, true));
    }

    @Test
    public void penaltiesNeverOverflowInt() {
        int p = Score.points(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertTrue(p >= 0);
    }
}
