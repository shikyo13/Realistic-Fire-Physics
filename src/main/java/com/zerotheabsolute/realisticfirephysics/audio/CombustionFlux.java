package com.zerotheabsolute.realisticfirephysics.audio;

import java.util.SplittableRandom;

/**
 * Reduced fuel-mixing reactors supplying the heat-release term of the combustion sound equation.
 */
public final class CombustionFlux {
    public static final int STEPS_PER_SECOND = 360;
    private static final int REACTORS = 12;
    private static final double STEP = 1.0 / STEPS_PER_SECOND;
    private static final double CALM_MIXING_RATE = 36;
    private static final double TURBULENT_MIXING_RATE = 240;
    private static final double CALM_MIXING_RESPONSE = 45;
    private static final double TURBULENT_MIXING_RESPONSE = 95;
    private static final double CALM_FLUCTUATION = .18;
    private static final double FLOW_FLUCTUATION = .65;
    private static final double CONTROL_RESPONSE = 1 - Math.exp(-STEP * 25);
    private static final double THERMAL_RESPONSE = 1 - Math.exp(-STEP * 14);
    private static final double BASE_REACTION_RATE = 28;
    private final double[] fuel = new double[REACTORS];
    private final double[] mixing = new double[REACTORS];
    private final double[] mixingTarget = new double[REACTORS];
    private final double[] temperature = new double[REACTORS];
    private final double[] untilMix = new double[REACTORS];
    private final double[] phaseOffset = new double[REACTORS];
    private final SplittableRandom random, timing;
    private CombustionState target = CombustionState.SILENT;
    private double heat, supply, moisture, airflow;

    public CombustionFlux(long seed) {
        random = new SplittableRandom(seed);
        timing = new SplittableRandom(seed ^ 0xd1b54a32d192ed03L);
        // A common onset puts a regular 36 Hz pulse in the pressure derivative. Give each
        // reactor its own slot in the cycle and vary the onset within that slot.
        for (int i = 0; i < REACTORS; i++) {
            phaseOffset[i] = timing.nextDouble() / REACTORS;
            untilMix[i] = (double) i / REACTORS + phaseOffset[i];
        }
    }

    public void update(CombustionState state) {
        target = state;
    }

    public double next() {
        heat += (target.heat() - heat) * CONTROL_RESPONSE;
        supply += (target.fuel() - supply) * CONTROL_RESPONSE;
        moisture += (target.moisture() - moisture) * CONTROL_RESPONSE;
        airflow += (target.airflow() - airflow) * CONTROL_RESPONSE;
        double flux = 0;
        double ventilation = 1 + .13 * airflow;
        double activity = CombustionAirflow.activity(airflow);
        double fluctuation = CALM_FLUCTUATION + FLOW_FLUCTUATION * activity;
        double response =
                1
                        - Math.exp(
                                -STEP
                                        * (CALM_MIXING_RESPONSE
                                                + (TURBULENT_MIXING_RESPONSE - CALM_MIXING_RESPONSE)
                                                        * activity));
        double advance =
                STEP * (CALM_MIXING_RATE + (TURBULENT_MIXING_RATE - CALM_MIXING_RATE) * activity);
        for (int i = 0; i < REACTORS; i++) {
            double targetMix = mixingTarget[i];
            untilMix[i] -= advance;
            if (untilMix[i] <= 0) {
                // During gusts, ease in late changes for the fraction of this step they missed.
                double previous = targetMix;
                targetMix = mixingTarget[i] = random.nextDouble(-1, 1);
                double beforeChange = 1 + untilMix[i] / advance;
                targetMix += (previous - targetMix) * (.5 * activity) * beforeChange;

                // Carry the overshoot so the event rate follows the wind without clock drift.
                double offset = timing.nextDouble() / REACTORS;
                untilMix[i] += 1 - phaseOffset[i] + offset;
                phaseOffset[i] = offset;
            }
            mixing[i] += (targetMix - mixing[i]) * response;
            double oxygen = Math.max(.05, ventilation + fluctuation * mixing[i]);
            double thermalTarget = heat * (1 - .7 * moisture);
            temperature[i] += (thermalTarget - temperature[i]) * THERMAL_RESPONSE;
            double reaction = BASE_REACTION_RATE * oxygen * Math.max(0, temperature[i] - .12);
            double injected = supply * heat * STEP * (1 + .18 * mixing[i]);
            fuel[i] += injected;
            double consumed = fuel[i] * (1 - Math.exp(-reaction * STEP));
            fuel[i] -= consumed;
            flux += consumed / STEP;
        }
        return flux / REACTORS;
    }
}
