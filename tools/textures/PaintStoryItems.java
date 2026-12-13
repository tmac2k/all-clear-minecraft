import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Paints chapter 1's item and block textures (16x16) from ASCII maps, in the storyboard's color
 * language: player orange, hull white, graphite. Simple, low-detail, voxel-honest.
 *
 *   java tools/textures/PaintStoryItems.java mod/src/main/resources/assets/allclear/textures
 */
public class PaintStoryItems {
    static final Map<Character, Integer> P = Map.ofEntries(
            Map.entry('.', 0x00000000),
            Map.entry('k', 0xFF141618),   // near black
            Map.entry('g', 0xFF2B2F33),   // graphite
            Map.entry('G', 0xFF454B51),   // light graphite
            Map.entry('s', 0xFF7C858C),   // steel
            Map.entry('S', 0xFFB4BCC2),   // bright steel
            Map.entry('w', 0xFFD9DCDB),   // hull white
            Map.entry('W', 0xFFF2F2EE),   // hull white, lit
            Map.entry('o', 0xFFE8742A),   // Marian orange
            Map.entry('O', 0xFFFFA24C),   // orange, lit
            Map.entry('d', 0xFF9A4515),   // orange, shadow
            Map.entry('y', 0xFFFFE08A),   // flame core
            Map.entry('r', 0xFFD8341C),   // flare red
            Map.entry('R', 0xFF8E1E10),   // flare red, shadow
            Map.entry('c', 0xFFC4703E),   // copper
            Map.entry('C', 0xFFE09A62),   // copper, lit
            Map.entry('e', 0xFF7A3E22),   // copper, shadow
            Map.entry('p', 0xFF1F5A3A),   // circuit board
            Map.entry('P', 0xFF2E7D52),   // circuit board, lit
            Map.entry('a', 0xFFD9B44A),   // gold trace
            Map.entry('b', 0xFF3A86C8),   // glass blue
            Map.entry('B', 0xFF9FD3FF),   // glass blue, lit
            Map.entry('v', 0xFFA9D40A),   // Vigilite, caustic chartreuse (2026-12-02; was a muted green)
            Map.entry('V', 0xFFEEFF65),   // Vigilite, lit
            Map.entry('x', 0xFF495C04),   // Vigilite, shadow
            Map.entry('q', 0xFFFF7A1A),   // Cradlium orange (back from cobalt, 2026-12-02)
            Map.entry('Q', 0xFFFFA347),   // Cradlium, lit
            Map.entry('z', 0xFF8A2E08),   // Cradlium, shadow
            Map.entry('Z', 0xFFFFF1CC),   // Cradlium, sparkle
            Map.entry('n', 0xFF3A1206),   // Cradlium, outline
            Map.entry('N', 0xFFB8400C),   // Cradlium, deep
            Map.entry('m', 0xFF252E03),   // Vigilite, outline
            Map.entry('M', 0xFF779508),   // Vigilite, deep
            Map.entry('l', 0xFFC6F510),   // Vigilite, light
            Map.entry('h', 0xFF202D38)    // Hexium, outline
    );

    /**
     * The ingot bar: vanilla's iron ingot, pixel for pixel in silhouette and shading, as All The Ores and
     * the rest of the pack use it, so ours sit in a row with theirs. Traced from iron_ingot.png by tone:
     * H highlight (white), L light (top face), M mid, S shadow (the two shadow greys), D dark (the lit
     * edge), O outline (the shadowed edge).
     */
    static final String[] BAR = {
            "................",
            "................",
            "..........DD....",
            ".......DDDMMS...",
            "....DDDMLLLLMS..",
            ".DDDMLLLLLLLLMS.",
            "DHLLLLLLLLLLHHLS",
            "DMHLLLLLLHHHLSMO",
            "DMMHLLHHHLSSSSMO",
            "DMMMHHLSSSSMMMMO",
            "DSMMLSSSSSMMSOO.",
            ".DSMLSSSSOOO....",
            "..DSMSOOOO......",
            "...DDOO.........",
            "................",
            "................"};

