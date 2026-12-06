package com.tmac2k.allclear.worldgen.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tmac2k.allclear.worldgen.design.ScoutModel.Cell;
import com.tmac2k.allclear.worldgen.design.ScoutModel.Part;
import com.tmac2k.allclear.worldgen.design.ScoutModel.Pos;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The survey skiff has to balance, or it tips over the moment it leaves the deck. */
class ScoutModelTest {
    private final Map<Pos, Cell> model = ScoutModel.build();
    private final double[] centre = ScoutModel.massAndCentre(model);

    @Test
    void levititeCarriesMostOfTheWeightButNotAllOfIt() {
        double share = ScoutModel.centreOf(model, Part.LEVITITE)[0] * ScoutModel.LEVITITE_LIFT / centre[0];
        // Under 1, or it would never come down; near LIFT_SHARE, or the belly thrusters can't hold it up gently.
        assertTrue(share < 0.95 && share > 0.8, "levitite carries " + share + " of the weight");
        assertEquals(ScoutModel.LIFT_SHARE, share, 0.03);
    }

    @Test
    void liftActsThroughTheCentreOfMass() {
        double[] levitite = ScoutModel.centreOf(model, Part.LEVITITE), thrusters = ScoutModel.centreOf(model, Part.LIFT_THRUSTER);
        assertEquals(centre[1], levitite[1], 0.15, "levitite is off the centre of mass along the hull");
        assertEquals(centre[3], levitite[3], 0.15, "levitite is off the centre of mass across the hull");
        assertEquals(centre[1], thrusters[1], 0.15, "belly thrusters are off the centre of mass along the hull");
        assertEquals(centre[3], thrusters[3], 0.15, "belly thrusters are off the centre of mass across the hull");
        assertTrue(levitite[2] > centre[2] + 1, "levitite must sit above the centre of mass to keep the skiff upright");
        double[] descent = ScoutModel.centreOf(model, Part.DOWN_THRUSTER);
        assertEquals(1, (int) descent[0]);
        assertEquals(centre[1], descent[1], 0.15, "the descent thruster is off the centre of mass along the hull");
        assertEquals(centre[3], descent[3], 0.15, "the descent thruster is off the centre of mass across the hull");
    }

    @Test
    void enginesPushThroughTheCentreOfMass() {
        double[] engines = ScoutModel.centreOf(model, Part.MAIN_THRUSTER);
        assertEquals(2, (int) engines[0]);
        // The levitite drags hard at low speed, and it sits in the roof: engines level with the centre of mass
        // let that drag tip the nose up 15 degrees (flight test). Between the two, they cancel part of it.
        assertTrue(engines[2] > centre[2] && engines[2] < ScoutModel.centreOf(model, Part.LEVITITE)[2], "the engines would pitch the nose");
        assertEquals(centre[3], engines[3], 0.15, "the engines would turn the skiff on their own");
    }

    @Test
    void theRetroThrustersBrakeStraight() {
        double[] retro = ScoutModel.centreOf(model, Part.RETRO_THRUSTER);
        assertEquals(2, (int) retro[0]);
        assertEquals(centre[3], retro[3], 0.15, "the retros would turn the skiff as they brake");
        // Below the centre of mass, so braking dips the nose against the levitite drag that lifts it.
        assertTrue(retro[2] < centre[2], "the retros would pitch the nose up as they brake");
        for (var e : model.entrySet())
            if (e.getValue().part() == Part.RETRO_THRUSTER) assertEquals("west", e.getValue().facing(), "a retro thruster must push aft");
    }

    @Test
    void nothingStandsInAThrustersExhaust() {
        // Create Propulsion checks ten blocks behind each nozzle for blocks of the same craft.
        for (var e : model.entrySet()) {
            Part part = e.getValue().part();
            if (part != Part.LIFT_THRUSTER && part != Part.MAIN_THRUSTER && part != Part.DOWN_THRUSTER && part != Part.RETRO_THRUSTER) continue;
            Pos p = e.getKey();
            for (int k = 1; k <= 10; k++) {
                Pos behind = part == Part.LIFT_THRUSTER ? new Pos(p.x(), p.y() - k, p.z())
                        : part == Part.DOWN_THRUSTER ? new Pos(p.x(), p.y() + k, p.z())
                        : part == Part.RETRO_THRUSTER ? new Pos(p.x() + k, p.y(), p.z()) : new Pos(p.x() - k, p.y(), p.z());
                assertFalse(model.containsKey(behind), "a block at " + behind + " blocks the thruster at " + p);
            }
        }
    }

    @Test
    void everyThrottleHasItsTransmitterAndReceivers() {
        for (ScoutModel.Channel channel : ScoutModel.Channel.values()) {
            long levers = model.values().stream().filter(c -> c.part() == Part.LEVER && c.channel() == channel).count();
            long senders = model.values().stream().filter(c -> c.part() == Part.LINK && c.channel() == channel && !c.flag()).count();
            long receivers = model.values().stream().filter(c -> c.part() == Part.LINK && c.channel() == channel && c.flag()).count();
            assertEquals(1, levers, channel + " levers");
            assertEquals(1, senders, channel + " transmitters");
            assertEquals(channel == ScoutModel.Channel.LIFT || channel == ScoutModel.Channel.RETRO ? 2 : 1, receivers, channel + " receivers");
        }
    }

    @Test
    void theThrottlesStandInARowToTheTypewritersRight() {
        // SkiffPilot finds the levers from the typewriter: keys towards the pilot (west), then port, lift
        // and starboard throttles to starboard of it, one cell apart.
        Pos typewriter = model.entrySet().stream().filter(e -> e.getValue().part() == Part.TYPEWRITER).map(Map.Entry::getKey).findFirst().orElseThrow();
        assertEquals("west", model.get(typewriter).facing());
        ScoutModel.Channel[] row = {ScoutModel.Channel.PORT, ScoutModel.Channel.LIFT, ScoutModel.Channel.STARBOARD, ScoutModel.Channel.DOWN};
        for (int k = 0; k < row.length; k++) {
            Cell c = model.get(new Pos(typewriter.x(), typewriter.y(), typewriter.z() + k + 1));
            assertTrue(c != null && c.part() == Part.LEVER && c.channel() == row[k], "no " + row[k] + " throttle " + (k + 1) + " to the typewriter's right");
        }
        // The retro throttle stands one cell behind the typewriter, toward the pilot.
        Cell retro = model.get(new Pos(typewriter.x() - 1, typewriter.y(), typewriter.z()));
        assertTrue(retro != null && retro.part() == Part.LEVER && retro.channel() == ScoutModel.Channel.RETRO, "no retro throttle behind the typewriter");
    }
}
