package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

import java.util.Arrays;
import java.util.Random;

final class FunTimeProfiles {
    private static final FunTimeProfile[] PROFILES = new FunTimeProfile[]{
        new FunTimeProfile(
            0.0139691, 0.2433168, 0.1259618, new double[]{1.7995605, 8.850098, 3.0002441}, new double[]{-0.8999939, -5.8499928, 0.2999992}
        ),
        new FunTimeProfile(
            0.6626662, 0.1951833, 0.1598904, new double[]{3.4484863, 8.248779, 2.848877}, new double[]{0.300003, -0.1500015, 0.1500015}
        ),
        new FunTimeProfile(
            0.1437468, 0.2128454, 0.1321699, new double[]{2.8486328, 6.449951, 1.9499512}, new double[]{1.2000122, -3.1500092, -19.649998}
        ),
        new FunTimeProfile(
            1.0549441, 0.1579389, 0.1932233, new double[]{11.8498535, 18.29956, 8.850342}, new double[]{-13.050003, -10.800002, -0.3000002}
        ),
        new FunTimeProfile(
            0.0444214, 0.2381783, 0.1236088, new double[]{0.4494629, 4.9501953, 13.950195, 12.150391}, new double[]{5.7000046, 7.799999, 11.099991, 2.4000015}
        ),
        new FunTimeProfile(
            0.6575918, 0.2079108, 0.1765167, new double[]{8.399414, 19.799316, 9.300293}, new double[]{-1.9499931, -2.9999943, -5.700001}
        ),
        new FunTimeProfile(
            1.7771862, 0.179293, 0.1524484, new double[]{1.7993164, 14.549805, 22.948486, 18.599121}, new double[]{0.0, -0.7500038, -8.85, -11.100004}
        ),
        new FunTimeProfile(
            1.2899411, 0.1710833, 0.1907092, new double[]{9.0, 36.450684, 22.950928, 5.8498535}, new double[]{-2.2499962, -0.7499981, 4.649994, 2.5499954}
        ),
        new FunTimeProfile(
            0.2544348,
            0.0816732,
            0.0,
            new double[]{0.7495117, 4.048584, 14.099609, 34.198486, 4.7993164},
            new double[]{2.4000168, 3.450016, 2.4000092, -16.199997, -16.35}
        ),
        new FunTimeProfile(
            0.6597578, 0.1078408, 0.1722421, new double[]{37.80005, 54.0, 32.699463}, new double[]{-14.549988, -4.199997, -4.500002}
        ),
        new FunTimeProfile(
            0.0, 0.1278689, 0.1238136, new double[]{26.250488, 57.0, 41.70117, 40.35083}, new double[]{-6.5999947, -9.449982, -2.099987, 2.250019}
        ),
        new FunTimeProfile(
            0.4573524, 0.1501831, 0.2333689, new double[]{1.8007812, 25.5, 84.599365, 52.50049}, new double[]{8.10001, 11.100018, -9.599991, -8.849979}
        ),
        new FunTimeProfile(
            1.1312111, 0.4370151, 0.2513514, new double[]{3.2999878, 5.550003, 0.8999786}, new double[]{3.899999, 7.950001, 5.250002}
        ),
        new FunTimeProfile(
            1.5189835, 0.1574177, 0.0567001, new double[]{3.0000305, 11.25, 1.3500061}, new double[]{0.2999992, 2.699995, 1.3499966}
        ),
        new FunTimeProfile(
            1.9059171, 0.0480018, 0.2234077, new double[]{2.3999977, 4.5, 1.9500008}, new double[]{-0.8999977, -1.4999962, 0.2999992}
        ),
        new FunTimeProfile(
            1.8613813, 0.0, 0.3105348, new double[]{7.6500244, 15.150024, 8.400024}, new double[]{0.9000092, -3.4500008, -9.299999}
        ),
        new FunTimeProfile(
            1.0271773, 0.1775186, 0.1615187, new double[]{4.8000183, 8.549957, 8.550018, 2.8500366}, new double[]{-10.800001, -1.0500011, 3.6000023, 5.1000004}
        ),
        new FunTimeProfile(
            0.9665977, 0.0773969, 0.1592862, new double[]{1.6500244, 6.8999634, 19.649963, 0.4500122}, new double[]{1.0499992, -6.6000023, -15.450003, 0.4499989}
        ),
        new FunTimeProfile(
            0.7850009, 0.1712541, 0.1030369, new double[]{3.899994, 13.199951, 28.949982, 17.699982}, new double[]{0.1499996, 1.7999992, 4.649994, 1.5000038}
        ),
        new FunTimeProfile(
            2.6609281,
            0.2623268,
            0.0187257,
            new double[]{4.9499817, 29.100037, 10.200012, 1.2000122, 5.100006},
            new double[]{-2.5500011, -19.200003, -29.850004, -17.250004, -10.799999}
        ),
        new FunTimeProfile(
            0.8267778, 0.1800141, 0.1858962, new double[]{19.650002, 35.850014, 24.450005, 6.5999985}, new double[]{-1.0499992, 0.0, 2.25, -0.7499981}
        ),
        new FunTimeProfile(
            0.3008718, 0.1494448, 0.0358085, new double[]{13.649963, 43.950012, 62.100098, 12.150024}, new double[]{5.3999996, 7.199999, 6.9000053, -1.9500008}
        ),
        new FunTimeProfile(
            1.548491,
            0.2325113,
            0.2868069,
            new double[]{8.399998, 40.50001, 71.09999, 42.600006, 5.25},
            new double[]{-3.300003, -6.1500053, -5.0999994, -1.1999989, 0.4499989}
        ),
        new FunTimeProfile(
            0.6695054, 0.0596471, 0.0, new double[]{5.699997, 32.549995, 44.850014, 16.050003}, new double[]{-0.5999985, -7.199997, -13.500008, -7.5}
        ),
        new FunTimeProfile(1.7952, 0.0, 0.0, new double[]{2.1, 6.15, 1.65}, new double[]{1.65, -4.5, -19.05}),
        new FunTimeProfile(1.652, 0.0, 0.0, new double[]{2.4, 5.25, 0.75}, new double[]{0.6, 0.9, 0.75}),
        new FunTimeProfile(2.2941, 0.0, 0.0, new double[]{3.75, 10.8, 4.2}, new double[]{1.65, 2.25, -2.1}),
        new FunTimeProfile(1.7447, 0.0, 0.0, new double[]{2.5493, 13.5, 8.2495}, new double[]{3.0, 7.8, 8.4}),
        new FunTimeProfile(1.0583, 0.0, 0.0, new double[]{4.35, 21.7499, 17.4}, new double[]{1.2, -4.65, -3.6}),
        new FunTimeProfile(0.3869, 0.0, 0.0, new double[]{8.4, 13.65, 2.7}, new double[]{1.05, 3.0, -2.25}),
        new FunTimeProfile(0.5198, 0.0, 0.0, new double[]{14.2502, 29.5498, 15.3}, new double[]{-3.9, 2.4, 3.0}),
        new FunTimeProfile(0.16835, 0.0, 0.0, new double[]{2.1, 24.9, 23.55, 4.2}, new double[]{0.15, -18.9, -12.15, -2.4}),
        new FunTimeProfile(1.5607, 0.0, 0.0, new double[]{3.3, 21.3, 34.65, 16.35}, new double[]{1.35, 5.7, 5.7, 3.9}),
        new FunTimeProfile(1.2772, 0.0, 0.0, new double[]{13.8, 15.3, 54.0001, 51.15, 2.25}, new double[]{-9.0, 3.9, 12.0, 2.85, 1.65}),
        new FunTimeProfile(1.0524, 0.0, 0.0, new double[]{9.75, 15.0005, 73.6504, 68.25, 16.0503}, new double[]{0.3, 2.25, -1.35, 4.8, 4.2}),
        new FunTimeProfile(0.2562, 0.0, 0.0, new double[]{4.3496, 27.6006, 45.4497, 26.9995}, new double[]{1.95, 12.0, 6.3, 0.15})
    };
    private static final ThreadLocal<double[]> WEIGHTS = ThreadLocal.withInitial(() -> new double[PROFILES.length]);

