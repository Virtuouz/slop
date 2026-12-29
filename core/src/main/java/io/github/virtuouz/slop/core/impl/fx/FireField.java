package io.github.virtuouz.slop.core.impl.fx;

import net.minecraft.world.phys.Vec3;

/** A bounded pool. Only births know the attachment. Positions remain doubles up to projection. */
public final class FireField {
    static final class Parcel {
        double x, y, z;
        double startX, startY, startZ;
        float vx, vy, vz, age, life, power, lift;
        boolean spark, smoke;
        float sweepX, sweepY, sweepZ;
    }

    final FirePlan plan;
    static final int LIMIT = 192;
    final Parcel[] parcels = new Parcel[LIMIT];
    int count;
    int tick;
    private Vec3 from, end;
    private Vec3 origin;
    private int seed;

    public FireField(FirePlan plan, int seed) {
        this.plan = plan;
        this.seed = seed;
        for (int i = 0; i < parcels.length; i++) parcels[i] = new Parcel();
    }

    private float random() {
        seed = 1664525 * seed + 1013904223;
        return (seed >>> 8) * 0x1p-24F;
    }

    /** Sample the sweep of a point (far == at) or both ends of a line between ticks. */
    public void tick(Vec3 at, Vec3 far, int level, boolean feeding) {
        tick++;
        if (origin == null) origin = at;
        int cap = parcels.length >> level;
        for (int i = count - 1; i >= 0; i--) {
            Parcel p = parcels[i];
            // Negative ages are births part way through the last tick.
            float dt = 1 + Math.min(0, p.age);
            p.age++;
            if (p.age >= p.life) {
                parcels[i] = parcels[--count];
                parcels[count] = p;
                continue;
            }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            float heat = 1 - p.age / p.life;
            float x = (float) (p.x % 4096), y = (float) (p.y % 4096), z = (float) (p.z % 4096);
            float t = tick * .037F, wind = plan.swirl() * (p.smoke ? .18F : p.spark ? .3F : 1);
            float drag = plan.drag();
            p.vx = drag * p.vx + wind * (Noise.at(y - t, z, x + t) - .5F);
            p.vy =
                    drag * p.vy
                            + (1 - drag) * p.lift * heat
                            + wind * (Noise.at(z, x + t, y - t) - .5F);
            p.vz = drag * p.vz + wind * (Noise.at(x - t, y, z + t) - .5F);
        }
        count = Math.min(count, cap);
        if (from == null || from.distanceToSqr(at) > 36 || end.distanceToSqr(far) > 36) {
            from = at;
            end = far;
        }
        if (feeding) {
            double travel = Math.max(from.distanceTo(at), end.distanceTo(far));
            int steps =
                    Math.clamp(
                            (int) Math.ceil((travel / plan.radius() * 3 + 3) / (1 << level)),
                            2,
                            24);
            int across =
                    Math.clamp((int) Math.ceil(at.distanceTo(far) / plan.radius()), 1, 24 / steps);
            for (int j = 0; j < across; j++) {
                float along = (j + random()) / across;
                Vec3 a = from == end ? from : from.lerp(end, along),
                        b = at == far ? at : at.lerp(far, along);
                float speed = (float) a.distanceTo(b) / plan.radius();
                for (int i = 0; i < steps; i++) {
                    birth(a, b, (i + .5F) / steps, speed, steps, false, false, cap);
                }
                if (plan.sparks() && random() < .82F)
                    birth(a, b, random(), speed, steps, true, false, cap);
                if (plan.smoke() > 0) birth(a, b, random(), speed, steps, false, true, cap);
            }
        }
        from = at;
        end = far;
    }

    private void birth(
            Vec3 a,
            Vec3 b,
            float f,
            float speed,
            int steps,
            boolean spark,
            boolean smoke,
            int cap) {
        int index = count;
        // Recycle the coolest parcel first, including when a long line fills the pool.
        if (count == cap) {
            index = 0;
            for (int i = 1; i < count; i++) {
                if (parcels[i].age / parcels[i].life > parcels[index].age / parcels[index].life)
                    index = i;
            }
        } else count++;
        Parcel p = parcels[index];

        p.age = -f;
        p.spark = spark;
        p.smoke = smoke;
        if (smoke) {
            // One cloud covers the whole sweep. Keep the same random draws for the next flame.
            p.sweepX = (float) (b.x - a.x);
            p.sweepY = (float) (b.y - a.y);
            p.sweepZ = (float) (b.z - a.z);
            f = .5F;
        }
        p.life = plan.burn() * (.78F + .44F * random()) * (spark ? 2.2F : smoke ? 2 : 1);
        float spread = plan.radius() * (spark ? .65F : .28F);
        p.x = a.x + (b.x - a.x) * f + spread * (random() - .5F);
        p.y = a.y + (b.y - a.y) * f + spread * (random() - .5F);
        p.z = a.z + (b.z - a.z) * f + spread * (random() - .5F);
        p.startX = p.x - origin.x;
        p.startY = p.y - origin.y;
        p.startZ = p.z - origin.z;
        float carry = spark || smoke ? 0 : plan.carry();
        float drift = plan.radius() * (smoke ? .045F : spark ? .34F : .19F);
        p.lift = plan.rise() * (.65F + .7F * random()) / (1 + speed * 2);
        if (smoke) p.lift *= .6F;
        p.vx = (float) (b.x - a.x) * carry + drift * (random() - .5F);
        p.vy = (float) (b.y - a.y) * carry + p.lift + drift * (random() - .5F);
        p.vz = (float) (b.z - a.z) * carry + drift * (random() - .5F);
        p.power = (.59F + speed * 1.42F) / steps;
    }
}
