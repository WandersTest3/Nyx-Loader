package dev.nyx.loader.webp;

import java.io.IOException;
import java.util.Arrays;

final class Vp8L {

    private static final int COLOR_CACHE_MULTIPLIER = 0x1e35a7bd;
    private static final int[] DISTANCE_MAP = {
        0x18, 0x07, 0x17, 0x19, 0x28, 0x06, 0x27, 0x29, 0x16, 0x1a,
        0x26, 0x2a, 0x38, 0x05, 0x37, 0x39, 0x15, 0x1b, 0x36, 0x3a,
        0x25, 0x2b, 0x48, 0x04, 0x47, 0x49, 0x14, 0x1c, 0x35, 0x3b,
        0x46, 0x4a, 0x24, 0x2c, 0x58, 0x45, 0x4b, 0x34, 0x3c, 0x03,
        0x57, 0x59, 0x13, 0x1d, 0x56, 0x5a, 0x23, 0x2d, 0x44, 0x4c,
        0x55, 0x5b, 0x33, 0x3d, 0x68, 0x02, 0x67, 0x69, 0x12, 0x1e,
        0x66, 0x6a, 0x22, 0x2e, 0x54, 0x5c, 0x43, 0x4d, 0x65, 0x6b,
        0x32, 0x3e, 0x78, 0x01, 0x77, 0x79, 0x53, 0x5d, 0x11, 0x1f,
        0x64, 0x6c, 0x42, 0x4e, 0x76, 0x7a, 0x21, 0x2f, 0x75, 0x7b,
        0x31, 0x3f, 0x63, 0x6d, 0x52, 0x5e, 0x00, 0x74, 0x7c, 0x41,
        0x4f, 0x10, 0x20, 0x62, 0x6e, 0x30, 0x73, 0x7d, 0x51, 0x5f,
        0x40, 0x72, 0x7e, 0x61, 0x6f, 0x50, 0x71, 0x7f, 0x60, 0x70,
    };
    private static final int[] CODE_LENGTH_CODE_ORDER = {17, 18, 0, 1, 2, 3, 4, 5, 16, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15};
    private static final int[] REPEAT_BITS = {2, 3, 7};
    private static final int[] REPEAT_OFFSETS = {3, 3, 11};
    private static final int[] ALPHABET_SIZES = {256 + 24, 256, 256, 256, 40};
    private static final int LEAF = -1;

    private static final class HTree {

        int[] children;
        int[] symbols;
        int size;

        void init(int nSymbols) {
            int capacity = Math.max(1, 2 * nSymbols - 1);
            children = new int[capacity];
            symbols = new int[capacity];
            size = 1;
        }

        void insert(int symbol, int code, int codeLength) throws IOException {
            if (symbol > 0xffff || codeLength > 0xfe) {
                throw new IOException("vp8l: invalid Huffman tree");
            }
            int n = 0;
            while (codeLength > 0) {
                codeLength--;
                if (children[n] == LEAF) {
                    throw new IOException("vp8l: invalid Huffman tree");
                }
                if (children[n] == 0) {
                    if (size + 2 > children.length) {
                        throw new IOException("vp8l: invalid Huffman tree");
                    }
                    children[n] = size;
                    size += 2;
                }
                n = children[n] + ((code >>> codeLength) & 1);
            }
            if (children[n] == 0) {
                children[n] = LEAF;
            } else if (children[n] != LEAF) {
                throw new IOException("vp8l: invalid Huffman tree");
            }
            symbols[n] = symbol;
        }

