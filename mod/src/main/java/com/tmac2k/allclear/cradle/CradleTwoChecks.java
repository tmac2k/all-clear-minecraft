package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import com.tmac2k.allclear.story.CradleStory;
import com.tmac2k.allclear.story.Story;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Several players in CRADLE-01 (X9): two in a turned site at the same switches, a lift called from both ends, a late joiner. */
public final class CradleTwoChecks {
    private CradleTwoChecks() {}

    /** A player who counts how often quest 1's word reaches them. */
    private static final class Mock extends ServerPlayer {
        int told;

        Mock(CradleLab lab, com.mojang.authlib.GameProfile profile) {
            super(lab.level.getServer(), lab.level, profile, ClientInformation.createDefault());
            var wire = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
            new io.netty.channel.embedded.EmbeddedChannel(wire);
            net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(wire);
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(lab.level.getServer(), wire, this, net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false));
        }

        @Override
        public void sendSystemMessage(Component message) {
            if (message.getContents() instanceof TranslatableContents t && t.getKey().equals("message.allclear.cradle.way")) told++;
        }
    }

    public static final class Two implements Check {
        static final Rotation R = Rotation.CLOCKWISE_90;
        private final List<String> bad = new ArrayList<>();
        private final Check lift = com.tmac2k.allclear.cradle.rooms.Lifts.twoCalls();
        private CradleLab shaft;
        private BlockPos origin;

        @Override
        public void start(CradleLab lab) {
            origin = new BlockPos(lab.at.getX(), 0, lab.at.getZ());
            lab.hold(-140, -16, 0, 64);
            shaft = lab.beside(640, 0);
            lift.start(shaft);
        }

        private BlockPos p(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(R)); }

        private static Mock player(CradleLab lab, String name, BlockPos at) {
            var p = new Mock(lab, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
            p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            return p;
        }

        private void want(boolean is, String what) { if (!is) bad.add(what); }

        private static BlockPos rel(CradleLab lab, BlockPos p) { return p.subtract(lab.at); }

        /** A lever on a stone, working a switch, and a two-block shutter beside it that shows it. */
        private void rig(CradleLab lab, BlockPos lever, String id) {
            BlockPos l = rel(lab, lever);
            lab.put(l.getX(), l.getY() - 1, l.getZ(), "minecraft:stone");
            lab.put(l.getX(), l.getY(), l.getZ(), "minecraft:lever[face=floor,facing=north,powered=false]");
            CradleControls.bind(lab.level, lever, id, CradleControls.How.FLIP);
            for (int y = 1; y <= 2; y++)
                CradleControls.show(lab.level, lever.offset(0, y, 2), id, CradleLab.state("minecraft:iron_block"), CradleLab.state("minecraft:glass"));
        }

        private static void click(CradleLab lab, ServerPlayer p, BlockPos at) {
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            p.gameMode.useItemOn(p, lab.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        }

        private void clean(CradleLab lab, BlockPos lever, String id, boolean on, String when) {
            want(CradleControls.on(lab.level, id) == on, id + " should be " + (on ? "on " : "off ") + when);
            var s = lab.level.getBlockState(lever);
            want(s.hasProperty(BlockStateProperties.POWERED) && s.getValue(BlockStateProperties.POWERED) == on, id + " lever disagrees " + when);
            for (int y = 1; y <= 2; y++)
                want(lab.level.getBlockState(lever.offset(0, y, 2)).is(on ? net.minecraft.world.level.block.Blocks.GLASS : net.minecraft.world.level.block.Blocks.IRON_BLOCK),
                        id + " shutter half " + y + " disagrees " + when);
        }

        private void players(CradleLab lab) {
            BlockPos gate = p(-4, 100, 116), lever = p(40, 71, 99), a = p(44, 71, 99), b = p(48, 71, 99);
            Mock one = player(lab, "cradle-one", gate), two = player(lab, "cradle-two", gate);
            lab.level.addNewPlayer(one);
            lab.level.addNewPlayer(two);
            try {
                for (Mock m : List.of(one, two)) {
                    CradleStory.look(m, origin, R);
                    want(Story.has(m, "cradle_found"), m.getGameProfile().getName() + " did not find the gate");
                }
                // The First Loop lever, pulled by one with the other beside it: the lab's own hook, which asks the level's players.
                rig(lab, lever, "W2:main");
                one.setPos(lever.getX() + 0.5, lever.getY(), lever.getZ() + 1.5);
                two.setPos(lever.getX() + 10.5, lever.getY(), lever.getZ() + 0.5);
                click(lab, one, lever);
                want(Story.has(one, "cradle_loop"), "the puller has no cradle_loop");
                want(Story.has(two, "cradle_loop"), "the one within 32 has no cradle_loop");
                clean(lab, lever, "W2:main", true, "after one pull");
                click(lab, two, lever);
                clean(lab, lever, "W2:main", false, "after the other player pulls it back");

                rig(lab, a, "X9:a");
                rig(lab, b, "X9:b");
                for (BlockPos q : List.of(a, b)) { click(lab, one, q); click(lab, two, q); }
                clean(lab, a, "X9:a", false, "after two clicks in one tick");
                clean(lab, b, "X9:b", false, "after two clicks in one tick");
                for (BlockPos q : List.of(a, b)) { click(lab, one, q); click(lab, two, q); click(lab, one, q); }
                clean(lab, a, "X9:a", true, "after three clicks in one tick");
                clean(lab, b, "X9:b", true, "after three clicks in one tick");
                CradleControls.turn(lab.level, "X9:a", false, a, null);
                CradleControls.turn(lab.level, "X9:b", false, b, null);

                // Somebody who comes when all this is long done.
                Mock late = player(lab, "cradle-late", gate.offset(200, 0, 0));
                Story.award(late, "beacon_placed");
                for (int i = 0; i < 3; i++) CradleStory.look(late, origin, R);
                want(late.told == 1, "the late joiner was told the way " + late.told + " times");
                want(Story.has(late, "cradle_heard"), "the late joiner has no cradle_heard");
                // The beacon gives the way each time it is asked: before the gate is reached and after, and to somebody who placed none.
                CradleStory.asked(late, origin, R);
                want(late.told == 2, "the beacon did not give the way before the gate");
                Story.award(late, "cradle_found");
                CradleStory.asked(late, origin, R);
                want(late.told == 3, "the beacon went silent once the gate was reached");
                Mock guest = player(lab, "cradle-guest", gate.offset(200, 0, 0));
                CradleStory.asked(guest, origin, R);
                want(guest.told == 1 && Story.has(guest, "cradle_heard"), "a friend's beacon told a guest nothing");
                CradleStory.asked(guest, null, R);
                want(guest.told == 1, "a beacon gave the way in a world with no lab");
            } finally {
                lab.level.removePlayerImmediately(one, Entity.RemovalReason.DISCARDED);
                lab.level.removePlayerImmediately(two, Entity.RemovalReason.DISCARDED);
            }
        }

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 20) players(lab);
            String rode = lift.tick(shaft, t);
            if (rode == null || t < 20) return null;
            if (!bad.isEmpty()) return "FAIL " + String.join("; ", bad) + "; lift: " + rode;
            return rode.startsWith("PASS")
                    ? "PASS two players: both found it, one lever for both, shutters clean after double clicks, the late one told once; lift: " + rode.substring(5)
                    : rode;
        }
    }
}
