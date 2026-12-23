package com.tmac2k.allclear.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * The letters in CANOPY's Message Archive (Line of Sight, slice E): eight spools, read where they stand.
 */
public final class CanopySpools {
    private CanopySpools() {}

    public static final int SPOOLS = 8;
    /** Pages in each spool's letter (lang keys {@code spool.allclear.<n>.p<k>}). */
    public static final int[] PAGES = {3, 3, 3, 3, 3, 3, 4, 3};

    /** The archive's label for a spool: yours says so once it has been delivered. */
    public static Component filed(int spool, boolean delivered) {
        return Component.translatable("spool.allclear." + (spool + 1) + ".filed" + (spool == 5 && delivered ? ".delivered" : ""));
    }

    /** One spool's letter, a page at a time. */
    public static List<Component> letter(int spool, String first) {
        List<Component> pages = new ArrayList<>();
        String own = spool == 7 && (first.equals("wary") || first.equals("alarm")) ? "." + first : "";
        for (int k = 1; k <= PAGES[spool]; k++) pages.add(Component.translatable("spool.allclear." + (spool + 1) + ".p" + k + (k == 1 ? own : "")));
        return pages;
    }
}
