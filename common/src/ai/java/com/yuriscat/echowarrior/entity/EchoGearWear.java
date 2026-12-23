package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.config.TunerConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.IntBinaryOperator;
import java.util.function.IntPredicate;

/** Common server-side arithmetic for the five working stacks, independent of loader callbacks. */
public final class EchoGearWear {
    private EchoGearWear() {}

    /** Implemented by ItemStack on versions that pass durability through EnchantmentHelper. */
    public interface View {
        int echoWarrior$scaleWear(int amount);
    }

    public static int scale(int cost, boolean weapon, RandomSource random) {
        if (cost <= 0) return cost;
        double percent = TunerConfig.value(weapon ? "weaponWear" : "armorWear");
        if (percent == 100) return cost;
        double exact = cost * percent / 100;
        if (exact >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        int whole = (int)exact;
        return whole + (exact > whole && random.nextDouble() < exact - whole ? 1 : 0);
    }

    /** Select uniformly among eligible equipped slots. Round XP down per repaired item, even
     * when the last point costs zero. Each slot is visited at most once, including modded items. */
    public static int mend(int xp, ItemStack[] views, RandomSource random, IntPredicate eligible,
                           IntBinaryOperator capacity, BooleanSupplier commit) {
        int mask = 0;
        for (int i = 0; i < views.length; i++)
            if (views[i].isDamaged() && eligible.test(i)) mask |= 1 << i;
        int left = xp;
        boolean changed = false;
        while (left > 0 && mask != 0) {
            int pick = random.nextInt(Integer.bitCount(mask));
            int candidates = mask;
            while (pick-- > 0) candidates &= candidates - 1;
            int i = Integer.numberOfTrailingZeros(candidates);
            mask &= ~(1 << i);
            ItemStack item = views[i];
            int limit = capacity.applyAsInt(i, left);
            int damage = item.getDamageValue();
            if (limit <= 0 || damage <= 0) continue;
            item.setDamageValue(Math.max(0, damage - limit));
            int repaired = damage - item.getDamageValue();
            if (repaired <= 0) continue;
            changed = true;
            left -= (int)(Math.min(limit, repaired) * (long)left / limit);
        }
        // A generation change or an intervening swap rejects the whole batch. Never charge for it.
        return changed && commit.getAsBoolean() ? left : xp;
    }
}
