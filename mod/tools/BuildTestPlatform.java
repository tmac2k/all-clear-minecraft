// Writes the GameTest platform structure: a flat 13x1x13 stone floor with 5 blocks of air above.
// Run from the repo root:  java mod/tools/BuildTestPlatform.java
// Output: mod/src/main/resources/data/allclear/structure/platform.nbt

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.GZIPOutputStream;

public class BuildTestPlatform {
    static final int SX = 13, SY = 6, SZ = 13;

    public static void main(String[] args) throws IOException {
        String out = "mod/src/main/resources/data/allclear/structure/platform.nbt";
        new java.io.File(out).getParentFile().mkdirs();
        try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(out)))) {
            o.writeByte(10); o.writeUTF("");              // root compound
            intTag(o, "DataVersion", 3955);              // 1.21.1
            o.writeByte(9); o.writeUTF("size"); o.writeByte(3); o.writeInt(3);
            o.writeInt(SX); o.writeInt(SY); o.writeInt(SZ);
            // palette: 0 = stone, 1 = air
            o.writeByte(9); o.writeUTF("palette"); o.writeByte(10); o.writeInt(2);
            stringTag(o, "Name", "minecraft:stone"); o.writeByte(0);
            stringTag(o, "Name", "minecraft:air"); o.writeByte(0);
            // blocks
            o.writeByte(9); o.writeUTF("blocks"); o.writeByte(10); o.writeInt(SX * SY * SZ);
            for (int y = 0; y < SY; y++)
                for (int z = 0; z < SZ; z++)
                    for (int x = 0; x < SX; x++) {
                        o.writeByte(9); o.writeUTF("pos"); o.writeByte(3); o.writeInt(3);
                        o.writeInt(x); o.writeInt(y); o.writeInt(z);
                        intTag(o, "state", y == 0 ? 0 : 1);
                        o.writeByte(0);
                    }
            o.writeByte(9); o.writeUTF("entities"); o.writeByte(10); o.writeInt(0);
            o.writeByte(0); // end root
        }
        System.out.println("Wrote " + out);
    }

    static void intTag(DataOutputStream o, String name, int v) throws IOException {
        o.writeByte(3); o.writeUTF(name); o.writeInt(v);
    }

    static void stringTag(DataOutputStream o, String name, String v) throws IOException {
        o.writeByte(8); o.writeUTF(name); o.writeUTF(v);
    }
}