        void build(int[] codeLengths) throws IOException {
            int nSymbols = 0;
            int lastSymbol = 0;
            for (int symbol = 0; symbol < codeLengths.length; symbol++) {
                if (codeLengths[symbol] != 0) {
                    nSymbols++;
                    lastSymbol = symbol;
                }
            }
            if (nSymbols == 0) {
                throw new IOException("vp8l: invalid Huffman tree");
            }
            init(nSymbols);
            if (nSymbols == 1) {
                insert(lastSymbol, 0, 0);
                return;
            }
            int maxLength = 0;
            for (int length : codeLengths) {
                maxLength = Math.max(maxLength, length);
            }
            if (maxLength > 15) {
                throw new IOException("vp8l: invalid Huffman tree");
            }
            int[] histogram = new int[16];
            for (int length : codeLengths) {
                histogram[length]++;
            }
            int[] nextCodes = new int[16];
            int current = 0;
            for (int length = 1; length < 16; length++) {
                current = (current + histogram[length - 1]) << 1;
                nextCodes[length] = current;
            }
            for (int symbol = 0; symbol < codeLengths.length; symbol++) {
                int length = codeLengths[symbol];
                if (length > 0) {
                    insert(symbol, nextCodes[length]++, length);
                }
            }
        }

        void buildSimple(int nSymbols, int[] symbols, int alphabetSize) throws IOException {
            init(nSymbols);
            for (int i = 0; i < nSymbols; i++) {
                if (symbols[i] >= alphabetSize) {
                    throw new IOException("vp8l: invalid Huffman tree");
                }
                insert(symbols[i], i, nSymbols - 1);
            }
        }

        int next(Vp8L d) throws IOException {
            int n = 0;
            while (children[n] != LEAF) {
                n = children[n] + d.read(1);
            }
            return symbols[n];
        }
    }

    private static final class Transform {
        int type;
        int oldWidth;
        int bits;
        byte[] pix;
    }

    private final byte[] data;
    private int pos;
    private final int end;
    private long bits;
    private int nBits;

    private Vp8L(byte[] data, int offset, int length) {
        this.data = data;
        this.pos = offset;
        this.end = offset + length;
    }

    private int read(int n) throws IOException {
        while (nBits < n) {
            if (pos >= end) {
                throw new IOException("vp8l: unexpected EOF");
            }
            bits |= (long) (data[pos++] & 0xff) << nBits;
            nBits += 8;
        }
        int value = (int) (bits & ((1L << n) - 1));
        bits >>>= n;
        nBits -= n;
        return value;
    }

    static int[] size(byte[] data, int offset, int length) throws IOException {
        Vp8L d = new Vp8L(data, offset, length);
        return d.header();
    }

    private int[] header() throws IOException {
        if (read(8) != 0x2f) {
            throw new IOException("vp8l: invalid header");
        }
        int width = read(14) + 1;
        int height = read(14) + 1;
        read(1);
        if (read(3) != 0) {
            throw new IOException("vp8l: invalid version");
        }
        return new int[] {width, height};
    }

    static byte[] decode(byte[] data, int offset, int length, int[] sizeOut) throws IOException {
        Vp8L d = new Vp8L(data, offset, length);
        int[] size = d.header();
        sizeOut[0] = size[0];
        sizeOut[1] = size[1];
        return d.decodeImage(size[0], size[1]);
    }

    private byte[] decodeImage(int width, int height) throws IOException {
        Transform[] transforms = new Transform[4];
        boolean[] seen = new boolean[4];
        int count = 0;
        int w = width;
        while (read(1) != 0) {
            Transform t = new Transform();
            w = decodeTransform(t, w, height);
            if (seen[t.type]) {
                throw new IOException("vp8l: repeated transform");
            }
            seen[t.type] = true;
            transforms[count++] = t;
        }
        byte[] pix = decodePix(w, height, 0, true);
        for (int i = count - 1; i >= 0; i--) {
            Transform t = transforms[i];
            switch (t.type) {
                case 0:
                    inversePredictor(t, pix, height);
                    break;
                case 1:
                    inverseCrossColor(t, pix, height);
                    break;
                case 2:
                    inverseSubtractGreen(pix, t.oldWidth, height);
                    break;
                default:
                    pix = inverseColorIndexing(t, pix, height);
                    break;
            }
        }
        return pix;
    }

    private static int nTiles(int size, int bits) {
        return (size + (1 << bits) - 1) >> bits;
    }

