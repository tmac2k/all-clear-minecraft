package com.tmac2k.allclear.port;

import com.tmac2k.allclear.entity.NoorEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;

/**
 * What the port looks like follows the story. Three world states:
 * <ul>
 *   <li><b>Launch prep</b>: the colony believes the reports. Every light on, crates out, the ship fuelling.</li>
 *   <li><b>Holding</b>: someone has told Marian the truth (or STEWARD is gone) and the launch hasn't
 *       happened. Half the lights; the ship stays.</li>
 *   <li><b>Launched</b>: they went. One light left on, no ship, a recording where Noor was.</li>
 * </ul>
 * On top of that, the colony's ledger adds to the port in five stages as requests are filled. The two
 * together make a state number; a second design ({@code port_state}) draws only what changes, and is run
 * again on each loaded port chunk whose number is out of date.
 */
public final class PortState {
    private PortState() {}

    /** World flag: somebody has told Marian the truth (set with the first warning report). */
    public static final String WARNED = "port_warned";
    /** Chunks redrawn per second at most, so a state change never stalls a tick. */
    private static final int CHUNKS_PER_PASS = 6;

    public static int state(MinecraftServer server) {
        AllClearState st = AllClearState.get(server);
        if (st.has("launched")) return PortSite.LAUNCHED;
        if (st.has(WARNED) || st.isStewardDestroyed()) return PortSite.HOLDING;
        return PortSite.PREP;
    }

    public static String name(int state) {
        return state == PortSite.LAUNCHED ? "launched" : state == PortSite.HOLDING ? "holding" : "prep";
    }

    /** The ledger stage drawn on the ground. A colony that has launched adds nothing more to the port. */
    public static int shownStage(MinecraftServer server, PortData d) {
        if (state(server) != PortSite.LAUNCHED) d.setShownStage(PortSite.stageFor(d.ledger()));
        return d.shownStage();
    }

    public static int number(MinecraftServer server, PortData d) {
        return PortSite.stateNumber(state(server), shownStage(server, d));
    }

    /** Once a second: redraw out-of-date chunks that are loaded, and keep Noor at her posts. */
    static void tick(ServerLevel level, PortData d) {
        int number = number(level.getServer(), d);
        BlockPos o = d.origin();
        int done = 0;
        for (int cx = (o.getX() - 66) >> 4; cx <= (o.getX() + 108) >> 4 && done < CHUNKS_PER_PASS; cx++)
            for (int cz = (o.getZ() - 60) >> 4; cz <= (o.getZ() + 60) >> 4 && done < CHUNKS_PER_PASS; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                if (level.getChunkSource().getChunkNow(cx, cz) == null) continue;
                if (!d.tidied(key)) {
                    if (done >= 2) continue;   // a full redraw is heavy: two a pass
                    // Ice spikes and plants rooted in a neighbouring chunk land on the apron after it is drawn: draw it again, once.
                    Builder.buildChunk(level, "lifeboat_field", o, Rotation.NONE, PortSite.SEED, com.tmac2k.allclear.worldgen.design.LifeboatField.TIDY, cx, cz);
                    d.setTidied(key);
                    d.setApplied(key, 0);
                    done++;
                }
                if (d.applied(key) == number) continue;
                Builder.buildChunk(level, "port_state", o, Rotation.NONE, PortSite.SEED, number, cx, cz);
                d.setApplied(key, number);
                done++;
            }
        noor(level, d, PortSite.stateOf(number));
    }

    /** Redraws every port chunk now, loading them (tests and the build command). */
    public static void applyNow(ServerLevel level, PortData d) {
        int number = number(level.getServer(), d);
        BlockPos o = d.origin();
        for (int cx = (o.getX() - 66) >> 4; cx <= (o.getX() + 108) >> 4; cx++)
            for (int cz = (o.getZ() - 60) >> 4; cz <= (o.getZ() + 60) >> 4; cz++) {
                Builder.buildChunk(level, "port_state", o, Rotation.NONE, PortSite.SEED, number, cx, cz);
                d.setApplied(ChunkPos.asLong(cx, cz), number);
            }
    }

    /** Noor stands at both posts while the colony is here (each player sees one of her); nobody after the launch. */
    static void noor(ServerLevel level, PortData d, int state) {
        BlockPos o = d.origin();
        BlockPos post = o.offset(51, 0, 0);
        if (!level.isLoaded(post) || !level.isPositionEntityTicking(post)) return;
        AABB wing = new AABB(o.getX() + PortSite.WING_X0 - 2, o.getY() - 2, o.getZ() + PortSite.WING_Z0 - 2,
                o.getX() + PortSite.WING_X1 + 3, o.getY() + 8, o.getZ() + PortSite.WING_Z1 + 3);
        List<NoorEntity> here = level.getEntitiesOfClass(NoorEntity.class, wing);
        if (state == PortSite.LAUNCHED) {
            // She doesn't vanish in front of someone: the room empties once nobody is in it.
            for (var p : level.players()) if (PortTalk.inRoom(p, d)) return;
            here.forEach(NoorEntity::discard);
            return;
        }
        for (int side : new int[]{NoorEntity.GLASS, NoorEntity.WING}) {
            double[] at = side == NoorEntity.GLASS ? PortSite.NOOR_GLASS : PortSite.NOOR_WING;
            double x = o.getX() + at[0], y = o.getY() + at[1], z = o.getZ() + at[2];
            NoorEntity noor = null;
            for (NoorEntity n : here) {
                if (n.getSide() != side) continue;
                if (noor == null) noor = n;
                else n.discard();   // never two on one side
            }
            if (noor == null) {
                noor = ModEntities.NOOR.get().create(level);
                if (noor == null) continue;
                noor.setSide(side);
                noor.moveTo(x, y, z, side == NoorEntity.GLASS ? 90F : -90F, 0F);
                level.addFreshEntity(noor);
            } else if (noor.distanceToSqr(x, y, z) > 2.25) {
                noor.teleportTo(x, y, z);
            }
        }
    }

    /** Sends each player the right Noor again (after someone is cleared): both are replaced by fresh ones. */
    public static void refreshNoor(ServerLevel level, PortData d) {
        BlockPos o = d.origin();
        AABB wing = new AABB(o.getX() + PortSite.WING_X0 - 2, o.getY() - 2, o.getZ() + PortSite.WING_Z0 - 2,
                o.getX() + PortSite.WING_X1 + 3, o.getY() + 8, o.getZ() + PortSite.WING_Z1 + 3);
        level.getEntitiesOfClass(NoorEntity.class, wing).forEach(NoorEntity::discard);
        noor(level, d, state(level.getServer()));
    }
}
