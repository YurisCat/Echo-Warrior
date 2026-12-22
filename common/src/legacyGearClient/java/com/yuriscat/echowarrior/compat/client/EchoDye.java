package com.yuriscat.echowarrior.compat.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/** The original equipment review's 72px sampling, OKLab clustering and per-slot shading.
 * Pixels are ARGB. No renderer dependency, so artist references can be tested offline. */
final class EchoDye {
    private EchoDye() {}
    private static double clamp(double value, double lo, double hi) { return Math.max(lo, Math.min(hi, value)); }
    record Palette(int main, int accent) {}

    private record Color(double r, double g, double b) {
        Color mix(Color to, double t) {
            return new Color(r + (to.r - r) * t, g + (to.g - g) * t, b + (to.b - b) * t);
        }
        int rgb() { return chan(r) << 16 | chan(g) << 8 | chan(b); }
        static int chan(double v) { return Math.max(0, Math.min(255, (int)Math.round(v))); }
        static Color of(int rgb) { return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255); }
        static double linear(double n) {
            n /= 255;
            return n <= .04045 ? n / 12.92 : Math.pow((n + .055) / 1.055, 2.4);
        }
        Lab lab() {
            double x = linear(r), y = linear(g), z = linear(b);
            double l = Math.cbrt(.41222147*x + .53633254*y + .05144599*z);
            double m = Math.cbrt(.2119035*x + .68069955*y + .10739696*z);
            double s = Math.cbrt(.08830246*x + .28171884*y + .6299787*z);
            return new Lab(.21045426*l + .79361779*m - .00407205*s, 1.9779985*l - 2.4285922*m + .4505937*s,
                    .02590404*l + .78277177*m - .80867577*s);
        }
    }
    private record Lab(double l, double a, double b) {
        double sat() { return Math.hypot(a, b); }
        double distance(Lab v) { return Math.hypot((l-v.l)*.53, Math.hypot(a-v.a, b-v.b)); }
    }
    private static final class Cluster {
        Color color;
        Lab lab;
        int n;
        double weight;
        Cluster(Color color, int n) {
            this.n = n;
            this.color = color;
            lab = color.lab();
            weight = n * (lab.l > .96 ? .16 : clamp((lab.l - .19) / .45, .12, 1)) * (.65 + Math.min(1.9, lab.sat()*11));
        }
        void merge(Cluster c) {
            color = color.mix(c.color, c.weight / (weight + c.weight));
            lab = color.lab();
            n += c.n;
            weight += c.weight;
        }
        Color shade(List<Cluster> bins) {
            Color result = color;
            if (lab.sat() >= .046) {
                double hue = Math.atan2(lab.b, lab.a);
                var family = bins.stream().filter(c -> c.lab.sat() > .04 && c.lab.l > .26 && c.lab.l < .96
                        && Math.cos(Math.atan2(c.lab.b, c.lab.a) - hue) > .894).sorted(Comparator.comparingDouble(c -> c.lab.l)).toList();
                double left = family.stream().mapToDouble(c -> c.weight).sum() * .62;
                for (Cluster c : family) if ((left -= c.weight) <= 0) {
                    result = color.mix(c.color, .80);
                    break;
                }
            }
            double light = result.lab().l;
            return light < .44 ? result.mix(new Color(210, 220, 228), (.44 - light) * .94) : result;
        }
    }

    static Palette extract(int[] pixels, int w, int h) {
        var histogram = new LinkedHashMap<Integer, int[]>();
        int size = Math.max(w, h);
        for (int y = 0; y < 72; y++) for (int x = 0; x < 72; x++) {
            int sx = ((2*x+1)*size-1)/144, sy = ((2*y+1)*size-1)/144;
            if (sx >= w || sy >= h) continue;
            int argb = pixels[sy * w + sx];
            if ((argb >>> 24) < 144) continue;
            int[] bin = histogram.computeIfAbsent(argb & 0xf0f0f0, k -> new int[4]);
            bin[0] += argb >> 16 & 255;
            bin[1] += argb >> 8 & 255;
            bin[2] += argb & 255;
            bin[3]++;
        }
        if (histogram.isEmpty()) return null;
        List<Cluster> bins = new ArrayList<>(), groups = new ArrayList<>();
        for (int[] b : histogram.values()) bins.add(new Cluster(
                new Color((double)b[0]/b[3], (double)b[1]/b[3], (double)b[2]/b[3]), b[3]));
        var byWeight = Comparator.<Cluster>comparingDouble(c -> c.weight).reversed();
        bins.sort(byWeight);
        outer: for (Cluster c : bins) {
            for (Cluster group : groups) if (group.lab.distance(c.lab) < .107) {
                group.merge(c);
                continue outer;
            }
            groups.add(new Cluster(c.color, c.n));
        }
        groups.sort(byWeight);
        Cluster main = groups.get(0);
        Cluster alt = groups.stream().skip(1).filter(c -> c.n >= main.n * .045 && c.lab.l > .25
                && Math.hypot(c.lab.a - main.lab.a, c.lab.b - main.lab.b) > .074)
                .max(Comparator.comparingDouble(c -> c.weight * c.lab.distance(main.lab))).orElse(null);
        Color a = main.shade(bins), b = alt == null ? a : alt.shade(bins);
        if (a.lab().distance(b.lab()) <= .078) b = a.mix(new Color(250, 250, 245), .48);
        return new Palette(a.rgb(), b.rgb());
    }

    private static final int[] LABELS = {0xff0000, 0xffff00, 0x00ff00, 0x00ffff, 0xff00ff,
            0x800000, 0x808000, 0x008000, 0x008080, 0x800080};

    static int[] map(int[] base, int[] mask, List<Palette> colors) {
        int[] out = base.clone();
        for (int slot = 0; slot < 5; slot++) {
            Palette palette = colors.get(slot);
            if (palette == null) continue;
            int[] samples = new int[base.length];
            int count = 0;
            for (int i = 0; i < base.length; i++) if ((base[i] >>> 24) != 0 && matches(mask[i], slot))
                samples[count++] = tone(base[i]);
            if (count == 0) continue;
            Arrays.sort(samples, 0, count);
            double lo = quantile(samples, count, .05), hi = quantile(samples, count, .95);
            int[] main = ramp(Color.of(palette.main)), accent = ramp(Color.of(palette.accent));
            for (int i = 0; i < base.length; i++) if ((base[i] >>> 24) != 0 && matches(mask[i], slot)) {
                double t = (tone(base[i]) - (lo + hi) * .5) / Math.max(78, hi - lo) * .64 + .55;
                int index = (int)Math.rint(clamp(t, .09, 1) * 245);
                out[i] = (base[i] & 0xff000000) | ((mask[i] & 0xffffff) == LABELS[slot] ? main : accent)[index];
            }
        }
        return out;
    }
    private static boolean matches(int argb, int slot) {
        return (argb >>> 24) != 0 && ((argb & 0xffffff) == LABELS[slot] || (argb & 0xffffff) == LABELS[slot+5]);
    }
    private static int tone(int argb) {
        return (int)clamp(.42*(argb>>16 & 255) + .48*(argb>>8 & 255) + .10*(argb & 255) + 35, 18, 245);
    }
    private static double quantile(int[] sorted, int n, double q) {
        double rank = (n - 1) * q;
        int i = (int)rank;
        return sorted[i] + (sorted[(int)Math.ceil(rank)] - sorted[i]) * (rank-i);
    }
    private static int[] ramp(Color c) {
        Color low = new Color(.31*c.r, .31*c.g+5, .31*c.b+10), high = new Color(250,255,248);
        int[] ramp = new int[246];
        for (int i = 0; i < ramp.length; i++) {
            double t = i/245.0;
            ramp[i] = (t < .62 ? low.mix(c, t/.62) : c.mix(high, (t-.62)*1.58)).rgb();
        }
        return ramp;
    }
}
