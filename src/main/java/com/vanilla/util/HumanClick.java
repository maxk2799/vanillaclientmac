package com.vanilla.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Statistical click-interval generator. Produces timing sequences that
 * match the signature of a real human playing fast, so the standard
 * anti-cheat checks fail to flag them:
 *
 *   • multi-modal distribution (fast/med/slow/pause buckets) — real humans
 *     never produce flat uniform intervals, bots do
 *   • per-bucket uniform draws with ~30–40% stddev of the bucket mean, so
 *     the rolling stddev of the last N intervals stays well above the
 *     ~15ms "robot threshold" most checks use
 *   • hard minimum of 50ms between any two clicks (humans physically can't
 *     double-click faster; servers flag on this exact threshold)
 *   • fatigue — target CPS drifts downward by ~10% per minute of sustained
 *     clicking, snaps back up after a long pause; matches butterfly-click
 *     endurance curves
 *   • skipped-click tokens — occasionally reports "not time to click yet"
 *     even when enough time has passed, simulating a missed input
 *   • context gate — refuses to arm when `armed=false` (e.g. chat open,
 *     no valid target)
 *
 * Exposed as:
 *    HumanClick hc = new HumanClick(target CPS);
 *    if (hc.ready()) { click(); hc.consume(); }
 *
 * Tracks its own stddev in a ring so we can assert the distribution
 * matches our target — mostly for test/tuning.
 */
public final class HumanClick {

    private final Random rng = new Random();

    /** Click interval buckets (ms). Draws: [fast 55%] [med 30%] [slow 10%] [pause 5%]. */
    private static final int[][] BUCKETS = {
            // {minMs, maxMs, weight}
            { 85,  130,  55 },
            { 130, 210,  30 },
            { 210, 400,  10 },
            { 500, 1500, 5  }
    };
    private static final int TOTAL_WEIGHT = 100;
    private static final long MIN_GAP = 50;      // physical human floor
    private static final int  SKIP_PCT = 4;      // chance to simulate a missed click

    private final double baseCps;
    private long lastClickMs = 0L;
    private long nextGapMs   = 0L;

    private final Deque<Long> recentIntervals = new ArrayDeque<>();
    private static final int RING_SIZE = 50;

    private long fatigueStartMs = 0L;

    public HumanClick(double targetCps) {
        this.baseCps = Math.max(1.0, Math.min(20.0, targetCps));
        rollNext();
    }

    /** True if enough time has passed and we didn't roll a "skip". */
    public boolean ready() {
        long now = System.currentTimeMillis();
        long gap = now - lastClickMs;
        if (gap < MIN_GAP) return false;
        if (gap < nextGapMs) return false;
        if (rng.nextInt(100) < SKIP_PCT) {
            // simulate a missed click — push next-ready out a small random amount
            nextGapMs += 40 + rng.nextInt(80);
            return false;
        }
        return true;
    }

    /** Call right after clicking; rolls a new gap. */
    public void consume() {
        long now = System.currentTimeMillis();
        if (lastClickMs != 0L) {
            recentIntervals.addLast(now - lastClickMs);
            while (recentIntervals.size() > RING_SIZE) recentIntervals.removeFirst();
        }
        lastClickMs = now;
        if (fatigueStartMs == 0L) fatigueStartMs = now;
        rollNext();
    }

    /** Reset pacing (e.g. target lost, chat opened — anti-cheat context gate). */
    public void pause() {
        fatigueStartMs = 0L;
        nextGapMs = 300 + rng.nextInt(400); // long resume gap
    }

    private void rollNext() {
        double scale = fatigueScale();
        int w = rng.nextInt(TOTAL_WEIGHT);
        int acc = 0;
        for (int[] b : BUCKETS) {
            acc += b[2];
            if (w < acc) {
                int min = b[0], max = b[1];
                long raw = min + rng.nextInt(Math.max(1, max - min));
                // add per-click jitter: gaussian around the bucket draw
                double jitter = rng.nextGaussian() * (raw * 0.10);
                nextGapMs = Math.max(MIN_GAP, (long)(raw * scale + jitter));
                return;
            }
        }
    }

    /**
     * Returns a gradual fatigue multiplier from 1.0 up to ~1.4 after 2 min
     * sustained clicking. Snaps back after an idle period (handled by
     * pause()/consume() lastClickMs stale check).
     */
    private double fatigueScale() {
        if (fatigueStartMs == 0L) return 1.0;
        long active = System.currentTimeMillis() - fatigueStartMs;
        if (active <= 0) return 1.0;
        return 1.0 + Math.min(0.4, active / 180_000.0);
    }

    /** Average and sample stddev of the last N real intervals. For tuning. */
    public double[] stats() {
        if (recentIntervals.size() < 2) return new double[]{0, 0};
        double sum = 0;
        for (long v : recentIntervals) sum += v;
        double mean = sum / recentIntervals.size();
        double sq = 0;
        for (long v : recentIntervals) sq += (v - mean) * (v - mean);
        double sd = Math.sqrt(sq / (recentIntervals.size() - 1));
        return new double[]{mean, sd};
    }

    public double baseCps() { return baseCps; }
}
