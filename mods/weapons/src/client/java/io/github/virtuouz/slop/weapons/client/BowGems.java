package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import java.util.List;

/** Set the stones in the two metal bands at the ends of the grip. */
final class BowGems {
    private BowGems() {}

    static void set(WeaponLook.Result look, List<Integer> gems, boolean diagonal) {
        for (int i = 0; i < gems.size(); i++) {
            int color = gems.get(i);
            int x = (int) look.gripX();
            int y = (int) look.gripY() + (diagonal ? -4 - 3 * i : i == 0 ? -6 : 5);
            if (diagonal) x += 4 + 3 * i;
            Picture bow = look.picture();
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int distance = Math.abs(dx) + Math.abs(dy);
                    if (distance > (diagonal ? 1 : 2)) continue;
                    int tint =
                            distance == 2
                                    ? 0x302334
                                    : dy < 0
                                            ? 0xffeacd
                                            : dx + dy > 0 ? (color & 0xfefefe) >> 1 : color;
                    pixel(bow, x + dx, y + dy, tint, distance == 2 ? 7 : 9);
                }
            }
            var icon = look.icon();
            pixel(icon, x * icon.size() / bow.size(), y * icon.size() / bow.size(), color, 3);
        }
    }

    private static void pixel(Picture picture, int x, int y, int color, int depth) {
        int n = picture.size();
        if (x < 0 || x >= n || y < 0 || y >= n) return;
        int index = y * n + x;
        picture.colors()[index] = 0xff000000 | color;
        picture.depths()[index] = depth;
    }
}
