package cc.recte.module.impl.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** Builds small KNM1 files for tests: every part is one quad, every track rests at the identity. */
final class Knm1 {
    static final float[] REST = {0, 0, 0, 0, 0, 0, 1};

    private Knm1() {
    }

    /** A valid header; the part named "blade" takes the finish. */
    static JsonObject header(int version, float scale, String... parts) {
        JsonObject header = new JsonObject();
        header.addProperty("version", version);
        header.addProperty("scale", scale);
        JsonArray partList = new JsonArray();
        for (String name : parts) {
            JsonObject part = new JsonObject();
            part.addProperty("name", name);
            part.add("pivot", array(0, 0, 0));
            part.addProperty("vertices", 32);
            part.addProperty("tint", name.equals("blade"));
            part.add("equip", track(REST, REST));
            part.add("inspect", track(REST, REST));
            part.add("attack", track(REST, REST));
            partList.add(part);
        }
        header.add("parts", partList);
        header.add("root", motion());
        header.add("arm", motion());
        return header;
    }

    static JsonObject motion() {
        JsonObject motion = new JsonObject();
        motion.add("idle", track(REST));
        motion.add("equip", track(REST, REST));
        motion.add("inspect", track(REST, REST));
        motion.add("attack", track(REST, REST));
        return motion;
    }

    static JsonArray track(float[]... frames) {
        JsonArray track = new JsonArray();
        for (float[] frame : frames) {
            track.add(array(frame));
        }
        return track;
    }

    static JsonArray array(float... values) {
        JsonArray array = new JsonArray();
        for (float value : values) {
            array.add(new JsonPrimitive(value));
        }
        return array;
    }

    /** One quad in the z = 0 plane facing +z, 0.1 wide and 0.2 tall, with uv over the whole texture. */
    static float[] quad() {
        return new float[] {
                0, 0, 0, 0, 1, 0, 0, 1,
                0.1f, 0, 0, 1, 1, 0, 0, 1,
                0.1f, 0.2f, 0, 1, 0, 0, 0, 1,
                0, 0.2f, 0, 0, 0, 0, 0, 1};
    }

    /** The file for the header, with a {@link #quad} for each part and the given bytes after them. */
    static byte[] file(JsonObject header, byte... trailer) {
        byte[] json = header.toString().getBytes(StandardCharsets.UTF_8);
        int parts = header.getAsJsonArray("parts").size();
        ByteBuffer buffer = ByteBuffer.allocate(8 + json.length + parts * 32 * 4 + trailer.length);
        buffer.putInt(0x4B4E4D31).putInt(json.length).put(json);
        for (int i = 0; i < parts; i++) {
            for (float value : quad()) {
                buffer.putFloat(value);
            }
        }
        buffer.put(trailer);
        return buffer.array();
    }

    static JsonObject part(JsonObject header, int index) {
        return header.getAsJsonArray("parts").get(index).getAsJsonObject();
    }
}