    public static FunTimeProfile get(int index) {
        return PROFILES[index];
    }

    public static int select(Random random, double angle, double distance, double speed, double targetSpeed, int previous) {
        double[] weights = WEIGHTS.get();
        double total = 0.0;

        for (int index = 0; index < PROFILES.length; index++) {
            FunTimeProfile profile = PROFILES[index];
            double cost = Math.abs(Math.log((angle + 1.0) / (profile.angle() + 1.0))) * 2.5
                + profile.ticks() * (!(angle > 45.0) ? 0.055 : 0.12)
                + Math.abs(distance - profile.distance) * 0.035
                + Math.abs(speed - profile.speed) * 0.3
                + Math.abs(targetSpeed - profile.targetSpeed) * 0.3;
            weights[index] = index != previous ? Math.exp(-cost * 4.0) : 0.0;
            total += weights[index];
        }

        double sample = random.nextDouble() * total;

        for (int index = 0; index < weights.length; index++) {
            if ((sample -= weights[index]) <= 0.0 && weights[index] > 0.0) {
                return index;
            }
        }

        return 0;
    }

    public static double[] cumulative(double[] steps, boolean absolute) {
        double[] result = new double[steps.length + 1];

        for (int index = 0; index < steps.length; index++) {
            result[index + 1] = result[index] + (!absolute ? steps[index] : Math.abs(steps[index]));
        }

        return result;
    }

    public static double sample(double[] path, double progress) {
        double clamped = Math.max(0.0, Math.min(path.length - 1, progress));
        int index = (int)clamped;
        return index != path.length - 1 ? path[index] + (path[index + 1] - path[index]) * (clamped - index) : path[index];
    }

    public static double peak(double[] steps, int order) {
        double[] differences = Arrays.copyOf(steps, steps.length + order + 1);

        for (int derivative = 0; derivative < order; derivative++) {
            double previous = 0.0;

            for (int index = 0; index < differences.length; index++) {
                double value = differences[index];
                differences[index] -= previous;
                previous = value;
            }
        }

        return Arrays.stream(differences).map(Math::abs).max().orElse(0.0);
    }
}
