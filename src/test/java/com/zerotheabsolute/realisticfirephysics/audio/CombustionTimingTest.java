package com.zerotheabsolute.realisticfirephysics.audio;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CombustionTimingTest {
    private static final int RATE = FireSynthesizer.SAMPLE_RATE;

    @Test
    void restingFlameDoesNotPulseAtTheMixingRateOrItsHarmonics() {
        var samples = new float[5 * RATE];
        // Isolate combustion from the irregular wood pops and the motion envelope.
        var still = new CombustionState(1, 1, 0, .4f, 0);
        for (long seed : new long[] {31, 881, 2742}) {
            var synth = new FireSynthesizer(seed);
            synth.update(still);
            synth.render(samples, 0, samples.length);
            double energy = 0;
            for (int i = RATE; i < samples.length; i++) energy += samples[i] * samples[i];
            double rms = Math.sqrt(energy / (samples.length - RATE));
            assertTrue(rms > .02 && rms < .04, "Keep the resting flame at its usual level");
            for (int hz : new int[] {36, 72, 108}) {
                assertTrue(pulseStrength(samples, hz) < .25, "Repetitive flame pulse at " + hz);
            }
        }
    }

    // Weight each phase by the energy in the sample-to-sample change. Sharp edges that occur
    // at the same phase add together, while irregular changes largely cancel.
    private static double pulseStrength(float[] samples, int hz) {
        double total = 0, cosine = 0, sine = 0;
        for (int i = RATE; i < samples.length; i++) {
            double change = samples[i] - samples[i - 1];
            double weight = change * change;
            double phase = 2 * Math.PI * hz * i / RATE;
            total += weight;
            cosine += weight * Math.cos(phase);
            sine += weight * Math.sin(phase);
        }
        return Math.hypot(cosine, sine) / total;
    }

    @Test
    void gustsRaiseFlameEnergyAndCalmAirLetsItSettle() {
        var synth = new FireSynthesizer(811);
        var still = new CombustionState(1, 1, 0, .3f, 0);
        var gust = new CombustionState(1, 1, 0, 5, 0);
        double rest = settledEnergy(synth, still);
        double motion = settledEnergy(synth, gust);
        double settled = settledEnergy(synth, still);
        assertTrue(motion > rest * 3);
        assertTrue(settled > rest * .65 && settled < rest * 1.35);
    }

    private static double settledEnergy(FireSynthesizer synth, CombustionState state) {
        float[] samples = new float[RATE];
        synth.update(state);
        synth.render(samples, 0, samples.length);
        synth.render(samples, 0, samples.length);
        double energy = 0;
        for (float sample : samples) energy += sample * sample;
        return energy;
    }
}