    private int decodeTransform(Transform t, int w, int h) throws IOException {
        t.oldWidth = w;
        t.type = read(2);
        switch (t.type) {
            case 0:
            case 1:
                t.bits = read(3) + 2;
                t.pix = decodePix(nTiles(w, t.bits), nTiles(h, t.bits), 0, false);
                return w;
            case 2:
                return w;
            default:
                int nColors = read(8) + 1;
                t.bits = nColors <= 2 ? 3 : nColors <= 4 ? 2 : nColors <= 16 ? 1 : 0;
                int newWidth = nTiles(w, t.bits);
                byte[] pix = decodePix(nColors, 1, 4 * 256, false);
                for (int p = 4; p < 4 * nColors; p += 4) {
                    pix[p] += pix[p - 4];
                    pix[p + 1] += pix[p - 3];
                    pix[p + 2] += pix[p - 2];
                    pix[p + 3] += pix[p - 1];
                }
                t.pix = Arrays.copyOf(pix, 4 * 256);
                return newWidth;
        }
    }

    private void decodeCodeLengths(int[] dst, int[] codeLengthCodeLengths) throws IOException {
        HTree h = new HTree();
        h.build(codeLengthCodeLengths);
        int maxSymbol = dst.length;
        if (read(1) != 0) {
            int n = 2 + 2 * read(3);
            maxSymbol = read(n) + 2;
            if (maxSymbol > dst.length) {
                throw new IOException("vp8l: invalid code lengths");
            }
        }
        int previous = 8;
        int symbol = 0;
        while (symbol < dst.length) {
            if (maxSymbol == 0) {
                break;
            }
            maxSymbol--;
            int codeLength = h.next(this);
            if (codeLength < 16) {
                dst[symbol++] = codeLength;
                if (codeLength != 0) {
                    previous = codeLength;
                }
                continue;
            }
            int repeat = read(REPEAT_BITS[codeLength - 16]) + REPEAT_OFFSETS[codeLength - 16];
            if (symbol + repeat > dst.length) {
                throw new IOException("vp8l: invalid code lengths");
            }
            int value = codeLength == 16 ? previous : 0;
            while (repeat-- > 0) {
                dst[symbol++] = value;
            }
        }
    }

    private void decodeHuffmanTree(HTree h, int alphabetSize) throws IOException {
        if (read(1) != 0) {
            int nSymbols = read(1) + 1;
            int firstBits = 7 * read(1) + 1;
            int[] symbols = new int[2];
            symbols[0] = read(firstBits);
            if (nSymbols == 2) {
                symbols[1] = read(8);
            }
            if (h != null) {
                h.buildSimple(nSymbols, symbols, alphabetSize);
            }
            return;
        }
        int nCodes = read(4) + 4;
        if (nCodes > CODE_LENGTH_CODE_ORDER.length) {
            throw new IOException("vp8l: invalid Huffman tree");
        }
        int[] codeLengthCodeLengths = new int[CODE_LENGTH_CODE_ORDER.length];
        for (int i = 0; i < nCodes; i++) {
            codeLengthCodeLengths[CODE_LENGTH_CODE_ORDER[i]] = read(3);
        }
        int[] codeLengths = new int[alphabetSize];
        decodeCodeLengths(codeLengths, codeLengthCodeLengths);
        if (h != null) {
            h.build(codeLengths);
        }
    }

