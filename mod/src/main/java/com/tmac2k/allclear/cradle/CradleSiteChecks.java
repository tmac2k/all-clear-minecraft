package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import com.tmac2k.allclear.cradle.CradleSite.Spot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Lab checks of where the site goes and how it is drawn (F8, S7). They want a world with real land. */
public final class CradleSiteChecks {
    private CradleSiteChecks() {}

    /** Twenty other worlds' land, read from the generator: is there a place in every one? One seed a tick, so the server stays alive. */
    public static final class Seeds implements Check {
        int found;
        double far, cost;
        final StringBuilder none = new StringBuilder();

        public void start(CradleLab lab) {}

        @Nullable
        public String tick(CradleLab lab, int t) {
            long seed = 1000L + 7919L * t;
            var gen = (NoiseBasedChunkGenerator) lab.level.getChunkSource().getGenerator();
            var state = RandomState.create(gen.generatorSettings().value(), lab.level.registryAccess().lookupOrThrow(Registries.NOISE), seed);
            long since = System.nanoTime();
            int stage = 0;
            var all = CradleSite.find(lab.level, state, BlockPos.ZERO, 0);
            while (all.isEmpty() && ++stage < CradleSite.STAGES) all = CradleSite.find(lab.level, state, BlockPos.ZERO, stage);
            Spot s = all.isEmpty() ? null : all.get(0);
            if (s == null) none.append(' ').append(seed);
            else {
                found++;
                BlockPos mid = s.at(170, 116);
                far += Math.hypot(mid.getX(), mid.getZ());
                cost += s.cost();
            }
            CradleLab.say(String.format("NOTE seed %d: %d places, best %s, %.1f s", seed, all.size(), s, (System.nanoTime() - since) / 1e9));
            if (t < 20) return null;
            String line = String.format("%d of 20 worlds have a place, on average %.0f blocks from the start, cost %.0f%s", found, far / Math.max(1, found), cost / Math.max(1, found), none.isEmpty() ? "" : "; none for" + none);
            return found == 20 ? "PASS " + line : "FAIL " + line;
        }
    }

    /** The whole of it in this world: it finds its place, and draws itself there as the land loads. */
    public static class Site implements Check {
        CradleSite.Data d;
        List<ChunkPos> chunks;
        int sited, ready;
        double worst;
        @Nullable BlockPos hut;

        public void start(CradleLab lab) {
            d = CradleSite.Data.get(lab.level.getServer());
            CradleSite.on = true;
        }

