package dev.mcterm.rfb;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Minimal RFB (VNC) client: raw encoding only, background decode thread,
 * keyboard/mouse passthrough. Works against VMware's built-in VNC server and TightVNC.
 */
public final class RfbClient implements AutoCloseable {

    public interface Listener {
        /** Called on the RFB thread whenever a framebuffer update has been applied. */
        void onFrame();
    }

    private static final byte[] FIXED_KEY = {23, 82, 107, 6, 35, 78, 88, 7};

    private final String host;
    private final int port;
    private final char[] password;

    private Socket socket;
    private DataInputStream in;
    private DataOutputStream out;

    private volatile boolean running;
    private Thread reader;

    private int width;
    private int height;
    private int[] pixels = new int[0];
    private final Object pixelLock = new Object();

    private int bpp = 32;
    private boolean bigEndian;
    private int rmax = 255, gmax = 255, bmax = 255;
    private int rsh = 16, gsh = 8, bsh = 0;

    private Listener listener;
    private volatile long frameCount;

    public RfbClient(String host, int port, String password) {
        this.host = host;
        this.port = port;
        this.password = password == null ? new char[0] : password.toCharArray();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    /** Connects, performs the handshake and blocks until the first full frame arrived. */
    public void connect(long timeoutMs) throws Exception {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 5000);
        socket.setTcpNoDelay(true);
        in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 1 << 20));
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 1 << 16));
        handshake();
        readFramebufferUpdate(false);
        running = true;
        reader = new Thread(this::readLoop, "mccomputer-rfb");
        reader.setDaemon(true);
        reader.start();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public long frameCount() {
        return frameCount;
    }

    /** Returns a snapshot of the current framebuffer (ARGB). */
    public int[] snapshot() {
        synchronized (pixelLock) {
            return pixels.clone();
        }
    }

    /**
     * Copies the current framebuffer (ARGB) into {@code dst} without allocating.
     *
     * @return {@code true} when a full frame was copied; {@code false} when {@code dst} is
     *         null/too small or no frame has arrived yet.
     */
    public boolean copyInto(int[] dst) {
        if (dst == null) {
            return false;
        }
        synchronized (pixelLock) {
            if (pixels.length == 0 || dst.length < pixels.length) {
                return false;
            }
            System.arraycopy(pixels, 0, dst, 0, pixels.length);
            return true;
        }
    }

    public void key(int keysym, boolean down) {
        try {
            synchronized (this) {
                out.writeByte(4);
                out.writeBoolean(down);
                out.writeShort(0);
                out.writeInt(keysym);
                out.flush();
            }
        } catch (IOException e) {
            // connection gone; the read loop will notice
        }
    }

    public void pointer(int buttonMask, int x, int y) {
        try {
            synchronized (this) {
                out.writeByte(5);
                out.writeByte(buttonMask);
                out.writeShort(x);
                out.writeShort(y);
                out.flush();
            }
        } catch (IOException e) {
            // ignored
        }
    }

    @Override
    public void close() {
        running = false;
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
    }

    private void readLoop() {
        while (running) {
            try {
                readFramebufferUpdate(true);
                frameCount++;
                Listener l = listener;
                if (l != null) l.onFrame();
            } catch (Exception e) {
                if (running) {
                    running = false;
                }
                return;
            }
        }
    }

    private void handshake() throws Exception {
        readLine();
        writeAscii("RFB 003.008\n");

        int count = in.readUnsignedByte();
        if (count == 0) {
            int len = in.readInt();
            byte[] reason = new byte[len];
            in.readFully(reason);
            throw new IOException("server rejected: " + new String(reason, "UTF-8"));
        }
        int[] types = new int[count];
        for (int i = 0; i < count; i++) types[i] = in.readUnsignedByte();

        int chosen = -1;
        for (int t : types) if (t == 1) { chosen = 1; break; }
        if (chosen == -1) for (int t : types) if (t == 2) { chosen = 2; break; }
        if (chosen == -1) throw new IOException("no supported security type: " + java.util.Arrays.toString(types));

        out.writeByte(chosen);
        out.flush();

        if (chosen == 2) {
            byte[] challenge = new byte[16];
            in.readFully(challenge);
            byte[] pw = new byte[8];
            for (int i = 0; i < password.length && i < 8; i++) pw[i] = (byte) password[i];
            byte[] obf = des(FIXED_KEY, pw);
            byte[] resp = new byte[16];
            byte[] a = des(obf, java.util.Arrays.copyOfRange(challenge, 0, 8));
            byte[] b = des(obf, java.util.Arrays.copyOfRange(challenge, 8, 16));
            System.arraycopy(a, 0, resp, 0, 8);
            System.arraycopy(b, 0, resp, 8, 8);
            out.write(resp);
            out.flush();
        }

        int result = in.readInt();
        if (result != 0) throw new IOException("authentication failed: " + result);

        out.writeByte(1); // ClientInit, shared
        out.flush();

        width = in.readUnsignedShort();
        height = in.readUnsignedShort();
        bpp = in.readUnsignedByte();
        int depth = in.readUnsignedByte();
        bigEndian = in.readUnsignedByte() != 0;
        int trueColour = in.readUnsignedByte();
        rmax = in.readUnsignedShort();
        gmax = in.readUnsignedShort();
        bmax = in.readUnsignedShort();
        rsh = in.readUnsignedByte();
        gsh = in.readUnsignedByte();
        bsh = in.readUnsignedByte();
        in.readFully(new byte[3]);
        int nameLen = in.readInt();
        byte[] name = new byte[nameLen];
        in.readFully(name);

        synchronized (pixelLock) {
            pixels = new int[width * height];
        }

        // keep the server's own pixel format (VMware ignores SetPixelFormat anyway)
        synchronized (this) {
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(bpp);
            out.writeByte(depth);
            out.writeByte(bigEndian ? 1 : 0);
            out.writeByte(trueColour);
            writeShort(rmax);
            writeShort(gmax);
            writeShort(bmax);
            out.writeByte(rsh);
            out.writeByte(gsh);
            out.writeByte(bsh);
            out.write(new byte[3]);
            // encodings: raw only
            out.writeByte(2);
            out.writeByte(0);
            writeShort(1);
            out.writeInt(0);
            out.flush();
        }
    }

    private void readFramebufferUpdate(boolean incremental) throws Exception {
        synchronized (this) {
            out.writeByte(3);
            out.writeByte(incremental ? 1 : 0);
            writeShort(0);
            writeShort(0);
            writeShort(width);
            writeShort(height);
            out.flush();
        }

        while (true) {
            int type = in.readUnsignedByte();
            switch (type) {
                case 0 -> {
                    in.readUnsignedByte();
                    int rects = in.readUnsignedShort();
                    int[] buf;
                    synchronized (pixelLock) {
                        buf = pixels;
                    }
                    for (int i = 0; i < rects; i++) {
                        int x = in.readUnsignedShort();
                        int y = in.readUnsignedShort();
                        int rw = in.readUnsignedShort();
                        int rh = in.readUnsignedShort();
                        int enc = in.readInt();
                        if (enc != 0) throw new IOException("unsupported encoding " + enc);
                        int bytesPerPixel = Math.max(1, bpp / 8);
                        int stride = rw * bytesPerPixel;
                        byte[] row = new byte[stride];
                        for (int ry = 0; ry < rh; ry++) {
                            in.readFully(row);
                            int dst = (y + ry) * width + x;
                            for (int cx = 0; cx < rw && x + cx < width; cx++) {
                                int value = readPixel(row, cx * bytesPerPixel);
                                int r = (int) (((long) ((value >> rsh) & rmax)) * 255L / rmax);
                                int g = (int) (((long) ((value >> gsh) & gmax)) * 255L / gmax);
                                int b = (int) (((long) ((value >> bsh) & bmax)) * 255L / bmax);
                                buf[dst + cx] = 0xFF000000 | (r << 16) | (g << 8) | b;
                            }
                        }
                    }
                    return;
                }
                case 1 -> {
                    in.readUnsignedByte();
                    in.readUnsignedShort();
                    int entries = in.readUnsignedShort();
                    in.readFully(new byte[entries * 6]);
                }
                case 2 -> {
                    // bell
                }
                case 3 -> {
                    in.readFully(new byte[3]);
                    int len = in.readInt();
                    in.readFully(new byte[len]);
                }
                default -> throw new IOException("unknown server message type " + type);
            }
        }
    }

    private int readPixel(byte[] row, int off) {
        if (bpp == 32) {
            if (bigEndian) {
                return ((row[off] & 0xFF) << 24) | ((row[off + 1] & 0xFF) << 16) | ((row[off + 2] & 0xFF) << 8) | (row[off + 3] & 0xFF);
            }
            return ((row[off + 3] & 0xFF) << 24) | ((row[off + 2] & 0xFF) << 16) | ((row[off + 1] & 0xFF) << 8) | (row[off] & 0xFF);
        } else if (bpp == 16) {
            int lo = row[off] & 0xFF;
            int hi = row[off + 1] & 0xFF;
            return bigEndian ? ((lo << 8) | hi) : ((hi << 8) | lo);
        }
        return row[off] & 0xFF;
    }

    private static byte[] des(byte[] key, byte[] data) throws Exception {
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("DES/ECB/NoPadding");
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, new javax.crypto.spec.SecretKeySpec(key, "DES"));
        return c.doFinal(data, 0, 8);
    }

    private String readLine() throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.readUnsignedByte()) != '\n') sb.append((char) c);
        return sb.toString();
    }

    private void writeAscii(String s) throws IOException {
        out.writeBytes(s);
        out.flush();
    }

    private void writeShort(int v) throws IOException {
        out.writeByte((v >> 8) & 0xFF);
        out.writeByte(v & 0xFF);
    }
}
