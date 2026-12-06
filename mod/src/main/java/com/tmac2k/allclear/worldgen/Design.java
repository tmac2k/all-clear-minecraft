package com.tmac2k.allclear.worldgen;

/**
 * Draws one structure piece in code. Designs are registered by name in {@link Designs}; a piece saves
 * only the name, its origin, rotation, seed and a variant number, and re-runs the design for every
 * chunk it overlaps.
 */
@FunctionalInterface
public interface Design {
    void build(Builder b);
}