        /** Something of a player's put in the way after the place was chosen. */
        void meddle(CradleLab lab) {
            BlockPos at = d.origin.offset(new BlockPos(60, 0, 100).rotate(d.rotation));
            lab.level.getChunk(at);
            hut = at.atY(lab.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
            lab.level.setBlock(hut, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (d.origin == null) return t > 40_000 || d.stage >= CradleSite.STAGES ? "FAIL no place found" : null;
            if (chunks == null) {
                sited = t;
                meddle(lab);
                chunks = CradleSite.footprint(d.origin, d.rotation);
                // Its edge too: a chunk is drawn once all its neighbours are there.
                for (ChunkPos c : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lab.level.setChunkForced(c.x + dx, c.z + dz, true);
                return null;
            }
            worst = Math.max(worst, lab.mspt());
            if (d.drawn.size() + d.skipped.size() < chunks.size()) return t > sited + 200_000 ? "FAIL only " + d.drawn.size() + " of " + chunks.size() + " chunks drawn" : null;
            if (ready == 0) ready = t;
            if (t < ready + 100) return null;
            CradleSite.on = false;
            int rooms = 0, belts = 0, wrong = 0;
            StringBuilder bad = new StringBuilder();
            for (var c : CradlePlan.CARDS.values()) {
                if (c.open()) continue;
                var b = c.box();
                BlockPos in = d.origin.offset(new BlockPos(b.x0() + 2, b.y0() + 1, b.z0() + 2).rotate(d.rotation));
                BlockPos wall = d.origin.offset(new BlockPos(b.x0() + 2, b.y0() - 1, b.z0() + 2).rotate(d.rotation));
                if (d.skipped.contains(new ChunkPos(in).toLong())) continue;
                rooms++;
                String w = lab.level.getBlockState(wall).getBlock().getDescriptionId();
                // A finished room may have anything standing there, but it has a floor.
                boolean done = CradleRooms.SPECS.containsKey(c.id());
                if (done ? lab.level.getBlockState(wall).isAir() || lab.level.getBlockState(wall).is(Blocks.GRAY_CONCRETE) : !lab.level.getBlockState(in).isAir() || !w.contains("concrete") && !w.contains("belt")) {
                    wrong++;
                    bad.append(' ').append(c.id()).append(' ').append(lab.level.getBlockState(in)).append('/').append(w);
                }
            }
            for (int z : new int[]{114, 118}) for (int x = 10; x <= 148; x++)
                if (lab.level.getBlockState(d.origin.offset(new BlockPos(x, 69, z).rotate(d.rotation))).getBlock().getDescriptionId().equals("block.create.belt")) belts++;
            // What it looks like from above and in section, for a person to judge.
            BlockPos a = d.origin.offset(new BlockPos(-30, 0, 70).rotate(d.rotation)), z = d.origin.offset(new BlockPos(160, 0, 156).rotate(d.rotation));
            try {
                com.tmac2k.allclear.test.CradleViews.draw(lab.level, "terrace", a.atY(97), z.atY(134), Path.of("views"));
            } catch (Exception x) {
                CradleLab.say("NOTE no pictures: " + x);
            }
            Files.writeString(Path.of("site.txt"), d.origin.getX() + " " + d.origin.getZ() + " " + d.rotation);
            String s = String.format("at %s turned %s; %d chunks drawn, %d left alone; %d rooms standing, %d wrong%s; %d trunk belt pieces of 278", d.origin.toShortString(), d.rotation, d.drawn.size(), d.skipped.size(), rooms, wrong, bad, belts);
            if (hut != null && !lab.level.getBlockState(hut).is(Blocks.CHEST)) return "FAIL a player's chest was built over; " + s;
            return wrong == 0 && d.skipped.size() == (hut == null ? 0 : 1) && belts >= 278 - 40 ? "PASS " + s : "FAIL " + s;
        }
    }

    /** An old world: somebody's house already stands in the best place there is. Saved, for {@link OldDrawn} after a restart. */
    public static final class Old implements Check {
        CradleSite.Data d;

        public void start(CradleLab lab) {
            d = CradleSite.Data.get(lab.level.getServer());
            CradleSite.on = true;
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (d.origin == null) return t > 40_000 || d.stage >= CradleSite.STAGES ? "FAIL no place found" : null;
            CradleSite.on = false;
            BlockPos at = d.origin.offset(new BlockPos(60, 0, 100).rotate(d.rotation));
            lab.level.getChunk(at);
            at = at.atY(lab.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) for (int y = 0; y < 4; y++)
                if (x % 4 == 0 || z % 4 == 0 || y == 3) lab.level.setBlock(at.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            lab.level.setBlock(at.offset(2, 0, 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            Files.writeString(Path.of("house.txt"), at.getX() + " " + at.getY() + " " + at.getZ());
            d.origin = null;
            d.setDirty();
            return "PASS a house at " + at.toShortString() + ", in the lab's first choice of place";
        }
    }

    public static final class OldDrawn extends Site {
        @Override
        void meddle(CradleLab lab) {}

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            String s = super.tick(lab, t);
            if (s == null || !s.startsWith("PASS")) return s;
            String[] h = Files.readString(Path.of("house.txt")).split(" ");
            BlockPos at = new BlockPos(Integer.parseInt(h[0]), Integer.parseInt(h[1]), Integer.parseInt(h[2]));
            if (chunks.contains(new ChunkPos(at))) return "FAIL it chose the house's place again";
            lab.level.getChunk(at);
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) if (!lab.level.getBlockState(at.offset(x, 3, z)).is(Blocks.OAK_PLANKS)) return "FAIL the house is damaged";
            return s + "; the house stands, and the lab went elsewhere";
        }
    }
}