    /**
     * Paints the bar in one metal's tones (six palette letters, in the order O D S M L H). An alloy adds
     * a second metal as diagonal streaks along the bar's slant, so it still reads as the two it is made of.
     */
    static String[] bar(String tones, String streak) {
        String roles = "ODSMLH";
        String[] out = new String[16];
        for (int y = 0; y < 16; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < 16; x++) {
                int r = roles.indexOf(BAR[y].charAt(x));
                boolean band = streak != null && r > 0 && Math.floorMod(x + y, 6) < 2;
                row.append(r < 0 ? '.' : (band ? streak : tones).charAt(r));
            }
            out[y] = row.toString();
        }
        return out;
    }

    static final Map<String, String[]> TEX = Map.ofEntries(
            Map.entry("item/marian_multitool", new String[] {
                    "................",
                    "...GsSSs........",
                    "..Gs....sS......",
                    ".Gs......Ss.....",
                    ".g.......kSs....",
                    "........kgsS....",
                    ".......kgk.s....",
                    "......kgk.......",
                    ".....odk........",
                    "....odo.........",
                    "...odo..........",
                    "..odo...........",
                    ".gdo............",
                    ".gg.............",
                    "................",
                    "................"}),
            Map.entry("item/cutting_torch", new String[] {
                    "................",
                    "..........y.....",
                    ".........yOy....",
                    "..........S.....",
                    ".........Ss.....",
                    "........Ss......",
                    ".......gsg......",
                    "......gGgk......",
                    ".....oOok.......",
                    "....oOOdk.......",
                    "...oOOodk.......",
                    "...oOodd........",
                    "...doddk........",
                    "....kkk.........",
                    "................",
                    "................"}),
            Map.entry("item/flare", new String[] {
                    "................",
                    "................",
                    "...........ww...",
                    "..........wWw...",
                    ".........rwr....",
                    "........rrR.....",
                    ".......rrR......",
                    "......rrR.......",
                    ".....rOR........",
                    "....rrR.........",
                    "...rrR..........",
                    "..kkR...........",
                    "..kk............",
                    "................",
                    "................",
                    "................"}),
            Map.entry("block/flare", new String[] {
                    "................",
                    ".......y........",
                    "......yOy.......",
                    "......OyO.......",
                    ".......w........",
                    ".......r........",
                    ".......r........",
                    ".......R........",
                    ".......r........",
                    ".......R........",
                    ".......r........",
                    ".......R........",
                    ".......k........",
                    ".......k........",
                    "................",
                    "................"}),
            Map.entry("item/signal_board", new String[] {
                    "................",
                    "................",
                    "..pppppppppppp..",
                    "..pPPaPPPPaPPp..",
                    "..pPkkaaaakkPp..",
                    "..pPkkPPPakkPp..",
                    "..paaaPGGaaaPp..",
                    "..pPPaPGGPPaPp..",
                    "..pPPaPPPPPaPp..",
                    "..pPkkaaakkPPp..",
                    "..pPkkPPakkPPp..",
                    "..pPPPPPaPPPPp..",
                    "..pppppppppppp..",
                    "...a.a.a.a.a....",
                    "................",
                    "................"}),
            Map.entry("item/hull_hatch", new String[] {
                    "................",
                    "....gwwwwwwg....",
                    "....wWWWWWWw....",
                    "....wWgbbgWw....",
                    "....wWbBBbWw....",
                    "....wWgbbgWw....",
                    "....wWWWWWWw....",
                    "....oooooooo....",
                    "....wWWWWWWw....",
                    "....wWWWWsSw....",
                    "....wWWWWsSw....",
                    "....wWWWWWWw....",
                    "....wWWWWWWw....",
                    "....oooooooo....",
                    "....gwwwwwwg....",
                    "................"}),
            Map.entry("block/hull_hatch_top", new String[] {
                    "gggggggggggggggg",
                    "gwwwwwwwwwwwwwwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWggggggWWWwg",
                    "gwWWgbbbbbbgWWwg",
                    "gwWWgbBBBbbgWWwg",
                    "gwWWgbBbbbbgWWwg",
                    "gwWWgbbbbbbgWWwg",
                    "gwWWWggggggWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "goooooooooooooog",
                    "gOOOOOOOOOOOOOOg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg"}),
            Map.entry("block/hull_hatch_bottom", new String[] {
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWgsSwg",
                    "gwWWWWWWWWWgsSwg",
                    "gwWWWWWWWWWgsSwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "goooooooooooooog",
                    "gOOOOOOOOOOOOOOg",
                    "gwwwwwwwwwwwwwwg",
                    "gkkkkkkkkkkkkkkg",
                    "gggggggggggggggg"}),
            Map.entry("block/noisemaker", new String[] {
                    "......kssk......",
                    "......sSSs......",
                    ".......ss.......",
                    "..ceeeeeeeeeec..",
                    "..cCCCCCCCCCCe..",
                    "..cCcccccccCCe..",
                    "..cCcoooooocCe..",
                    "..cCcoOOOOocCe..",
                    "..cCcoooooocCe..",
                    "..cCcccccccCCe..",
                    "..cCkCkCkCkCCe..",
                    "..cCCCCCCCCCCe..",
                    "..cCcccccccCCe..",
                    "..ceeeeeeeeeec..",
                    "..gggggggggggg..",
                    "................"}),
            Map.entry("block/suit_sensor", new String[] {
                    "gggggggggggggggg",
                    "gGGGGGGGGGGGGGGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGkddddddddddkGg",
                    "gGkdoooooooodkGg",
                    "gGkdoOOOOOOodkGg",
                    "gGkdoOyyyyOodkGg",
                    "gGkdoOyyyyOodkGg",
                    "gGkdoOOOOOOodkGg",
                    "gGkdoooooooodkGg",
                    "gGkddddddddddkGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGsGGGGGGGGGGsGg",
                    "gGGGGGGGGGGGGGGg",
                    "gggggggggggggggg"}),
            Map.entry("block/suit_sensor_idle", new String[] {
                    "gggggggggggggggg",
                    "gGGGGGGGGGGGGGGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGkkddddddddkkGg",
                    "gGkkdooooookkkGg",
                    "gGkkdoOOOookkkGg",
                    "gGkkdoOOOookkkGg",
                    "gGkkdooooookkkGg",
                    "gGkkddddddddkkGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGkkkkkkkkkkkkGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGsGGGGGGGGGGsGg",
                    "gGGGGGGGGGGGGGGg",
                    "gggggggggggggggg"}),
            Map.entry("block/suit_sensor_side", new String[] {
                    "gggggggggggggggg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGkGkGkGkGkGkGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gooooooooooooooo",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gGGGGGGGGGGGGGGg",
                    "gggggggggggggggg"}),
            // ---- chapter 3: Cradlium (the player's orange, warm and molten) and the survey beacon
            Map.entry("item/raw_cradlium", new String[] {
                    "................",
                    "................",
                    "......zzz.......",
                    "....zzqQQz......",
                    "...zqQZQqqz.....",
                    "...zQZQqqqqzz...",
                    "..zqQQqqQQqqz...",
                    "..zqqqqQZQqqz...",
                    "..zzqqqQQqqzz...",
                    "...zzqqqqqzzk...",
                    "....zzzqzzkk....",
                    ".....kkzzkk.....",
                    "................",
                    "................",
                    "................",
                    "................"}),
            Map.entry("item/cradlium_ingot", bar("nzNqQZ", null)),
            Map.entry("item/vigilite_ingot", bar("mxMvlV", null)),
            Map.entry("item/hexium_ingot", bar("hGsSwB", null)),
            Map.entry("block/cradlium_block", new String[] {
                    "zzzzzzzzzzzzzzzz",
                    "zQQQQQQQQQQQQQQz",
                    "zQZZQQqqqqqqqqqz",
                    "zQZQQqqqqqqqqqQz",
                    "zQQqqqqzzqqqqqqz",
                    "zQqqqqzkkzqqqqqz",
                    "zQqqqqzzzzqqqqqz",
                    "zQqqqqqqqqqqqqqz",
                    "zQqqqqqqqqqQQqqz",
                    "zQqqqqqqqqQZZqqz",
                    "zQqqqzzqqqqQQqqz",
                    "zQqqzkkzqqqqqqQz",
                    "zQqqzzzzqqqqqqQz",
                    "zQqqqqqqqqqqqqqz",
                    "zqqqqqqqqqqqqqQz",
                    "zzzzzzzzzzzzzzzz"}),
            Map.entry("item/marian_multitool_mk2", new String[] {
                    "................",
                    "...dOyyO........",
                    "..dO....yO......",
                    ".dO......Oo.....",
                    ".d.......kOo....",
                    "........kgOO....",
                    ".......kgk.o....",
                    "......kgk.......",
                    ".....wsk........",
                    "....wsw.........",
                    "...wsw..........",
                    "..wsw...........",
                    ".gsw............",
                    ".gg.............",
                    "................",
                    "................"}),
            Map.entry("block/survey_beacon_side", new String[] {
                    "................",
                    "...gggggggggg...",
                    "...gwWWWWWWwg...",
                    "...gwkkkkkkwg...",
                    "...gwkbBBbkwg...",
                    "...gwkkkkkkwg...",
                    "...gwWWWWWWwg...",
                    "...goooooooog...",
                    "...gwWWWWWWwg...",
                    "...gwWWsSWWwg...",
                    "...gwWWsSWWwg...",
                    "...gwWWWWWWwg...",
                    "...goooooooog...",
                    "...gwwwwwwwwg...",
                    "...gGGGGGGGGg...",
                    "...gggggggggg..."}),
            // ---- chapter 4: Vigilite (the Restless's pale green)
            Map.entry("item/vigilite_shard", new String[] {
                    "................",
                    "................",
                    "..........V.....",
                    ".........VVx....",
                    "........VvVx....",
                    ".......VvVvx....",
                    "......VvVvxx....",
                    ".....VvVvvx.....",
                    "....VVvvvx......",
                    "....VvvvxV......",
                    "...xvvvx.Vx.....",
                    "...xvvx..xx.....",
                    "...xxx..........",
                    "................",
                    "................",
                    "................"}),
            Map.entry("item/vigilite_lens", new String[] {
                    "................",
                    ".....eccccce....",
                    "....cCCCCCCCc...",
                    "...cCxvvvvvxCc..",
                    "...cCvVVvvvvCc..",
                    "...cCvVvvvvvCc..",
                    "...cCvvvvvvvCc..",
                    "...cCvvvvvVvCc..",
                    "...cCxvvvvvxCc..",
                    "....cCCCCCCCc...",
                    ".....ecccccc....",
                    "........ce......",
                    "........ce......",
                    "........ce......",
                    "........ee......",
                    "................"}),
            Map.entry("block/vigilite_heart", new String[] {
                    "................",
                    "......V.........",
                    ".....VV....V....",
                    ".....Vv...VV....",
                    "....VVvx..Vv....",
                    "....VvVx.VVvx...",
                    "...VVvvxVVvvx...",
                    "...VvVvxVvVvx...",
                    "..VVvvvxVvvvxx..",
                    "..VvVvvxvVvvvx..",
                    "..VvvvvxvvvVvx..",
                    "..xvvvvxvvvvvx..",
                    "..xxvvxxxvvvxx..",
                    "...xxxxxxxxxx...",
                    "....gggggggg....",
                    "................"}),
            // ---- chapter 5: Concord (Cradlium's orange and Vigilite's green, bound together)
            Map.entry("item/concord_ingot", bar("nzNqQZ", "mxMvlV")),  // Cradlium streaked with Vigilite
            // ---- chapter 6: the long-range relay (hull white and Marian orange, a dish on top)
            Map.entry("block/relay_side", new String[] {
                    "gggggggggggggggg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWkkkkkkkkkkWwg",
                    "gwWkbBbbbbbBkWwg",
                    "gwWkbbbbbbbbkWwg",
                    "gwWkkkkkkkkkkWwg",
                    "gwWWWWWWWWWWWWwg",
                    "goooooooooooooog",
                    "gOOOOOOOOOOOOOOg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWsSsSsSsSsSWwg",
                    "gwWsSsSsSsSsSWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gGGGGGGGGGGGGGGg",
                    "gggggggggggggggg"}),
            Map.entry("block/relay_top", new String[] {
                    "gggggggggggggggg",
                    "gwwwwwwwwwwwwwwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwWSSSSSSSSSSWwg",
                    "gwWSsssssssssSWg",
                    "gwWSsSSSSSSsSWwg",
                    "gwWSsSoOOoSsSWwg",
                    "gwWSsSOyyOSsSWwg",
                    "gwWSsSOyyOSsSWwg",
                    "gwWSsSoOOoSsSWwg",
                    "gwWSsSSSSSSsSWwg",
                    "gwWSsssssssssSWg",
                    "gwWSSSSSSSSSSWwg",
                    "gwWWWWWWWWWWWWwg",
                    "gwwwwwwwwwwwwwwg",
                    "gggggggggggggggg"}),
            // ---- chapter 7: Hexium (STEWARD's white and cyan) and the two alloys it makes
            Map.entry("item/hexium_shard", new String[] {
                    "................",
                    "................",
                    "......SWWS......",
                    ".....SWBBWS.....",
                    "....SWBbbBWS....",
                    "....WBbWWbBW....",
                    "....WBbWWbBW....",
                    "....SWBbbBWS....",
                    ".....SWBBWS.....",
                    "......SWWS......",
                    ".......ss.......",
                    "................",
                    "................",
                    "................",
                    "................",
                    "................"}),
            Map.entry("item/mandate_ingot", bar("nzNqQZ", "hGsSwB")),  // Cradlium streaked with Hexium
            Map.entry("item/vesper_ingot", bar("mxMvlV", "hGsSwB")),   // Vigilite streaked with Hexium
            // ---- one signature item per alloy
            Map.entry("item/mandate_blade", new String[] {
                    "..............dW",
                    ".............dWO",
                    "............dWOd",
                    "...........dWOd.",
                    "..........dWOd..",
                    ".........dWOd...",
                    "........dWOd....",
                    ".......dWOd.....",
                    "..k...dWOd......",
                    "..kk.dWOd.......",
                    "...kkWOd........",
                    "....kkd.........",
                    "...kSkk.........",
                    "..kSk..k........",
                    ".kSk............",
                    ".kk............."}),
            Map.entry("item/vesper_cloak", new String[] {
                    "................",
                    "....xx....xx....",
                    "...xVVx..xVVx...",
                    "...xVvVxxVvVx...",
                    "...xVvVVVVvVx...",
                    "....xVvBBvVx....",
                    "....xVvWWvVx....",
                    "....xVvBBvVx....",
                    "....xVvvvvVx....",
                    "....xVVvvVVx....",
                    "....xVvVVvVx....",
                    "....xVvVVvVx....",
                    "....xVVVVVVx....",
                    ".....xxxxxx.....",
                    "................",
                    "................"}),
            Map.entry("item/concord_bell", new String[] {
                    "................",
                    ".......kk.......",
                    "......kOOk......",
                    ".....kOyyOk.....",
                    ".....kOVVOk.....",
                    "....kOVvvVOk....",
                    "....kOVvvVOk....",
                    "....kOVvvVOk....",
                    "...kOOVvvVOOk...",
                    "...kOVVVVVVOk...",
                    "..kOOOOOOOOOOk..",
                    "..kkkkkkkkkkkk..",
                    ".......kk.......",
                    ".......yy.......",
                    "................",
                    "................"}),
            // ---- chapter 9: the Keystone (all three faction colours in one stone)
            Map.entry("item/keystone", new String[] {
                    "................",
                    "......gggg......",
                    ".....gOOVVg.....",
                    "....gOyOVVVg....",
                    "...gOOOdxVVVg...",
                    "...gOOdkkxVVg...",
                    "...goOdkkxvVg...",
                    "...gSSSkkBBBg...",
                    "...gSWSkkBBbg...",
                    "...gSSWSBBbbg...",
                    "....gSSSBbbg....",
                    ".....gSSbbg.....",
                    "......gggg......",
                    "................",
                    "................",
                    "................"}),
            Map.entry("block/survey_beacon_top", new String[] {
                    "................",
                    "................",
                    "................",
                    "...gggggggggg...",
                    "...gddddddddg...",
                    "...gdoooooodg...",
                    "...gdoOOOOodg...",
                    "...gdoOyyOodg...",
                    "...gdoOyyOodg...",
                    "...gdoOOOOodg...",
                    "...gdoooooodg...",
                    "...gddddddddg...",
                    "...gggggggggg...",
                    "................",
                    "................",
                    "................"})
    );

    public static void main(String[] args) throws IOException {
        File root = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        for (var e : TEX.entrySet()) {
            String[] rows = e.getValue();
            if (rows.length != 16) throw new IllegalStateException(e.getKey() + " has " + rows.length + " rows");
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 16; y++) {
                if (rows[y].length() != 16) throw new IllegalStateException(e.getKey() + " row " + y + " is " + rows[y].length() + " wide");
                for (int x = 0; x < 16; x++) {
                    Integer c = P.get(rows[y].charAt(x));
                    if (c == null) throw new IllegalStateException(e.getKey() + ": unknown color '" + rows[y].charAt(x) + "'");
                    img.setRGB(x, y, c);
                }
            }
            File out = new File(root, e.getKey() + ".png");
            out.getParentFile().mkdirs();
            ImageIO.write(img, "png", out);
        }
        System.out.println("Painted " + TEX.size() + " textures into " + root);
    }
}
