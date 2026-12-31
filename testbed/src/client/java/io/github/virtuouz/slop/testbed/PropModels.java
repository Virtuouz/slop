package io.github.virtuouz.slop.testbed;

/** Weapon origin is the fist. +Y runs to the tip, Z through the flat. */
final class PropModels {
    private static final int DARK = 0x1e1b34, IRON = 0x44436c, LIP = 0x78779b, LIGHT = 0xfff6fcff;
    static final PropMesh SCYTHE = scythe(),
            GREAT = great(),
            ARC = arc(),
            WAND = wand(),
            GOLD = shortBlade(true),
            SEA = shortBlade(false),
            REED = reed(false),
            CASE = reed(true),
            QUIVER = quiver(),
            MASK = mask(),
            JAWS = jaws(),
            MAIL = mail();

    private static PropMesh scythe() {
        var m = new PropMesh();
        m.box(DARK, 0, 0, 0, 1.65, 48, 1.65);
        for (int y = -22; y <= 22; y += 2) {
            m.box(IRON, 0, y, 0, 1.8, .5, 1.8);
            if (Math.abs(y) >= 6 && Math.abs(y) <= 18 && Math.abs(y) != 12) {
                m.box(LIGHT, 0, y, 0, 1.89, 1.95, 1.9);
                m.glow(0xeadeeeff, 0, y, 0, 6);
            }
        }
        for (int end : new int[] {-1, 1}) {
            m.box(IRON, 0, 21 * end, 0, 3, 3, 2.6);
            m.box(LIP, 0, 22 * end, 0, 3.3, .6, 2.8);
            m.box(DARK, 0, 24 * end, 0, 1, 2, 1);
        }
        // Two unequal hooks around a dark central ridge.
        for (int x = -9; x <= 15; x++) {
            int y = 21 - (int) (x * x / 19.0);
            int h = Math.max(1, 6 - Math.abs(x) / 3);
            m.box(DARK, x, y, 0, 1, h, 1.45);
            if (Math.abs(x) < 6) m.box(LIP, x, y + 1, 0, 1, 1, 1.6);
            m.box(IRON, x, y + .25 * h, 0, 1, 1, 1.55);
            m.box(LIGHT, x, y - h * .5, 0, 1, 1.5, 1.5);
            m.glow(0xbfe3eaff, x, y - h * .5, 0, 4.8);
        }
        return m;
    }

    private static PropMesh hilt(int accent) {
        var m = new PropMesh();
        m.box(DARK, 0, -1, 0, 1.4, 8, 1.4);
        for (int i = -4; i < 3; i++) m.box(IRON, 0, i, 0, 1.55, .45, 1.55);
        m.box(accent, 0, -5, 0, 2, 1.4, 2);
        m.box(DARK, 0, 3, 0, 7, 1.4, 1.8);
        m.box(accent, 0, 3.5, 0, 6, .65, 1.9);
        return m;
    }

    private static PropMesh arc() {
        var m = hilt(0x7135b2);
        for (int i = 0; i < 21; i++) {
            double x = i * i / 100.0;
            double width = Math.min(2.5, (21 - i) * .5);
            m.box(0x362367, x, 4 + i, 0, width, 1.05, .8);
            m.box(0xffa446d2, x + width / 2, 4 + i, 0, .5, 1.05, .85);
            m.box(0xff97faff, x - width / 2, 4 + i, 0, .65, 1.05, .9);
            if (i % 2 == 0) m.glow(0x6c39dbff, x - width / 2, 4 + i, 0, 2.8);
        }
        return m;
    }

    private static PropMesh wand() {
        var m = new PropMesh();
        m.box(0x50316d, 0, 11, 0, 1.2, 22, 1.2);
        m.box(0x9978ae, 0, 11, .55, .6, 22, .3);
        m.box(0xe6b658, 0, 22, 0, 1.7, 1.7, 1.7);
        m.box(0xffffefbc, 0, 23, 0, 1.4, 1.4, 1.4);
        m.glow(0xffffe086, 0, 23, 0, 5);
        return m;
    }

    private static PropMesh great() {
        var m = hilt(0x3381ac);
        m.box(0x385775, 0, 17, 0, 3.4, 27, 1.5);
        for (int i = 0; i < 27; i++) {
            m.box(i % 3 == 0 ? 0x6586a6 : 0x87a4bb, 0, 4 + i, 0, 1, 1, 1.6);
            for (int s : new int[] {-1, 1}) {
                m.box(i % 2 == 0 ? 0x9ab7d3 : 0xbad1e8, 1.45 * s, 4 + i, 0, 1.2, 1, 1.53);
                m.box(i % 3 == 1 ? 0xcadeee : 0xeefaff, 2.25 * s, 4 + i, 0, .8, 1, .85);
            }
        }
        for (int i = 0; i < 3; i++) m.box(0xeaf6ff, 0, 31 + i, 0, 4.5 - i * 1.6, 1, 1);
        return m;
    }

