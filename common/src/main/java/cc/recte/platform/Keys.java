package cc.recte.platform;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Key codes shared by every version: GLFW's values. The legacy versions run on LWJGL 2, whose codes differ, and
 * translate with {@link #fromLwjgl2} and {@link #toLwjgl2}. Config files store keys by {@link #name}.
 */
public final class Keys {
    public static final int NONE = -1;
    public static final int SPACE = 32;
    public static final int A = 65;
    public static final int C = 67;
    public static final int V = 86;
    public static final int X = 88;
    public static final int ESCAPE = 256;
    public static final int ENTER = 257;
    public static final int TAB = 258;
    public static final int BACKSPACE = 259;
    public static final int DELETE = 261;
    public static final int RIGHT = 262;
    public static final int LEFT = 263;
    public static final int DOWN = 264;
    public static final int UP = 265;
    public static final int HOME = 268;
    public static final int END = 269;
    public static final int KP_ENTER = 335;
    public static final int LEFT_SHIFT = 340;
    public static final int LEFT_CONTROL = 341;
    public static final int LEFT_ALT = 342;
    public static final int RIGHT_SHIFT = 344;
    public static final int RIGHT_CONTROL = 345;
    public static final int RIGHT_ALT = 346;

    private static final Map<Integer, String> NAMES = new HashMap<Integer, String>();
    private static final Map<String, Integer> BY_NAME = new HashMap<String, Integer>();
    private static final int[] LWJGL2_TO_KEY = new int[256];
    private static final Map<Integer, Integer> KEY_TO_LWJGL2 = new HashMap<Integer, Integer>();

    static {
        Arrays.fill(LWJGL2_TO_KEY, NONE);
        add("ESCAPE", 256, 1);
        for (int digit = 1; digit <= 9; digit++) {
            add(String.valueOf(digit), 48 + digit, 1 + digit);
        }
        add("0", 48, 11);
        add("MINUS", 45, 12);
        add("EQUAL", 61, 13);
        add("BACKSPACE", 259, 14);
        add("TAB", 258, 15);
        String row1 = "QWERTYUIOP";
        for (int i = 0; i < row1.length(); i++) {
            add(String.valueOf(row1.charAt(i)), row1.charAt(i), 16 + i);
        }
        add("LEFT_BRACKET", 91, 26);
        add("RIGHT_BRACKET", 93, 27);
        add("ENTER", 257, 28);
        add("LEFT_CONTROL", 341, 29);
        String row2 = "ASDFGHJKL";
        for (int i = 0; i < row2.length(); i++) {
            add(String.valueOf(row2.charAt(i)), row2.charAt(i), 30 + i);
        }
        add("SEMICOLON", 59, 39);
        add("APOSTROPHE", 39, 40);
        add("GRAVE_ACCENT", 96, 41);
        add("LEFT_SHIFT", 340, 42);
        add("BACKSLASH", 92, 43);
        String row3 = "ZXCVBNM";
        for (int i = 0; i < row3.length(); i++) {
            add(String.valueOf(row3.charAt(i)), row3.charAt(i), 44 + i);
        }
        add("COMMA", 44, 51);
        add("PERIOD", 46, 52);
        add("SLASH", 47, 53);
        add("RIGHT_SHIFT", 344, 54);
        add("KP_MULTIPLY", 332, 55);
        add("LEFT_ALT", 342, 56);
        add("SPACE", 32, 57);
        add("CAPS_LOCK", 280, 58);
        for (int f = 1; f <= 10; f++) {
            add("F" + f, 289 + f, 58 + f);
        }
        add("NUM_LOCK", 282, 69);
        add("SCROLL_LOCK", 281, 70);
        add("KP_7", 327, 71);
        add("KP_8", 328, 72);
        add("KP_9", 329, 73);
        add("KP_SUBTRACT", 333, 74);
        add("KP_4", 324, 75);
        add("KP_5", 325, 76);
        add("KP_6", 326, 77);
        add("KP_ADD", 334, 78);
        add("KP_1", 321, 79);
        add("KP_2", 322, 80);
        add("KP_3", 323, 81);
        add("KP_0", 320, 82);
        add("KP_DECIMAL", 330, 83);
        add("F11", 300, 87);
        add("F12", 301, 88);
        for (int f = 13; f <= 18; f++) {
            add("F" + f, 289 + f, 87 + f);
        }
        add("F19", 308, 113);
        add("KP_EQUAL", 336, 141);
        add("KP_ENTER", 335, 156);
        add("RIGHT_CONTROL", 345, 157);
        add("KP_DIVIDE", 331, 181);
        add("PRINT_SCREEN", 283, 183);
        add("RIGHT_ALT", 346, 184);
        add("PAUSE", 284, 197);
        add("HOME", 268, 199);
        add("UP", 265, 200);
        add("PAGE_UP", 266, 201);
        add("LEFT", 263, 203);
        add("RIGHT", 262, 205);
        add("END", 269, 207);
        add("DOWN", 264, 208);
        add("PAGE_DOWN", 267, 209);
        add("INSERT", 260, 210);
        add("DELETE", 261, 211);
        add("LEFT_SUPER", 343, 219);
        add("RIGHT_SUPER", 347, 220);
        add("MENU", 348, 221);
        // GLFW keys that LWJGL 2 never reports; they only need names so 1.21.11 bindings survive a restart.
        addGlfwOnly("WORLD_1", 161);
        addGlfwOnly("WORLD_2", 162);
        for (int f = 20; f <= 25; f++) {
            addGlfwOnly("F" + f, 289 + f);
        }
        NAMES.put(NONE, "NONE");
        BY_NAME.put("NONE", NONE);
    }

    private Keys() {
    }

    private static void add(String name, int key, int lwjgl2) {
        addGlfwOnly(name, key);
        LWJGL2_TO_KEY[lwjgl2] = key;
        KEY_TO_LWJGL2.put(key, lwjgl2);
    }

    private static void addGlfwOnly(String name, int key) {
        NAMES.put(key, name);
        BY_NAME.put(name, key);
    }

    /** {@link #NONE} for codes without a GLFW equivalent, including LWJGL 2's KEY_NONE (0). */
    public static int fromLwjgl2(int code) {
        return code > 0 && code < LWJGL2_TO_KEY.length ? LWJGL2_TO_KEY[code] : NONE;
    }

    /** 0 (LWJGL 2's KEY_NONE) for keys LWJGL 2 cannot report. */
    public static int toLwjgl2(int key) {
        Integer code = KEY_TO_LWJGL2.get(key);
        return code == null ? 0 : code;
    }

    /** The GLFW-style constant name, for example "RIGHT_SHIFT"; "NONE" for unknown codes. */
    public static String name(int key) {
        String name = NAMES.get(key);
        return name == null ? "NONE" : name;
    }

    /** Inverse of {@link #name}; {@link #NONE} for unknown names. */
    public static int byName(String name) {
        Integer key = BY_NAME.get(name);
        return key == null ? NONE : key;
    }
}
