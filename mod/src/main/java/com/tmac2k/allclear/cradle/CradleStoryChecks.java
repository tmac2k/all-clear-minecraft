package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import com.tmac2k.allclear.cradle.rooms.Tunneler;
import com.tmac2k.allclear.story.CradleStory;
import com.tmac2k.allclear.story.Story;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

/** CRADLE-01's quest events, all of them, in a site that is turned and only imagined. */
public final class CradleStoryChecks {
    private CradleStoryChecks() {}

    public static final class Events implements Check {
        static final Rotation R = Rotation.CLOCKWISE_90;
        private final List<String> bad = new ArrayList<>();
        private BlockPos origin;

        @Override
        public void start(CradleLab lab) {
            origin = new BlockPos(lab.at.getX(), 0, lab.at.getZ());
            lab.hold(-120, 0, 0, 100);
        }

        private BlockPos p(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(R)); }

        /** A player the server does not list (a FakePlayer is refused advancements), with a connection that goes nowhere. */
        static ServerPlayer player(CradleLab lab) {
            var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "cradle-story");
            var p = new ServerPlayer(lab.level.getServer(), lab.level, profile, ClientInformation.createDefault());
            p.connection = net.neoforged.neoforge.common.util.FakePlayerFactory.get(lab.level, profile).connection;
            return p;
        }

        private static void go(ServerPlayer p, BlockPos at) { p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5); }

        private void want(ServerPlayer p, String event, boolean yes, String when) {
            if (Story.has(p, event) != yes) bad.add(event + (yes ? " missing " : " given ") + when);
            else CradleLab.say("NOTE " + event + (yes ? " given " : " not given ") + when);
        }

        private void at(ServerPlayer p, int x, int y, int z, String event, String when) {
            want(p, event, false, "before " + when);
            go(p, p(x, y, z));
            CradleStory.look(p, origin, R);
            want(p, event, true, when);
        }

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) {
            if (t < 5) return null;
            ServerPlayer p = player(lab), far = player(lab);
            go(p, p(-100, 70, 116));
            CradleStory.look(p, origin, R);
            want(p, "cradle_heard", false, "with no beacon");
            Story.award(p, "beacon_placed");
            // A world with no lab: nothing before the beacon, then all the main line waits for, and nothing of the rest.
            ServerPlayer none = player(lab);
            CradleStory.look(none, null, R);
            want(none, "cradle_reactor", false, "in a world with no lab, before the beacon");
            Story.award(none, "beacon_placed");
            CradleStory.look(none, null, R);
            // Run beside the walk this world does have a lab, and then nobody is given anything.
            boolean noLab = CradleSite.none(lab.level.getServer());
            for (String e : new String[]{"cradle_heard", "cradle_found", "cradle_deep", "cradle_drive", "cradle_reactor"}) want(none, e, noLab, noLab ? "in a world with no lab" : "while the lab is there to be walked");
            want(none, "cradle_lit", false, "in a world with no lab");
            CradleStory.look(p, origin, R);
            want(p, "cradle_heard", true, "with a beacon and a site");

            ServerPlayer digger = player(lab);
            at(digger, 170, -39, 110, "cradle_found", "in the Deep Hall, with no beacon and not by the gate");
            want(digger, "cradle_heard", true, "for somebody who dug in");

            at(p, -4, 100, 116, "cradle_found", "at the gate");
            at(p, 170, -39, 110, "cradle_deep", "in the Deep Hall");
            at(p, 40, 20, 150, "cradle_reactor", "in the Reactor Hall");
            at(p, 60, 115, 130, "cradle_garden", "in the Roof Garden");

            // The first switch through the lab's own switches, so that the hook is tried; the others only by name.
            BlockPos lever = p(40, 71, 99);
            go(p, lever);
            go(far, lever.offset(200, 0, 0));
            boolean was = CradleControls.on(lab.level, "W2:main");
            want(p, "cradle_loop", false, "before the lever");
            CradleControls.turn(lab.level, "W2:main", !was, lever, p);
            CradleControls.turn(lab.level, "W2:main", was, lever, null);
            want(p, "cradle_loop", true, "by the First Loop lever");
            CradleStory.pulled(Tunneler.SWITCH, lever, p, List.of(p, far));
            want(p, "cradle_drive", true, "by the Tunneler lever");
            want(far, "cradle_drive", false, "200 blocks from the lever");
            CradleStory.pulled("W5:line", lever, p, List.of(p));
            want(p, "cradle_ore", true, "by the Ore Hall switch");

            BlockPos floor = p(60, 69, 100), depot = floor.above();
            var under = lab.level.getBlockState(floor);
            var corner = lab.level.getBlockState(floor.east());
            var machine = CradleLab.state("create:depot");
            lab.level.setBlock(floor, Blocks.WHITE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            CradleStory.put(p, depot, machine, origin, R);
            want(p, "cradle_square", false, "on a floor with no orange");
            lab.level.setBlock(floor.east(), Blocks.ORANGE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            CradleStory.put(p, depot, machine, origin, R);
            want(p, "cradle_square", true, "on a marked square");
            lab.level.setBlock(floor, under, Block.UPDATE_CLIENTS);
            lab.level.setBlock(floor.east(), corner, Block.UPDATE_CLIENTS);

            want(p, "cradle_pit", false, "before the Builder");
            CradleStory.put(p, p(310, 70, 100), CradleLab.state("rftoolsbuilder:builder"), origin, R);
            want(p, "cradle_pit", true, "by a Builder in the pit hall");

            return bad.isEmpty() ? "PASS all ten place and switch events, turned " + R + "; the main line " + (noLab ? "goes on by itself where there is no lab" : "waits where there is a lab") : "FAIL " + bad;
        }
    }
}
