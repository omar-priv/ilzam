package com.ilzam.study;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** اختبارات محرك الرسائل — خالصة، بلا أندرويد. */
public class MotivationTest {

    @Test
    public void dreamFallsBackWhenEmpty() {
        assertEquals(Motivation.FALLBACK_DREAM, Motivation.dream(null));
        assertEquals(Motivation.FALLBACK_DREAM, Motivation.dream(""));
        assertEquals(Motivation.FALLBACK_DREAM, Motivation.dream("   "));
        assertEquals("معدل 95", Motivation.dream("  معدل 95 "));
    }

    @Test
    public void formatReplacesDreamPlaceholder() {
        String out = Motivation.format("بدي أوصل لـ {dream} بجهدي.", "تخصص هندسة");
        assertEquals("بدي أوصل لـ تخصص هندسة بجهدي.", out);

        String fallback = Motivation.format("بدي أوصل لـ {dream}.", "");
        assertEquals("بدي أوصل لـ " + Motivation.FALLBACK_DREAM + ".", fallback);
        assertFalse(fallback.contains("{dream}"));
    }

    @Test
    public void poolHasEnoughMessagesForEachCategory() {
        int[] cats = {Motivation.LOST, Motivation.START, Motivation.ESCAPE,
                Motivation.DIRTY, Motivation.TAMPER, Motivation.CLEAN, Motivation.FAILED};
        for (int c : cats) {
            assertTrue("فئة " + c + " ناقصة",
                    Motivation.pool(c, Motivation.TONE_BALANCED, true).length >= 8);
        }
    }

    @Test
    public void noRepeatWithinRecentWindow() {
        List<String> recent = new ArrayList<>();
        String last = null;
        for (int i = 0; i < 60; i++) {
            Motivation.Msg m = Motivation.pick(Motivation.CLEAN,
                    Motivation.TONE_BALANCED, true, "معدلي", recent, i * 37L);
            assertFalse("تكررت " + m.raw, recent.contains(m.raw));
            assertFalse(m.text.contains("{dream}"));
            recent.add(m.raw);
            while (recent.size() > 8) recent.remove(0);
            last = m.raw;
        }
        assertTrue(last != null && !last.isEmpty());
    }

    @Test
    public void recoversWhenAllMessagesAlreadySeen() {
        String[] pool = Motivation.pool(Motivation.START, Motivation.TONE_BALANCED, true);
        List<String> recent = new ArrayList<>();
        for (String s : pool) recent.add(s);
        Motivation.Msg m = Motivation.pick(Motivation.START, Motivation.TONE_BALANCED,
                true, "", recent, 3L);
        assertTrue(m.raw.length() > 0);
        assertFalse("لازم ما يكرر آخر رسالة", m.raw.equals(recent.get(recent.size() - 1)));
    }

    @Test
    public void roastOffGivesSoftPool() {
        String[] hard = Motivation.pool(Motivation.TAMPER, Motivation.TONE_ROAST, true);
        String[] soft = Motivation.pool(Motivation.TAMPER, Motivation.TONE_BALANCED, false);
        assertTrue(hard.length > 0);
        assertTrue(soft.length > 0);
        for (String s : soft) {
            assertFalse("نص بهدلة تسرب والبهدلة مطفيّة",
                    s.contains("بتغش") || s.contains("بتحارب النظام"));
        }
    }

    @Test
    public void calmToneNeverUsesHardPool() {
        String[] calm = Motivation.pool(Motivation.ESCAPE, Motivation.TONE_CALM, true);
        String[] balanced = Motivation.pool(Motivation.ESCAPE, Motivation.TONE_BALANCED, true);
        // في نبرة هادئة ما في "رجعت لإنستقرام" الحادة
        for (String s : calm) assertFalse(s.contains("رجعت لإنستقرام"));
        assertEquals("نبرة متوازنة + بهدلة مفعّلة = الحادة",
                balanced.length, Motivation.pool(Motivation.ESCAPE,
                        Motivation.TONE_BALANCED, true).length);
    }

    @Test
    public void roastHeavyDiffersFromBalancedForEscape() {
        String[] heavy = Motivation.pool(Motivation.ESCAPE, Motivation.TONE_ROAST, true);
        String[] soft = Motivation.pool(Motivation.ESCAPE, Motivation.TONE_CALM, true);
        assertTrue(heavy.length > soft.length);
    }
}
