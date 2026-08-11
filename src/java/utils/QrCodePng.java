package utils;

import constants.ParkingConstants;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Self-contained Version 5 QR Code PNG generator.
 * Encodes text strings into QR matrices and renders them into PNG image byte arrays.
 */
public final class QrCodePng {
    /* ── Constants & Lookup Tables ───────────────────────────────────────────── */

    private static final int VERSION        = ParkingConstants.QR_VERSION;
    private static final int SIZE           = ParkingConstants.QR_SIZE;
    private static final int DATA_CODEWORDS = ParkingConstants.QR_DATA_CODEWORDS;
    private static final int EC_CODEWORDS   = ParkingConstants.QR_EC_CODEWORDS;
    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        // Initializes Galois Field GF(256) exponential and logarithm lookup tables for Reed-Solomon math
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= 0x11D;
        }
        for (int i = 255; i < GF_EXP.length; i++) GF_EXP[i] = GF_EXP[i - 255];
    }

    /* ── Constructors ────────────────────────────────────────────────────────── */

    private QrCodePng() { }

    /* ── Public Image Generation ────────────────────────────────────────────── */

    /**
     * Generates a PNG byte array representing the QR code for the specified text.
     *
     * @param text   string content to encode in the QR code
     * @param scale  pixel scale multiplier per QR module
     * @param border Quiet Zone border width in module units
     * @return byte array containing rendered PNG image data
     * @throws Exception if QR encoding or PNG image writing fails
     */
    public static byte[] generate(String text, int scale, int border) throws Exception {
        if (text == null) throw new IllegalArgumentException("QR text is required");
        boolean[][] matrix = makeMatrix(text);
        int safeScale = Math.max(1, scale);
        int safeBorder = Math.max(0, border);
        int pixels = (SIZE + safeBorder * 2) * safeScale;
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, pixels, pixels);
            graphics.setColor(new Color(17, 24, 39));
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (matrix[y][x]) {
                        graphics.fillRect((x + safeBorder) * safeScale,
                                (y + safeBorder) * safeScale, safeScale, safeScale);
                    }
                }
            }
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output)) {
            throw new IllegalStateException("PNG writer is unavailable");
        }
        return output.toByteArray();
    }

    /* ── Matrix & Functional Pattern Construction ────────────────────────────── */

    private static boolean[][] makeMatrix(String text) {
        final boolean[][] modules = new boolean[SIZE][SIZE];
        final boolean[][] reserved = new boolean[SIZE][SIZE];

        drawFinder(modules, reserved, 3, 3);
        drawFinder(modules, reserved, SIZE - 4, 3);
        drawFinder(modules, reserved, 3, SIZE - 4);
        drawTiming(modules, reserved);
        drawAlignment(modules, reserved, 30, 30);
        setFunction(modules, reserved, 8, SIZE - 8, true);
        drawFormatBits(modules, reserved, getFormatBits(1, 0));

        int[] data = encodeData(text);
        int[] ec = reedSolomon(data, EC_CODEWORDS);
        int[] codewords = Arrays.copyOf(data, data.length + ec.length);
        System.arraycopy(ec, 0, codewords, data.length, ec.length);
        drawCodewords(modules, reserved, codewords);
        return modules;
    }

    private static void drawFinder(boolean[][] modules, boolean[][] reserved, int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dy));
                setFunction(modules, reserved, cx + dx, cy + dy,
                        distance != 2 && distance != 4);
            }
        }
    }

    private static void drawTiming(boolean[][] modules, boolean[][] reserved) {
        for (int i = 8; i < SIZE - 8; i++) {
            boolean dark = i % 2 == 0;
            setFunction(modules, reserved, 6, i, dark);
            setFunction(modules, reserved, i, 6, dark);
        }
    }

    private static void drawAlignment(boolean[][] modules, boolean[][] reserved, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dy));
                setFunction(modules, reserved, cx + dx, cy + dy,
                        distance == 2 || distance == 0);
            }
        }
    }

    private static void setFunction(boolean[][] modules, boolean[][] reserved,
            int x, int y, boolean dark) {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
        modules[y][x] = dark;
        reserved[y][x] = true;
    }

    private static int getFormatBits(int errorCorrectionLevel, int mask) {
        int data = (errorCorrectionLevel << 3) | mask;
        int bits = data << 10;
        int generator = 0x537;
        for (int i = 14; i >= 10; i--) {
            if (((bits >>> i) & 1) != 0) bits ^= generator << (i - 10);
        }
        return (((data << 10) | bits) ^ 0x5412) & 0x7FFF;
    }

    private static void drawFormatBits(boolean[][] modules, boolean[][] reserved, int bits) {
        for (int i = 0; i <= 5; i++) setFunction(modules, reserved, 8, i, getBit(bits, 14 - i));
        setFunction(modules, reserved, 8, 7, getBit(bits, 8));
        setFunction(modules, reserved, 8, 8, getBit(bits, 7));
        setFunction(modules, reserved, 7, 8, getBit(bits, 6));
        for (int i = 0; i <= 5; i++) setFunction(modules, reserved, 5 - i, 8, getBit(bits, 5 - i));
        for (int i = 0; i < 8; i++) setFunction(modules, reserved, SIZE - 1 - i, 8, getBit(bits, i));
        for (int i = 8; i < 15; i++) setFunction(modules, reserved, 8, SIZE - 15 + i, getBit(bits, i));
    }

    private static boolean getBit(int value, int index) {
        return ((value >>> index) & 1) != 0;
    }

    /* ── Data Encoding & Reed-Solomon Error Correction ────────────────────────── */

    private static int[] encodeData(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 106) throw new IllegalArgumentException("QR text is too long");
        List<Integer> bits = new ArrayList<Integer>();
        appendBits(bits, 0x4, 4);
        appendBits(bits, bytes.length, 8);
        for (byte value : bytes) appendBits(bits, value & 0xFF, 8);
        appendBits(bits, 0, Math.min(4, DATA_CODEWORDS * 8 - bits.size()));
        while (bits.size() % 8 != 0) bits.add(0);

        List<Integer> codewords = new ArrayList<Integer>();
        for (int i = 0; i < bits.size(); i += 8) {
            int value = 0;
            for (int j = 0; j < 8; j++) value = (value << 1) | bits.get(i + j);
            codewords.add(value);
        }
        for (int pad = 0; codewords.size() < DATA_CODEWORDS; pad++) {
            codewords.add(pad % 2 == 0 ? 0xEC : 0x11);
        }
        int[] result = new int[codewords.size()];
        for (int i = 0; i < result.length; i++) result[i] = codewords.get(i);
        return result;
    }

    private static void appendBits(List<Integer> bits, int value, int length) {
        for (int i = length - 1; i >= 0; i--) bits.add((value >>> i) & 1);
    }

    private static int multiply(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    private static int[] reedSolomon(int[] data, int degree) {
        int[] generator = new int[] {1};
        for (int i = 0; i < degree; i++) {
            int[] next = new int[generator.length + 1];
            for (int j = 0; j < generator.length; j++) {
                next[j] ^= generator[j];
                next[j + 1] ^= multiply(generator[j], GF_EXP[i]);
            }
            generator = next;
        }

        int[] result = new int[degree];
        for (int value : data) {
            int factor = value ^ result[0];
            System.arraycopy(result, 1, result, 0, degree - 1);
            result[degree - 1] = 0;
            for (int i = 0; i < degree; i++) result[i] ^= multiply(generator[i + 1], factor);
        }
        return result;
    }

    private static void drawCodewords(boolean[][] modules, boolean[][] reserved, int[] codewords) {
        int bitIndex = 0;
        boolean upward = true;
        for (int right = SIZE - 1; right >= 1; right -= 2) {
            if (right == 6) right--;
            for (int vertical = 0; vertical < SIZE; vertical++) {
                int y = upward ? SIZE - 1 - vertical : vertical;
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    if (reserved[y][x]) continue;
                    boolean dark = false;
                    if (bitIndex < codewords.length * 8) {
                        dark = ((codewords[bitIndex / 8] >>> (7 - bitIndex % 8)) & 1) != 0;
                        bitIndex++;
                    }
                    if ((x + y) % 2 == 0) dark = !dark;
                    modules[y][x] = dark;
                }
            }
            upward = !upward;
        }
    }
}

