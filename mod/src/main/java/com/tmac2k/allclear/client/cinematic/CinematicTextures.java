package com.tmac2k.allclear.client.cinematic;

import com.tmac2k.allclear.AllClear;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

/**
 * Keeps only the scene images that are needed right now (the current scene and the next one) in
 * video memory. Each 1920x1080 image is about 8 MiB; all thirteen would be over 100 MiB.
 *
 * <p>Images are decoded off-thread with vanilla's {@link TextureManager#preload} and uploaded on the
 * render thread by vanilla. Nothing is drawn until an image is ready, so a slow load never blocks a
 * frame. Releasing an image that is still loading waits for the load to finish first (otherwise
 * vanilla would register it after we released it). All methods run on the render thread.
 */
final class CinematicTextures {
    private static final class Entry {
        final CompletableFuture<Void> future;
        boolean wanted = true;
        boolean failed;
        int filterGeneration = -1;

        Entry(CompletableFuture<Void> future) {
            this.future = future;
        }
    }

    private final Minecraft mc;
    private final Set<ResourceLocation> missing;
    private final Map<ResourceLocation, Entry> entries = new HashMap<>();
    /** Bumped on resource reload so linear filtering is set again on reloaded textures. */
    private int generation;
    private boolean closed;

    CinematicTextures(Minecraft mc, Set<ResourceLocation> missing) {
        this.mc = mc;
        this.missing = missing;
    }

    /** Start loading {@code id} unless it is loading, loaded or known to be missing. */
    void request(ResourceLocation id) {
        if (closed || missing.contains(id)) return;
        Entry e = entries.get(id);
        if (e != null) {
            e.wanted = true;
            return;
        }
        TextureManager tm = mc.getTextureManager();
        CompletableFuture<Void> f;
        try {
            f = tm.preload(id, Util.backgroundExecutor());
        } catch (RuntimeException ex) {
            AllClear.LOGGER.warn("Cinematic: couldn't start loading {}", id, ex);
            missing.add(id);
            return;
        }
        Entry entry = new Entry(f);
        entries.put(id, entry);
        f.whenComplete((v, err) -> mc.execute(() -> {
            if (err != null || isPlaceholder(id)) {
                // A corrupt image loads as vanilla's missing texture: draw our own backdrop instead.
                AllClear.LOGGER.warn("Cinematic: couldn't load {}; drawing a plain backdrop", id, err);
                entry.failed = true;
            }
            if (!entry.wanted || closed) {
                entries.remove(id, entry);
                releaseIfOurs(id);
            }
        }));
    }

    /** The texture, ready to draw, or null while it loads (or if it failed). */
    ResourceLocation ready(ResourceLocation id) {
        Entry e = entries.get(id);
        if (e == null || !e.future.isDone() || e.failed || e.future.isCompletedExceptionally()) return null;
        if (e.filterGeneration != generation) {
            // Smooth scaling: the art is drawn at whatever size fits the window.
            AbstractTexture tex = mc.getTextureManager().getTexture(id);
            tex.setFilter(true, false);
            e.filterGeneration = generation;
        }
        return id;
    }

    boolean isMissing(ResourceLocation id) {
        Entry e = entries.get(id);
        return missing.contains(id) || (e != null && e.failed);
    }

    /** Release everything except {@code keep}. */
    void retainOnly(Set<ResourceLocation> keep) {
        for (var it = new HashSet<>(entries.keySet()).iterator(); it.hasNext(); ) {
            ResourceLocation id = it.next();
            if (!keep.contains(id)) drop(id);
        }
    }

    void onResourceReload() {
        generation++;
    }

    /** Release every image this cinematic loaded. Safe to call more than once. */
    void close() {
        closed = true;
        for (ResourceLocation id : new HashSet<>(entries.keySet())) drop(id);
    }

    private void drop(ResourceLocation id) {
        Entry e = entries.get(id);
        if (e == null) return;
        e.wanted = false;
        if (e.future.isDone()) {
            entries.remove(id);
            releaseIfOurs(id);
        }
        // Otherwise the completion callback releases it.
    }

    /** True when vanilla registered its shared missing texture under this id (the load failed). */
    private boolean isPlaceholder(ResourceLocation id) {
        return mc.getTextureManager().getTexture(id, null) == MissingTextureAtlasSprite.getTexture();
    }

    /**
     * Releasing the shared missing texture would free its GL id for the whole game (vanilla's
     * release always calls releaseId), so a failed load is left registered.
     */
    private void releaseIfOurs(ResourceLocation id) {
        if (!isPlaceholder(id)) mc.getTextureManager().release(id);
    }

    int liveCount() {
        return entries.size();
    }
}
