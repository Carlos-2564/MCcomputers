package dev.mcterm.client;

/**
 * SDL/USB-HID scancodes (what Minecraft 26.3 hands to KeyEvent#key) -> X11 keysyms,
 * which is what an RFB KeyEvent carries.
 */
public final class Keysyms {
    private Keysyms() {
    }

    private static final int SC_A = 4;
    private static final int SC_Z = 29;
    private static final int SC_1 = 30;
    private static final int SC_9 = 38;
    private static final int SC_0 = 39;
    private static final int SC_RETURN = 40;
    private static final int SC_ESCAPE = 41;
    private static final int SC_BACKSPACE = 42;
    private static final int SC_TAB = 43;
    private static final int SC_SPACE = 44;
    private static final int SC_MINUS = 45;
    private static final int SC_EQUALS = 46;
    private static final int SC_LEFTBRACKET = 47;
    private static final int SC_RIGHTBRACKET = 48;
    private static final int SC_BACKSLASH = 49;
    private static final int SC_SEMICOLON = 51;
    private static final int SC_APOSTROPHE = 52;
    private static final int SC_GRAVE = 53;
    private static final int SC_COMMA = 54;
    private static final int SC_PERIOD = 55;
    private static final int SC_SLASH = 56;
    private static final int SC_CAPSLOCK = 57;
    private static final int SC_F1 = 58;
    private static final int SC_F12 = 69;
    private static final int SC_INSERT = 73;
    private static final int SC_HOME = 74;
    private static final int SC_PAGEUP = 75;
    private static final int SC_DELETE = 76;
    private static final int SC_END = 77;
    private static final int SC_PAGEDOWN = 78;
    private static final int SC_RIGHT = 79;
    private static final int SC_LEFT = 80;
    private static final int SC_DOWN = 81;
    private static final int SC_UP = 82;
    private static final int SC_KP_ENTER = 88;
    private static final int SC_LCTRL = 224;
    private static final int SC_LSHIFT = 225;
    private static final int SC_LALT = 226;
    private static final int SC_LGUI = 227;
    private static final int SC_RCTRL = 228;
    private static final int SC_RSHIFT = 229;
    private static final int SC_RALT = 230;
    private static final int SC_RGUI = 231;

    /** Returns the X11 keysym for a scancode, or -1 when unmapped. */
    public static int forScancode(int sc, boolean shift) {
        if (sc >= SC_A && sc <= SC_Z) {
            int lower = 'a' + (sc - SC_A);
            return shift ? lower - 32 : lower;
        }
        if (sc >= SC_1 && sc <= SC_9) {
            if (shift) {
                return "!@#$%^&*(".charAt(sc - SC_1);
            }
            return '1' + (sc - SC_1);
        }
        if (sc == SC_0) {
            return shift ? ')' : '0';
        }
        return switch (sc) {
            case SC_SPACE -> 0x20;
            case SC_RETURN, SC_KP_ENTER -> 0xFF0D;
            case SC_TAB -> 0xFF09;
            case SC_BACKSPACE -> 0xFF08;
            case SC_ESCAPE -> 0xFF1B;
            case SC_DELETE -> 0xFFFF;
            case SC_INSERT -> 0xFF63;
            case SC_HOME -> 0xFF50;
            case SC_END -> 0xFF57;
            case SC_PAGEUP -> 0xFF55;
            case SC_PAGEDOWN -> 0xFF56;
            case SC_UP -> 0xFF52;
            case SC_DOWN -> 0xFF54;
            case SC_LEFT -> 0xFF51;
            case SC_RIGHT -> 0xFF53;
            case SC_CAPSLOCK -> 0xFFE5;
            case SC_LCTRL -> 0xFFE3;
            case SC_RCTRL -> 0xFFE4;
            case SC_LSHIFT -> 0xFFE1;
            case SC_RSHIFT -> 0xFFE2;
            case SC_LALT -> 0xFFE9;
            case SC_RALT -> 0xFFEA;
            case SC_LGUI -> 0xFFEB;
            case SC_RGUI -> 0xFFEC;
            case SC_MINUS -> shift ? '_' : '-';
            case SC_EQUALS -> shift ? '+' : '=';
            case SC_LEFTBRACKET -> shift ? '{' : '[';
            case SC_RIGHTBRACKET -> shift ? '}' : ']';
            case SC_BACKSLASH -> shift ? '|' : '\\';
            case SC_SEMICOLON -> shift ? ':' : ';';
            case SC_APOSTROPHE -> shift ? '"' : '\'';
            case SC_GRAVE -> shift ? '~' : '`';
            case SC_COMMA -> shift ? '<' : ',';
            case SC_PERIOD -> shift ? '>' : '.';
            case SC_SLASH -> shift ? '?' : '/';
            default -> {
                if (sc >= SC_F1 && sc <= SC_F12) {
                    yield 0xFFBE + (sc - SC_F1);
                }
                yield -1;
            }
        };
    }

    public static boolean isShift(int sc) {
        return sc == SC_LSHIFT || sc == SC_RSHIFT;
    }

    public static boolean isTab(int sc) {
        return sc == SC_TAB;
    }
}