    private byte[] decodePix(int w, int h, int minCap, boolean topLevel) throws IOException {
        int ccBits = 0;
        int ccShift = 0;
        int[] ccEntries = null;
        if (read(1) != 0) {
            ccBits = read(4);
            if (ccBits < 1 || ccBits > 11) {
                throw new IOException("vp8l: invalid color cache parameters");
            }
            ccShift = 32 - ccBits;
            ccEntries = new int[1 << ccBits];
        }
        int hBits = 0;
        byte[] hPix = null;
        int maxGroup = 0;
        int nGroups = 1;
        int[] mapping = null;
        if (topLevel && read(1) != 0) {
            hBits = read(3) + 2;
            int tileW = nTiles(w, hBits);
            int tileH = nTiles(h, hBits);
            int numTiles = tileW * tileH;
            hPix = decodePix(tileW, tileH, 0, false);
            for (int p = 0; p < 4 * numTiles; p += 4) {
                maxGroup = Math.max(maxGroup, (hPix[p] & 0xff) << 8 | (hPix[p + 1] & 0xff));
            }
            if (maxGroup >= 2600) {
                throw new IOException("vp8l: too many Huffman trees");
            }
            if (maxGroup >= 1000 || maxGroup >= numTiles) {
                mapping = new int[maxGroup + 1];
                Arrays.fill(mapping, -1);
                nGroups = 0;
                for (int p = 0; p < 4 * numTiles; p += 4) {
                    int i = (hPix[p] & 0xff) << 8 | (hPix[p + 1] & 0xff);
                    if (mapping[i] == -1) {
                        mapping[i] = nGroups++;
                    }
                    hPix[p] = (byte) (mapping[i] >> 8);
                    hPix[p + 1] = (byte) mapping[i];
                }
            } else {
                nGroups = maxGroup + 1;
            }
        }
        HTree[][] groups = new HTree[nGroups][5];
        for (int i = 0; i <= maxGroup; i++) {
            HTree[] group = null;
            if (mapping == null) {
                group = groups[i];
            } else if (mapping[i] != -1) {
                group = groups[mapping[i]];
            }
            for (int j = 0; j < 5; j++) {
                int alphabetSize = ALPHABET_SIZES[j];
                if (j == 0 && ccBits > 0) {
                    alphabetSize += 1 << ccBits;
                }
                HTree tree = null;
                if (group != null) {
                    tree = new HTree();
                    group[j] = tree;
                }
                decodeHuffmanTree(tree, alphabetSize);
            }
        }
        int hMask = 0;
        int tilesPerRow = 0;
        if (hBits != 0) {
            hMask = (1 << hBits) - 1;
            tilesPerRow = nTiles(w, hBits);
        }
        int total = 4 * w * h;
        byte[] pix = new byte[Math.max(total, minCap)];
        int p = 0;
        int cachedP = 0;
        int x = 0;
        int y = 0;
        HTree[] hg = groups[0];
        boolean lookup = hMask != 0;
        while (p < total) {
            if (lookup) {
                int i = 4 * (tilesPerRow * (y >> hBits) + (x >> hBits));
                hg = groups[(hPix[i] & 0xff) << 8 | (hPix[i + 1] & 0xff)];
            }
            int green = hg[0].next(this);
            if (green < 256) {
                int red = hg[1].next(this);
                int blue = hg[2].next(this);
                int alpha = hg[3].next(this);
                pix[p] = (byte) red;
                pix[p + 1] = (byte) green;
                pix[p + 2] = (byte) blue;
                pix[p + 3] = (byte) alpha;
                p += 4;
                x++;
                if (x == w) {
                    x = 0;
                    y++;
                }
                lookup = hMask != 0 && (x & hMask) == 0;
            } else if (green < 256 + 24) {
                int length = lz77Param(green - 256);
                int distSymbol = hg[4].next(this);
                int distCode = lz77Param(distSymbol);
                int dist = distanceMap(w, distCode);
                int pEnd = p + 4 * length;
                int q = p - 4 * dist;
                int qEnd = pEnd - 4 * dist;
                if (p < 0 || total < pEnd || q < 0 || total < qEnd) {
                    throw new IOException("vp8l: invalid LZ77 parameters");
                }
                while (p < pEnd) {
                    pix[p++] = pix[q++];
                }
                x += length;
                while (x >= w) {
                    x -= w;
                    y++;
                }
                lookup = hMask != 0;
            } else {
                if (ccEntries == null) {
                    throw new IOException("vp8l: invalid color cache index");
                }
                for (; cachedP < p; cachedP += 4) {
                    int argb = (pix[cachedP] & 0xff) << 16 | (pix[cachedP + 1] & 0xff) << 8
                            | (pix[cachedP + 2] & 0xff) | (pix[cachedP + 3] & 0xff) << 24;
                    ccEntries[(argb * COLOR_CACHE_MULTIPLIER) >>> ccShift] = argb;
                }
                int index = green - 256 - 24;
                if (index >= ccEntries.length) {
                    throw new IOException("vp8l: invalid color cache index");
                }
                int argb = ccEntries[index];
                pix[p] = (byte) (argb >> 16);
                pix[p + 1] = (byte) (argb >> 8);
                pix[p + 2] = (byte) argb;
                pix[p + 3] = (byte) (argb >>> 24);
                p += 4;
                x++;
                if (x == w) {
                    x = 0;
                    y++;
                }
                lookup = hMask != 0 && (x & hMask) == 0;
            }
        }
        return pix;
    }

