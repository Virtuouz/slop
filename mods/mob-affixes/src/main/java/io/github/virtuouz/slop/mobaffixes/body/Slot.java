package io.github.virtuouz.slop.mobaffixes.body;

import net.minecraft.world.phys.Vec3;

/** Where one part of a body is: the middle of its underside, and its size. */
public record Slot(Vec3 foot, double width, double height) {}