    private static PropMesh shortBlade(boolean gold) {
        int edge = gold ? 0xffed95 : 0x9cffff;
        var m = hilt(gold ? 0xd07d27 : 0x197591);
        for (int i = 0; i < 16; i++) {
            double w = i < 14 ? 3 : 2.2 - (i - 14);
            m.box(gold ? 0xa95318 : 0x106678, 0, 4 + i, 0, w, 1, 1);
            m.box(gold ? 0xffb52d : 0x27dacf, -.22, 4 + i, 0, w * .55, 1, 1.05);
            m.box(edge, w / 2 - .32, 4 + i, 0, .8, 1, .85);
            if (i % 3 == 1) m.box(edge, -.45, 4 + i, 0, .7, .8, 1.1);
        }
        return m;
    }

    private static PropMesh reed(boolean sheath) {
        var m = new PropMesh();
        if (sheath) {
            m.box(DARK, 0, 16, 0, 1.45, 26, 1.45);
            for (int i = 4; i < 29; i += 2) m.box(0xffeed7c4, 0, i, 0, 1.5, .65, 1.5);
            m.box(0xbe784e, 0, 29, 0, 1.65, 1, 1.65);
        } else {
            m.box(DARK, 0, -1, 0, 1.2, 8, 1.2);
            for (int i = -5; i < 3; i++) m.box(0xfff1d7cc, 0, i, 0, 1.25, .55, 1.25);
            m.box(0x97422f, 0, 3, 0, 3, .65, 2.5);
            m.box(0x8d8fa4, 0, 15.5, 0, .85, 25, .45);
            m.box(LIGHT, .4, 15.5, 0, .35, 25, .5);
            m.box(LIGHT, .2, 28.5, 0, .45, 1, .45);
        }
        return m;
    }

    private static PropMesh quiver() {
        var m = new PropMesh();
        m.box(0x743324, 0, 0, 0, 5, 14, 3);
        m.box(0xb4532c, 0, 0, 1.5, 3.5, 13, .45);
        for (int s : new int[] {-1, 1}) m.box(0x472331, 0, s * 6.5, 0, 5.3, 1.2, 3.4);
        for (int x = -2; x <= 2; x += 2) {
            m.box(0x6e432d, x, -8, 0, .65, 5, 1);
            m.box(0xd8e3ff, x, -10 + Math.abs(x) * .35, 0, 1.6, 2.5, 1.5);
        }
        return m;
    }

    private static PropMesh mask() {
        var m = new PropMesh();
        for (int s : new int[] {-1, 1}) {
            for (int i = 0; i < 5; i++) {
                double w = 2.6 - i * .4;
                m.box(i % 2 == 0 ? DARK : IRON, s * (3 + i * .42), -8 - i, -1 + i * .55, w, 1.4, w);
                m.box(DARK, s * (4 + i * .45), -6 + i * 2, 2 + i * .35, 2, 3, 3);
            }
            m.box(IRON, 4 * s, -6, -3, 2, 2.5, 3);
            m.box(DARK, 5 * s, -5, -3, 2, 1, 2);
            int eye = s < 0 ? 0xffff335d : LIGHT;
            m.box(eye, 2 * s, -2.6, -4.56, 1.5, .95, .3);
            m.glow(s < 0 ? 0xeaff3152 : 0xdde5dcff, 2 * s, -2.6, -4.8, 3.6);
        }
        return m;
    }

    private static PropMesh jaws() {
        var m = new PropMesh();
        m.box(DARK, 0, -1, 0, 8, 6, 7);
        m.box(IRON, 0, -3, 0, 7, 3, 7.3);
        m.box(0x312e55, 0, -4.5, 0, 6, 1, 6);
        m.box(DARK, 0, 4, 0, 7, 1, 6);
        m.box(IRON, 0, 2.5, 2, 6, 3, 2);
        for (int s : new int[] {-1, 1}) {
            m.box(0x080617, s * 2, -.5, -3.45, 2.75, 2, 1);
            m.box(IRON, s * 2, -1.5, -4, 3, 1, 1);
            for (int i = 1; i <= 3; i++) {
                m.box(LIP, s * (i - .5), 2.3, -2.6, .75, i == 3 ? 1.6 : .7, 1);
                m.box(0xa6aac0, s * (i - .5), 3.35, -2, .8, .65, 1);
            }
        }
        return m;
    }

    private static PropMesh mail() {
        var m = new PropMesh();
        for (int s : new int[] {-1, 1}) {
            for (int i = 0; i < 4; i++) {
                m.box(IRON, 2 * s, 1.6 + i * 2.3, -2.45, 4, 1.9, 1.2);
                m.box(LIP, 2.5 * s, 1 + i * 2.3, -3, 3, .6, .3);
                m.box(DARK, (4 + i * .55) * s, 10 + i * 2, 1 + i, 2, 3, 6);
                m.box(IRON, (4 + i * .55) * s, 11 + i * 2, 1 + i, 2.2, .7, 6.2);
                m.box(DARK, s * (4 + i), i * 2, 3 + i, 2.7, 3, 3);
            }
            m.box(IRON, 5 * s, .5, 0, 4.5, 2, 5);
            m.box(DARK, 5 * s, -.6, 0, 3.5, 1, 4);
            m.box(DARK, 2 * s, 7, 3, 4.2, 16, 2);
            m.box(IRON, 2 * s, 14, 3, 4.3, 1, 2.2);
        }
        m.box(DARK, 0, 5, -3, 1.25, 10, 1);
        m.box(LIP, 0, 9, -3.5, 2, 2, 1);
        return m;
    }

    private PropModels() {}
}