    private int lz77Param(int symbol) throws IOException {
        if (symbol < 4) {
            return symbol + 1;
        }
        int extraBits = (symbol - 2) >> 1;
        int offset = (2 + (symbol & 1)) << extraBits;
        return offset + read(extraBits) + 1;
    }

    private static int distanceMap(int w, int code) {
        if (code > DISTANCE_MAP.length) {
            return code - DISTANCE_MAP.length;
        }
        int distCode = DISTANCE_MAP[code - 1];
        int yOffset = distCode >> 4;
        int xOffset = 8 - (distCode & 0xf);
        int d = yOffset * w + xOffset;
        return d >= 1 ? d : 1;
    }

    private static int u(byte value) {
        return value & 0xff;
    }

    private static byte avg2(int a, int b) {
        return (byte) ((a + b) / 2);
    }

    private static byte clampFull(int a, int b, int c) {
        int x = a + b - c;
        return (byte) (x < 0 ? 0 : x > 255 ? 255 : x);
    }

    private static byte clampHalf(int a, int b) {
        int x = a + (a - b) / 2;
        return (byte) (x < 0 ? 0 : x > 255 ? 255 : x);
    }

    private static void inversePredictor(Transform t, byte[] pix, int h) {
        if (t.oldWidth == 0 || h == 0) {
            return;
        }
        pix[3] += (byte) 0xff;
        int p = 4;
        int mask = (1 << t.bits) - 1;
        for (int x = 1; x < t.oldWidth; x++) {
            for (int c = 0; c < 4; c++) {
                pix[p + c] += pix[p + c - 4];
            }
            p += 4;
        }
        int top = 0;
        int tilesPerRow = nTiles(t.oldWidth, t.bits);
        for (int y = 1; y < h; y++) {
            for (int c = 0; c < 4; c++) {
                pix[p + c] += pix[top + c];
            }
            p += 4;
            top += 4;
            int q = 4 * (y >> t.bits) * tilesPerRow;
            int mode = t.pix[q + 1] & 0x0f;
            q += 4;
            for (int x = 1; x < t.oldWidth; x++) {
                if ((x & mask) == 0) {
                    mode = t.pix[q + 1] & 0x0f;
                    q += 4;
                }
                predict(mode, pix, p, top);
                p += 4;
                top += 4;
            }
        }
    }

    private static void predict(int mode, byte[] pix, int p, int top) {
        switch (mode) {
            case 0:
                pix[p + 3] += (byte) 0xff;
                return;
            case 11: {
                int l = 0;
                int t = 0;
                for (int c = 0; c < 4; c++) {
                    int tl = u(pix[top - 4 + c]);
                    l += Math.abs(tl - u(pix[top + c]));
                    t += Math.abs(tl - u(pix[p - 4 + c]));
                }
                for (int c = 0; c < 4; c++) {
                    pix[p + c] += l < t ? pix[p - 4 + c] : pix[top + c];
                }
                return;
            }
            default:
                break;
        }
        for (int c = 0; c < 4; c++) {
            int left = u(pix[p - 4 + c]);
            int above = u(pix[top + c]);
            int aboveRight = u(pix[top + 4 + c]);
            int aboveLeft = u(pix[top - 4 + c]);
            byte value;
            switch (mode) {
                case 1:
                    value = (byte) left;
                    break;
                case 2:
                    value = (byte) above;
                    break;
                case 3:
                    value = (byte) aboveRight;
                    break;
                case 4:
                    value = (byte) aboveLeft;
                    break;
                case 5:
                    value = avg2(u(avg2(left, aboveRight)), above);
                    break;
                case 6:
                    value = avg2(left, aboveLeft);
                    break;
                case 7:
                    value = avg2(left, above);
                    break;
                case 8:
                    value = avg2(aboveLeft, above);
                    break;
                case 9:
                    value = avg2(above, aboveRight);
                    break;
                case 10:
                    value = avg2(u(avg2(left, aboveLeft)), u(avg2(above, aboveRight)));
                    break;
                case 12:
                    value = clampFull(left, above, aboveLeft);
                    break;
                case 13:
                    value = clampHalf(u(avg2(left, above)), aboveLeft);
                    break;
                default:
                    value = 0;
                    break;
            }
            pix[p + c] += value;
        }
    }

    private static void inverseCrossColor(Transform t, byte[] pix, int h) {
        int greenToRed = 0;
        int greenToBlue = 0;
        int redToBlue = 0;
        int p = 0;
        int mask = (1 << t.bits) - 1;
        int tilesPerRow = nTiles(t.oldWidth, t.bits);
        for (int y = 0; y < h; y++) {
            int q = 4 * (y >> t.bits) * tilesPerRow;
            for (int x = 0; x < t.oldWidth; x++) {
                if ((x & mask) == 0) {
                    redToBlue = t.pix[q];
                    greenToBlue = t.pix[q + 1];
                    greenToRed = t.pix[q + 2];
                    q += 4;
                }
                byte red = pix[p];
                byte green = pix[p + 1];
                byte blue = pix[p + 2];
                red += (byte) ((greenToRed * green) >>> 5);
                blue += (byte) ((greenToBlue * green) >>> 5);
                blue += (byte) ((redToBlue * red) >>> 5);
                pix[p] = red;
                pix[p + 2] = blue;
                p += 4;
            }
        }
    }

    private static void inverseSubtractGreen(byte[] pix, int w, int h) {
        int total = 4 * w * h;
        for (int p = 0; p < total; p += 4) {
            byte green = pix[p + 1];
            pix[p] += green;
            pix[p + 2] += green;
        }
    }

    private static byte[] inverseColorIndexing(Transform t, byte[] pix, int h) {
        if (t.bits == 0) {
            int total = 4 * t.oldWidth * h;
            for (int p = 0; p < total; p += 4) {
                int i = 4 * u(pix[p + 1]);
                pix[p] = t.pix[i];
                pix[p + 1] = t.pix[i + 1];
                pix[p + 2] = t.pix[i + 2];
                pix[p + 3] = t.pix[i + 3];
            }
            return pix;
        }
        int vMask;
        int xMask;
        switch (t.bits) {
            case 1:
                vMask = 0x0f;
                xMask = 0x01;
                break;
            case 2:
                vMask = 0x03;
                xMask = 0x03;
                break;
            default:
                vMask = 0x01;
                xMask = 0x07;
                break;
        }
        int bitsPerPixel = 8 >> t.bits;
        int d = 0;
        int p = 0;
        int v = 0;
        byte[] dst = new byte[4 * t.oldWidth * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < t.oldWidth; x++) {
                if ((x & xMask) == 0) {
                    v = u(pix[p + 1]);
                    p += 4;
                }
                int i = 4 * (v & vMask);
                dst[d] = t.pix[i];
                dst[d + 1] = t.pix[i + 1];
                dst[d + 2] = t.pix[i + 2];
                dst[d + 3] = t.pix[i + 3];
                d += 4;
                v >>= bitsPerPixel;
            }
        }
        return dst;
    }
}
