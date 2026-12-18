package dev.nyx.loader.webp;

import java.io.IOException;

final class Vp8 {

    private static final int[] LUT_SHIFT = {
        7, 6, 6, 5, 5, 5, 5, 4, 4, 4, 4, 4, 4, 4, 4,
        3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3,
        2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
        2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
    };

    private static final int[] LUT_RANGE_M1 = {
        127,
        127, 191,
        127, 159, 191, 223,
        127, 143, 159, 175, 191, 207, 223, 239,
        127, 135, 143, 151, 159, 167, 175, 183, 191, 199, 207, 215, 223, 231, 239, 247,
        127, 131, 135, 139, 143, 147, 151, 155, 159, 163, 167, 171, 175, 179, 183, 187,
        191, 195, 199, 203, 207, 211, 215, 219, 223, 227, 231, 235, 239, 243, 247, 251,
        127, 129, 131, 133, 135, 137, 139, 141, 143, 145, 147, 149, 151, 153, 155, 157,
        159, 161, 163, 165, 167, 169, 171, 173, 175, 177, 179, 181, 183, 185, 187, 189,
        191, 193, 195, 197, 199, 201, 203, 205, 207, 209, 211, 213, 215, 217, 219, 221,
        223, 225, 227, 229, 231, 233, 235, 237, 239, 241, 243, 245, 247, 249, 251, 253,
    };

    private static final int[] DEQUANT_DC = {
        4, 5, 6, 7, 8, 9, 10, 10, 11, 12, 13, 14, 15, 16, 17, 17,
        18, 19, 20, 20, 21, 21, 22, 22, 23, 23, 24, 25, 25, 26, 27, 28,
        29, 30, 31, 32, 33, 34, 35, 36, 37, 37, 38, 39, 40, 41, 42, 43,
        44, 45, 46, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58,
        59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74,
        75, 76, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89,
        91, 93, 95, 96, 98, 100, 101, 102, 104, 106, 108, 110, 112, 114, 116, 118,
        122, 124, 126, 128, 130, 132, 134, 136, 138, 140, 143, 145, 148, 151, 154, 157,
    };

    private static final int[] DEQUANT_AC = {
        4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19,
        20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35,
        36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51,
        52, 53, 54, 55, 56, 57, 58, 60, 62, 64, 66, 68, 70, 72, 74, 76,
        78, 80, 82, 84, 86, 88, 90, 92, 94, 96, 98, 100, 102, 104, 106, 108,
        110, 112, 114, 116, 119, 122, 125, 128, 131, 134, 137, 140, 143, 146, 149, 152,
        155, 158, 161, 164, 167, 170, 173, 177, 181, 185, 189, 193, 197, 201, 205, 209,
        213, 217, 221, 225, 229, 234, 239, 245, 249, 254, 259, 264, 269, 274, 279, 284,
    };

    private static final int[] BANDS = {0, 1, 2, 3, 6, 4, 5, 6, 6, 6, 6, 6, 6, 6, 6, 7, 0};
    private static final int[][] CAT3456 = {
        {173, 148, 140, 0},
        {176, 155, 140, 135, 0},
        {180, 157, 141, 134, 130, 0},
        {254, 254, 243, 230, 196, 177, 153, 140, 133, 130, 129, 0},
    };
    private static final int[] ZIGZAG = {0, 1, 4, 8, 5, 2, 3, 6, 9, 12, 13, 10, 7, 11, 14, 15};

    private static final int PLANE_Y1_WITH_Y2 = 0;
    private static final int PLANE_Y2 = 1;
    private static final int PLANE_UV = 2;
    private static final int PLANE_Y1_SANS_Y2 = 3;

    private static final int PRED_DC = 0;
    private static final int PRED_TM = 1;
    private static final int PRED_VE = 2;
    private static final int PRED_HE = 3;
    private static final int PRED_RD = 4;
    private static final int PRED_VR = 5;
    private static final int PRED_LD = 6;
    private static final int PRED_VL = 7;
    private static final int PRED_HD = 8;
    private static final int PRED_HU = 9;
    private static final int PRED_DC_TOP = 10;
    private static final int PRED_DC_LEFT = 11;
    private static final int PRED_DC_TOP_LEFT = 12;

    private static final int B_COEFF_BASE = 256;
    private static final int R_COEFF_BASE = 256 + 64;
    private static final int WHT_COEFF_BASE = 256 + 128;

    private static final int YBR_YX = 8;
    private static final int YBR_YY = 1;
    private static final int YBR_BX = 8;
    private static final int YBR_BY = 18;
    private static final int YBR_RX = 24;
    private static final int YBR_RY = 18;
    private static final int S = 32;

    static final class Partition {

        private byte[] buf;
        private int r;
        private int end;
        private int rangeM1;
        private int bits;
        private int nBits;
        boolean unexpectedEof;

        void init(byte[] buf, int offset, int length) {
            this.buf = buf;
            this.r = offset;
            this.end = offset + length;
            this.rangeM1 = 254;
            this.bits = 0;
            this.nBits = 0;
            this.unexpectedEof = false;
        }

        boolean readBit(int prob) {
            if (nBits < 8) {
                if (r >= end) {
                    unexpectedEof = true;
                    return false;
                }
                int x = buf[r] & 0xff;
                bits |= x << (8 - nBits);
                r++;
                nBits += 8;
            }
            int split = ((rangeM1 * prob) >>> 8) + 1;
            boolean bit = bits >= split << 8;
            if (bit) {
                rangeM1 -= split;
                bits -= split << 8;
            } else {
                rangeM1 = split - 1;
            }
            if (rangeM1 < 127) {
                int shift = LUT_SHIFT[rangeM1];
                rangeM1 = LUT_RANGE_M1[rangeM1];
                bits <<= shift;
                nBits -= shift;
            }
            return bit;
        }

        int readUint(int prob, int n) {
            int u = 0;
            while (n > 0) {
                n--;
                if (readBit(prob)) {
                    u |= 1 << n;
                }
            }
            return u;
        }

        int readInt(int prob, int n) {
            int u = readUint(prob, n);
            return readBit(prob) ? -u : u;
        }

        int readOptionalInt(int prob, int n) {
            if (!readBit(prob)) {
                return 0;
            }
            return readInt(prob, n);
        }
    }

    private static final class FilterParam {
        int level;
        int ilevel;
        int hlevel;
        boolean inner;

        FilterParam copy() {
            FilterParam copy = new FilterParam();
            copy.level = level;
            copy.ilevel = ilevel;
            copy.hlevel = hlevel;
            copy.inner = inner;
            return copy;
        }
    }

    private static final class Mb {
        final int[] pred = new int[4];
        int nzMask;
        int nzY16;

        void clear() {
            pred[0] = pred[1] = pred[2] = pred[3] = 0;
            nzMask = 0;
            nzY16 = 0;
        }
    }

    private final byte[] data;
    private int pos;
    private final int limit;

    int width;
    int height;
    private boolean keyFrame;
    private int firstPartitionLen;
    private int mbw;
    private int mbh;

    private boolean useSegment;
    private boolean updateMap;
    private boolean relativeDelta;
    private final int[] segQuantizer = new int[4];
    private final int[] segFilterStrength = new int[4];
    private final int[] segProb = {255, 255, 255};

    private boolean filterSimple;
    private int filterLevel;
    private int filterSharpness;
    private boolean useLFDelta;
    private final int[] refLFDelta = new int[4];
    private final int[] modeLFDelta = new int[4];

    private final Partition fp = new Partition();
    private final Partition[] op = new Partition[8];
    private int nOP;

    private final int[][] quantY1 = new int[4][2];
    private final int[][] quantY2 = new int[4][2];
    private final int[][] quantUV = new int[4][2];
    private final int[] tokenProb = Vp8Tables.DEFAULT_TOKEN_PROB.clone();
    private boolean useSkipProb;
    private int skipProb;
    private final FilterParam[][] filterParams = new FilterParam[4][2];
    private FilterParam[] perMB;

    private int segment;
    private final Mb leftMB = new Mb();
    private Mb[] upMB;
    private int nzDCMask;
    private int nzACMask;
    private boolean usePredY16;
    private int predY16;
    private int predC8;
    private final int[][] predY4 = new int[4][4];

    private final short[] coeff = new short[256 + 128 + 16];
    private final int[] ybr = new int[26 * S];

    byte[] y;
    byte[] cb;
    byte[] cr;
    int yStride;
    int cStride;

    Vp8(byte[] data, int offset, int length) {
        this.data = data;
        this.pos = offset;
        this.limit = offset + length;
        for (int i = 0; i < op.length; i++) {
            op[i] = new Partition();
        }
        for (int i = 0; i < 4; i++) {
            filterParams[i][0] = new FilterParam();
            filterParams[i][1] = new FilterParam();
        }
    }

    private void need(int n) throws IOException {
        if (n < 0 || limit - pos < n) {
            throw new IOException("vp8: unexpected EOF");
        }
    }

    void decodeFrameHeader() throws IOException {
        need(3);
        int b0 = data[pos] & 0xff;
        int b1 = data[pos + 1] & 0xff;
        int b2 = data[pos + 2] & 0xff;
        pos += 3;
        keyFrame = (b0 & 1) == 0;
        firstPartitionLen = (b0 >>> 5) | (b1 << 3) | (b2 << 11);
        if (!keyFrame) {
            throw new IOException("vp8: not a key frame");
        }
        need(7);
        if ((data[pos] & 0xff) != 0x9d || (data[pos + 1] & 0xff) != 0x01 || (data[pos + 2] & 0xff) != 0x2a) {
            throw new IOException("vp8: invalid format");
        }
        width = (data[pos + 4] & 0x3f) << 8 | (data[pos + 3] & 0xff);
        height = (data[pos + 6] & 0x3f) << 8 | (data[pos + 5] & 0xff);
        pos += 7;
        mbw = (width + 0x0f) >> 4;
        mbh = (height + 0x0f) >> 4;
    }

    private void parseSegmentHeader() {
        useSegment = fp.readBit(128);
        if (!useSegment) {
            updateMap = false;
            return;
        }
        updateMap = fp.readBit(128);
        if (fp.readBit(128)) {
            relativeDelta = !fp.readBit(128);
            for (int i = 0; i < 4; i++) {
                segQuantizer[i] = (byte) fp.readOptionalInt(128, 7);
            }
            for (int i = 0; i < 4; i++) {
                segFilterStrength[i] = (byte) fp.readOptionalInt(128, 6);
            }
        }
        if (!updateMap) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            segProb[i] = fp.readBit(128) ? fp.readUint(128, 8) : 255;
        }
    }

    private void parseFilterHeader() {
        filterSimple = fp.readBit(128);
        filterLevel = (byte) fp.readUint(128, 6);
        filterSharpness = fp.readUint(128, 3);
        useLFDelta = fp.readBit(128);
        if (useLFDelta && fp.readBit(128)) {
            for (int i = 0; i < 4; i++) {
                refLFDelta[i] = (byte) fp.readOptionalInt(128, 6);
            }
            for (int i = 0; i < 4; i++) {
                modeLFDelta[i] = (byte) fp.readOptionalInt(128, 6);
            }
        }
        if (filterLevel == 0) {
            return;
        }
        computeFilterParams();
    }

    private void computeFilterParams() {
        for (int i = 0; i < 4; i++) {
            int baseLevel = filterLevel;
            if (useSegment) {
                baseLevel = segFilterStrength[i];
                if (relativeDelta) {
                    baseLevel = (byte) (baseLevel + filterLevel);
                }
            }
            for (int j = 0; j < 2; j++) {
                FilterParam p = filterParams[i][j];
                p.inner = j != 0;
                int level = baseLevel;
                if (useLFDelta) {
                    level = (byte) (level + refLFDelta[0]);
                    if (j != 0) {
                        level = (byte) (level + modeLFDelta[0]);
                    }
                }
                if (level <= 0) {
                    p.level = 0;
                    continue;
                }
                if (level > 63) {
                    level = 63;
                }
                int ilevel = level;
                if (filterSharpness > 0) {
                    if (filterSharpness > 4) {
                        ilevel >>= 2;
                    } else {
                        ilevel >>= 1;
                    }
                    int x = 9 - filterSharpness;
                    if (ilevel > x) {
                        ilevel = x;
                    }
                }
                if (ilevel < 1) {
                    ilevel = 1;
                }
                p.ilevel = ilevel;
                p.level = 2 * level + ilevel;
                if (level < 15) {
                    p.hlevel = 0;
                } else if (level < 40) {
                    p.hlevel = 1;
                } else {
                    p.hlevel = 2;
                }
            }
        }
    }

    private void parseOtherPartitions() throws IOException {
        int[] partLens = new int[8];
        nOP = 1 << fp.readUint(128, 2);
        int n = 3 * (nOP - 1);
        int remaining = limit - pos;
        partLens[nOP - 1] = remaining - n;
        if (partLens[nOP - 1] < 0) {
            throw new IOException("vp8: unexpected EOF");
        }
        if (n > 0) {
            need(n);
            for (int i = 0; i < nOP - 1; i++) {
                int pl = (data[pos + 3 * i] & 0xff) | (data[pos + 3 * i + 1] & 0xff) << 8
                        | (data[pos + 3 * i + 2] & 0xff) << 16;
                if (pl > partLens[nOP - 1]) {
                    throw new IOException("vp8: unexpected EOF");
                }
                partLens[i] = pl;
                partLens[nOP - 1] -= pl;
            }
            pos += n;
        }
        if (partLens[nOP - 1] >= 1 << 24) {
            throw new IOException("vp8: too much data to decode");
        }
        int offset = pos;
        for (int i = 0; i < nOP; i++) {
            op[i].init(data, offset, partLens[i]);
            offset += partLens[i];
        }
        pos = limit;
    }

    private void parseQuant() {
        int baseQ0 = fp.readUint(128, 7);
        int dqy1DC = fp.readOptionalInt(128, 4);
        int dqy2DC = fp.readOptionalInt(128, 4);
        int dqy2AC = fp.readOptionalInt(128, 4);
        int dquvDC = fp.readOptionalInt(128, 4);
        int dquvAC = fp.readOptionalInt(128, 4);
        for (int i = 0; i < 4; i++) {
            int q = baseQ0;
            if (useSegment) {
                if (relativeDelta) {
                    q += segQuantizer[i];
                } else {
                    q = segQuantizer[i];
                }
            }
            quantY1[i][0] = DEQUANT_DC[clip(q + dqy1DC, 0, 127)];
            quantY1[i][1] = DEQUANT_AC[clip(q, 0, 127)];
            quantY2[i][0] = DEQUANT_DC[clip(q + dqy2DC, 0, 127)] * 2;
            quantY2[i][1] = DEQUANT_AC[clip(q + dqy2AC, 0, 127)] * 155 / 100;
            if (quantY2[i][1] < 8) {
                quantY2[i][1] = 8;
            }
            quantUV[i][0] = DEQUANT_DC[clip(q + dquvDC, 0, 117)];
            quantUV[i][1] = DEQUANT_AC[clip(q + dquvAC, 0, 127)];
        }
    }

    private void parseTokenProb() {
        for (int i = 0; i < tokenProb.length; i++) {
            if (fp.readBit(Vp8Tables.TOKEN_PROB_UPDATE[i])) {
                tokenProb[i] = fp.readUint(128, 8);
            }
        }
    }

    private void parseOtherHeaders() throws IOException {
        need(firstPartitionLen);
        fp.init(data, pos, firstPartitionLen);
        pos += firstPartitionLen;
        fp.readBit(128);
        fp.readBit(128);
        parseSegmentHeader();
        parseFilterHeader();
        parseOtherPartitions();
        parseQuant();
        fp.readBit(128);
        parseTokenProb();
        useSkipProb = fp.readBit(128);
        if (useSkipProb) {
            skipProb = fp.readUint(128, 8);
        }
        if (fp.unexpectedEof) {
            throw new IOException("vp8: unexpected EOF");
        }
    }

    void decodeFrame() throws IOException {
        yStride = 16 * mbw;
        cStride = 8 * mbw;
        y = new byte[yStride * 16 * mbh];
        cb = new byte[cStride * 8 * mbh];
        cr = new byte[cStride * 8 * mbh];
        perMB = new FilterParam[mbw * mbh];
        upMB = new Mb[mbw];
        for (int i = 0; i < mbw; i++) {
            upMB[i] = new Mb();
        }
        parseOtherHeaders();
        for (int mby = 0; mby < mbh; mby++) {
            leftMB.clear();
            for (int mbx = 0; mbx < mbw; mbx++) {
                boolean skip = reconstruct(mbx, mby);
                FilterParam fs = filterParams[segment][usePredY16 ? 0 : 1].copy();
                fs.inner = fs.inner || !skip;
                perMB[mbw * mby + mbx] = fs;
            }
        }
        if (fp.unexpectedEof) {
            throw new IOException("vp8: unexpected EOF");
        }
        for (int i = 0; i < nOP; i++) {
            if (op[i].unexpectedEof) {
                throw new IOException("vp8: unexpected EOF");
            }
        }
        if (filterLevel != 0) {
            if (filterSimple) {
                simpleFilter();
            } else {
                normalFilter();
            }
        }
    }

    private void prepareYBR(int mbx, int mby) {
        if (mbx == 0) {
            for (int j = 0; j < 17; j++) {
                ybr[j * S + 7] = 0x81;
            }
            for (int j = 17; j < 26; j++) {
                ybr[j * S + 7] = 0x81;
                ybr[j * S + 23] = 0x81;
            }
        } else {
            for (int j = 0; j < 17; j++) {
                ybr[j * S + 7] = ybr[j * S + 7 + 16];
            }
            for (int j = 17; j < 26; j++) {
                ybr[j * S + 7] = ybr[j * S + 15];
                ybr[j * S + 23] = ybr[j * S + 31];
            }
        }
        if (mby == 0) {
            for (int x = 7; x < 28; x++) {
                ybr[x] = 0x7f;
            }
            for (int x = 7; x < 16; x++) {
                ybr[17 * S + x] = 0x7f;
            }
            for (int x = 23; x < 32; x++) {
                ybr[17 * S + x] = 0x7f;
            }
        } else {
            for (int i = 0; i < 16; i++) {
                ybr[8 + i] = y[(16 * mby - 1) * yStride + 16 * mbx + i] & 0xff;
            }
            for (int i = 0; i < 8; i++) {
                ybr[17 * S + 8 + i] = cb[(8 * mby - 1) * cStride + 8 * mbx + i] & 0xff;
            }
            for (int i = 0; i < 8; i++) {
                ybr[17 * S + 24 + i] = cr[(8 * mby - 1) * cStride + 8 * mbx + i] & 0xff;
            }
            if (mbx == mbw - 1) {
                for (int i = 16; i < 20; i++) {
                    ybr[8 + i] = y[(16 * mby - 1) * yStride + 16 * mbx + 15] & 0xff;
                }
            } else {
                for (int i = 16; i < 20; i++) {
                    ybr[8 + i] = y[(16 * mby - 1) * yStride + 16 * mbx + i] & 0xff;
                }
            }
        }
        for (int j = 4; j < 16; j += 4) {
            ybr[j * S + 24] = ybr[24];
            ybr[j * S + 25] = ybr[25];
            ybr[j * S + 26] = ybr[26];
            ybr[j * S + 27] = ybr[27];
        }
    }

    private static int pack(int[] x, int shift) {
        return (x[0] | x[1] << 1 | x[2] << 2 | x[3] << 3) << shift;
    }

    private static void unpack(int value, int[] out) {
        out[0] = value & 1;
        out[1] = (value >> 1) & 1;
        out[2] = (value >> 2) & 1;
        out[3] = (value >> 3) & 1;
    }

    private static int probIndex(int plane, int band, int context) {
        return ((plane * 8 + band) * 3 + context) * 11;
    }

    private int parseResiduals4(Partition r, int plane, int context, int[] quant, boolean skipFirstCoeff,
            int coeffBase) {
        int n = skipFirstCoeff ? 1 : 0;
        int p = probIndex(plane, BANDS[n], context);
        if (!r.readBit(tokenProb[p])) {
            return 0;
        }
        while (n != 16) {
            n++;
            if (!r.readBit(tokenProb[p + 1])) {
                p = probIndex(plane, BANDS[n], 0);
                continue;
            }
            int v;
            if (!r.readBit(tokenProb[p + 2])) {
                v = 1;
                p = probIndex(plane, BANDS[n], 1);
            } else {
                if (!r.readBit(tokenProb[p + 3])) {
                    if (!r.readBit(tokenProb[p + 4])) {
                        v = 2;
                    } else {
                        v = 3 + r.readUint(tokenProb[p + 5], 1);
                    }
                } else if (!r.readBit(tokenProb[p + 6])) {
                    if (!r.readBit(tokenProb[p + 7])) {
                        v = 5 + r.readUint(159, 1);
                    } else {
                        v = 7 + 2 * r.readUint(165, 1) + r.readUint(145, 1);
                    }
                } else {
                    int b1 = r.readUint(tokenProb[p + 8], 1);
                    int b0 = r.readUint(tokenProb[p + 9 + b1], 1);
                    int cat = 2 * b1 + b0;
                    int[] tab = CAT3456[cat];
                    v = 0;
                    for (int i = 0; tab[i] != 0; i++) {
                        v *= 2;
                        v += r.readUint(tab[i], 1);
                    }
                    v += 3 + (8 << cat);
                }
                p = probIndex(plane, BANDS[n], 2);
            }
            int z = ZIGZAG[n - 1];
            int c = v * quant[z > 0 ? 1 : 0];
            if (r.readBit(128)) {
                c = -c;
            }
            coeff[coeffBase + z] = (short) c;
            if (n == 16 || !r.readBit(tokenProb[p])) {
                return 1;
            }
        }
        return 1;
    }

    private boolean parseResiduals(int mbx, int mby) {
        Partition partition = op[mby & (nOP - 1)];
        int plane = PLANE_Y1_SANS_Y2;
        if (usePredY16) {
            int nz = parseResiduals4(partition, PLANE_Y2, leftMB.nzY16 + upMB[mbx].nzY16, quantY2[segment], false,
                    WHT_COEFF_BASE);
            leftMB.nzY16 = nz;
            upMB[mbx].nzY16 = nz;
            inverseWHT16();
            plane = PLANE_Y1_WITH_Y2;
        }
        int[] nzDC = new int[4];
        int[] nzAC = new int[4];
        int dcMask = 0;
        int acMask = 0;
        int coeffBase = 0;
        int[] lnz = new int[4];
        int[] unz = new int[4];
        unpack(leftMB.nzMask & 0x0f, lnz);
        unpack(upMB[mbx].nzMask & 0x0f, unz);
        for (int j = 0; j < 4; j++) {
            int nz = lnz[j];
            for (int i = 0; i < 4; i++) {
                nz = parseResiduals4(partition, plane, nz + unz[i], quantY1[segment], usePredY16, coeffBase);
                unz[i] = nz;
                nzAC[i] = nz;
                nzDC[i] = coeff[coeffBase] != 0 ? 1 : 0;
                coeffBase += 16;
            }
            lnz[j] = nz;
            dcMask |= pack(nzDC, j * 4);
            acMask |= pack(nzAC, j * 4);
        }
        int lnzMask = pack(lnz, 0);
        int unzMask = pack(unz, 0);
        unpack(leftMB.nzMask >> 4, lnz);
        unpack(upMB[mbx].nzMask >> 4, unz);
        for (int c = 0; c < 4; c += 2) {
            for (int j = 0; j < 2; j++) {
                int nz = lnz[j + c];
                for (int i = 0; i < 2; i++) {
                    nz = parseResiduals4(partition, PLANE_UV, nz + unz[i + c], quantUV[segment], false, coeffBase);
                    unz[i + c] = nz;
                    nzAC[j * 2 + i] = nz;
                    nzDC[j * 2 + i] = coeff[coeffBase] != 0 ? 1 : 0;
                    coeffBase += 16;
                }
                lnz[j + c] = nz;
            }
            dcMask |= pack(nzDC, 16 + c * 2);
            acMask |= pack(nzAC, 16 + c * 2);
        }
        lnzMask |= pack(lnz, 4);
        unzMask |= pack(unz, 4);
        leftMB.nzMask = lnzMask & 0xff;
        upMB[mbx].nzMask = unzMask & 0xff;
        nzDCMask = dcMask;
        nzACMask = acMask;
        return dcMask == 0 && acMask == 0;
    }

    private void parsePredModeY16(int mbx) {
        int p;
        if (!fp.readBit(156)) {
            p = !fp.readBit(163) ? PRED_DC : PRED_VE;
        } else if (!fp.readBit(128)) {
            p = PRED_HE;
        } else {
            p = PRED_TM;
        }
        for (int i = 0; i < 4; i++) {
            upMB[mbx].pred[i] = p;
            leftMB.pred[i] = p;
        }
        predY16 = p;
    }

    private void parsePredModeC8() {
        if (!fp.readBit(142)) {
            predC8 = PRED_DC;
        } else if (!fp.readBit(114)) {
            predC8 = PRED_VE;
        } else if (!fp.readBit(183)) {
            predC8 = PRED_HE;
        } else {
            predC8 = PRED_TM;
        }
    }

    private void parsePredModeY4(int mbx) {
        for (int j = 0; j < 4; j++) {
            int p = leftMB.pred[j];
            for (int i = 0; i < 4; i++) {
                int prob = (upMB[mbx].pred[i] * 10 + p) * 9;
                int[] t = Vp8Tables.PRED_PROB;
                if (!fp.readBit(t[prob])) {
                    p = PRED_DC;
                } else if (!fp.readBit(t[prob + 1])) {
                    p = PRED_TM;
                } else if (!fp.readBit(t[prob + 2])) {
                    p = PRED_VE;
                } else if (!fp.readBit(t[prob + 3])) {
                    if (!fp.readBit(t[prob + 4])) {
                        p = PRED_HE;
                    } else if (!fp.readBit(t[prob + 5])) {
                        p = PRED_RD;
                    } else {
                        p = PRED_VR;
                    }
                } else if (!fp.readBit(t[prob + 6])) {
                    p = PRED_LD;
                } else if (!fp.readBit(t[prob + 7])) {
                    p = PRED_VL;
                } else if (!fp.readBit(t[prob + 8])) {
                    p = PRED_HD;
                } else {
                    p = PRED_HU;
                }
                predY4[j][i] = p;
                upMB[mbx].pred[i] = p;
            }
            leftMB.pred[j] = p;
        }
    }

    private boolean reconstruct(int mbx, int mby) {
        if (updateMap) {
            if (!fp.readBit(segProb[0])) {
                segment = fp.readUint(segProb[1], 1);
            } else {
                segment = fp.readUint(segProb[2], 1) + 2;
            }
        }
        boolean skip = false;
        if (useSkipProb) {
            skip = fp.readBit(skipProb);
        }
        java.util.Arrays.fill(coeff, (short) 0);
        prepareYBR(mbx, mby);
        usePredY16 = fp.readBit(145);
        if (usePredY16) {
            parsePredModeY16(mbx);
        } else {
            parsePredModeY4(mbx);
        }
        parsePredModeC8();
        if (!skip) {
            skip = parseResiduals(mbx, mby);
        } else {
            if (usePredY16) {
                leftMB.nzY16 = 0;
                upMB[mbx].nzY16 = 0;
            }
            leftMB.nzMask = 0;
            upMB[mbx].nzMask = 0;
            nzDCMask = 0;
            nzACMask = 0;
        }
        reconstructMacroblock(mbx, mby);
        for (int j = 0, i = (mby * yStride + mbx) * 16; j < 16; j++, i += yStride) {
            for (int k = 0; k < 16; k++) {
                y[i + k] = (byte) ybr[(YBR_YY + j) * S + YBR_YX + k];
            }
        }
        for (int j = 0, i = (mby * cStride + mbx) * 8; j < 8; j++, i += cStride) {
            for (int k = 0; k < 8; k++) {
                cb[i + k] = (byte) ybr[(YBR_BY + j) * S + YBR_BX + k];
                cr[i + k] = (byte) ybr[(YBR_RY + j) * S + YBR_RX + k];
            }
        }
        return skip;
    }

    private static int checkTopLeftPred(int mbx, int mby, int p) {
        if (p != PRED_DC) {
            return p;
        }
        if (mbx == 0) {
            return mby == 0 ? PRED_DC_TOP_LEFT : PRED_DC_LEFT;
        }
        return mby == 0 ? PRED_DC_TOP : PRED_DC;
    }

    private void reconstructMacroblock(int mbx, int mby) {
        if (usePredY16) {
            int p = checkTopLeftPred(mbx, mby, predY16);
            predictBlock(16, p, 1, 8);
            for (int j = 0; j < 4; j++) {
                for (int i = 0; i < 4; i++) {
                    int n = 4 * j + i;
                    int mask = 1 << n;
                    if ((nzACMask & mask) != 0) {
                        inverseDCT4(4 * j + 1, 4 * i + 8, 16 * n);
                    } else if ((nzDCMask & mask) != 0) {
                        inverseDCT4DCOnly(4 * j + 1, 4 * i + 8, 16 * n);
                    }
                }
            }
        } else {
            for (int j = 0; j < 4; j++) {
                for (int i = 0; i < 4; i++) {
                    int n = 4 * j + i;
                    int yy = 4 * j + 1;
                    int xx = 4 * i + 8;
                    predict4(predY4[j][i], yy, xx);
                    int mask = 1 << n;
                    if ((nzACMask & mask) != 0) {
                        inverseDCT4(yy, xx, 16 * n);
                    } else if ((nzDCMask & mask) != 0) {
                        inverseDCT4DCOnly(yy, xx, 16 * n);
                    }
                }
            }
        }
        int p = checkTopLeftPred(mbx, mby, predC8);
        predictBlock(8, p, YBR_BY, YBR_BX);
        if ((nzACMask & 0x0f0000) != 0) {
            inverseDCT8(YBR_BY, YBR_BX, B_COEFF_BASE);
        } else if ((nzDCMask & 0x0f0000) != 0) {
            inverseDCT8DCOnly(YBR_BY, YBR_BX, B_COEFF_BASE);
        }
        predictBlock(8, p, YBR_RY, YBR_RX);
        if ((nzACMask & 0xf00000) != 0) {
            inverseDCT8(YBR_RY, YBR_RX, R_COEFF_BASE);
        } else if ((nzDCMask & 0xf00000) != 0) {
            inverseDCT8DCOnly(YBR_RY, YBR_RX, R_COEFF_BASE);
        }
    }

    private int at(int yy, int xx) {
        return ybr[yy * S + xx];
    }

    private void set(int yy, int xx, int value) {
        ybr[yy * S + xx] = value;
    }

    private void fill(int size, int yy, int xx, int value) {
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                set(yy + j, xx + i, value);
            }
        }
    }

    private void predictBlock(int size, int mode, int yy, int xx) {
        int shift = size == 16 ? 5 : 4;
        switch (mode) {
            case PRED_DC: {
                int sum = size;
                for (int i = 0; i < size; i++) {
                    sum += at(yy - 1, xx + i);
                }
                for (int j = 0; j < size; j++) {
                    sum += at(yy + j, xx - 1);
                }
                fill(size, yy, xx, sum >> shift);
                break;
            }
            case PRED_TM: {
                int delta0 = -at(yy - 1, xx - 1);
                for (int j = 0; j < size; j++) {
                    int delta1 = delta0 + at(yy + j, xx - 1);
                    for (int i = 0; i < size; i++) {
                        set(yy + j, xx + i, clip(delta1 + at(yy - 1, xx + i), 0, 255));
                    }
                }
                break;
            }
            case PRED_VE:
                for (int j = 0; j < size; j++) {
                    for (int i = 0; i < size; i++) {
                        set(yy + j, xx + i, at(yy - 1, xx + i));
                    }
                }
                break;
            case PRED_HE:
                for (int j = 0; j < size; j++) {
                    for (int i = 0; i < size; i++) {
                        set(yy + j, xx + i, at(yy + j, xx - 1));
                    }
                }
                break;
            case PRED_DC_TOP: {
                int sum = size / 2;
                for (int j = 0; j < size; j++) {
                    sum += at(yy + j, xx - 1);
                }
                fill(size, yy, xx, sum >> (shift - 1));
                break;
            }
            case PRED_DC_LEFT: {
                int sum = size / 2;
                for (int i = 0; i < size; i++) {
                    sum += at(yy - 1, xx + i);
                }
                fill(size, yy, xx, sum >> (shift - 1));
                break;
            }
            default:
                fill(size, yy, xx, 0x80);
                break;
        }
    }

    private void predict4(int mode, int yy, int xx) {
        switch (mode) {
            case PRED_DC: {
                int sum = 4;
                for (int i = 0; i < 4; i++) {
                    sum += at(yy - 1, xx + i);
                }
                for (int j = 0; j < 4; j++) {
                    sum += at(yy + j, xx - 1);
                }
                fill(4, yy, xx, sum / 8);
                break;
            }
            case PRED_TM: {
                int delta0 = -at(yy - 1, xx - 1);
                for (int j = 0; j < 4; j++) {
                    int delta1 = delta0 + at(yy + j, xx - 1);
                    for (int i = 0; i < 4; i++) {
                        set(yy + j, xx + i, clip(delta1 + at(yy - 1, xx + i), 0, 255));
                    }
                }
                break;
            }
            case PRED_VE: {
                int a = at(yy - 1, xx - 1);
                int b = at(yy - 1, xx);
                int c = at(yy - 1, xx + 1);
                int d = at(yy - 1, xx + 2);
                int e = at(yy - 1, xx + 3);
                int f = at(yy - 1, xx + 4);
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                int cde = (c + 2 * d + e + 2) / 4;
                int def = (d + 2 * e + f + 2) / 4;
                for (int j = 0; j < 4; j++) {
                    set(yy + j, xx, abc);
                    set(yy + j, xx + 1, bcd);
                    set(yy + j, xx + 2, cde);
                    set(yy + j, xx + 3, def);
                }
                break;
            }
            case PRED_HE: {
                int s = at(yy + 3, xx - 1);
                int r = at(yy + 2, xx - 1);
                int q = at(yy + 1, xx - 1);
                int p = at(yy, xx - 1);
                int a = at(yy - 1, xx - 1);
                int ssr = (s + 2 * s + r + 2) / 4;
                int srq = (s + 2 * r + q + 2) / 4;
                int rqp = (r + 2 * q + p + 2) / 4;
                int apq = (a + 2 * p + q + 2) / 4;
                for (int i = 0; i < 4; i++) {
                    set(yy, xx + i, apq);
                    set(yy + 1, xx + i, rqp);
                    set(yy + 2, xx + i, srq);
                    set(yy + 3, xx + i, ssr);
                }
                break;
            }
            case PRED_RD: {
                int s = at(yy + 3, xx - 1);
                int r = at(yy + 2, xx - 1);
                int q = at(yy + 1, xx - 1);
                int p = at(yy, xx - 1);
                int a = at(yy - 1, xx - 1);
                int b = at(yy - 1, xx);
                int c = at(yy - 1, xx + 1);
                int d = at(yy - 1, xx + 2);
                int e = at(yy - 1, xx + 3);
                int srq = (s + 2 * r + q + 2) / 4;
                int rqp = (r + 2 * q + p + 2) / 4;
                int qpa = (q + 2 * p + a + 2) / 4;
                int pab = (p + 2 * a + b + 2) / 4;
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                int cde = (c + 2 * d + e + 2) / 4;
                row(yy, xx, pab, abc, bcd, cde);
                row(yy + 1, xx, qpa, pab, abc, bcd);
                row(yy + 2, xx, rqp, qpa, pab, abc);
                row(yy + 3, xx, srq, rqp, qpa, pab);
                break;
            }
            case PRED_VR: {
                int r = at(yy + 2, xx - 1);
                int q = at(yy + 1, xx - 1);
                int p = at(yy, xx - 1);
                int a = at(yy - 1, xx - 1);
                int b = at(yy - 1, xx);
                int c = at(yy - 1, xx + 1);
                int d = at(yy - 1, xx + 2);
                int e = at(yy - 1, xx + 3);
                int ab = (a + b + 1) / 2;
                int bc = (b + c + 1) / 2;
                int cd = (c + d + 1) / 2;
                int de = (d + e + 1) / 2;
                int rqp = (r + 2 * q + p + 2) / 4;
                int qpa = (q + 2 * p + a + 2) / 4;
                int pab = (p + 2 * a + b + 2) / 4;
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                int cde = (c + 2 * d + e + 2) / 4;
                row(yy, xx, ab, bc, cd, de);
                row(yy + 1, xx, pab, abc, bcd, cde);
                row(yy + 2, xx, qpa, ab, bc, cd);
                row(yy + 3, xx, rqp, pab, abc, bcd);
                break;
            }
            case PRED_LD: {
                int a = at(yy - 1, xx);
                int b = at(yy - 1, xx + 1);
                int c = at(yy - 1, xx + 2);
                int d = at(yy - 1, xx + 3);
                int e = at(yy - 1, xx + 4);
                int f = at(yy - 1, xx + 5);
                int g = at(yy - 1, xx + 6);
                int h = at(yy - 1, xx + 7);
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                int cde = (c + 2 * d + e + 2) / 4;
                int def = (d + 2 * e + f + 2) / 4;
                int efg = (e + 2 * f + g + 2) / 4;
                int fgh = (f + 2 * g + h + 2) / 4;
                int ghh = (g + 2 * h + h + 2) / 4;
                row(yy, xx, abc, bcd, cde, def);
                row(yy + 1, xx, bcd, cde, def, efg);
                row(yy + 2, xx, cde, def, efg, fgh);
                row(yy + 3, xx, def, efg, fgh, ghh);
                break;
            }
            case PRED_VL: {
                int a = at(yy - 1, xx);
                int b = at(yy - 1, xx + 1);
                int c = at(yy - 1, xx + 2);
                int d = at(yy - 1, xx + 3);
                int e = at(yy - 1, xx + 4);
                int f = at(yy - 1, xx + 5);
                int g = at(yy - 1, xx + 6);
                int h = at(yy - 1, xx + 7);
                int ab = (a + b + 1) / 2;
                int bc = (b + c + 1) / 2;
                int cd = (c + d + 1) / 2;
                int de = (d + e + 1) / 2;
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                int cde = (c + 2 * d + e + 2) / 4;
                int def = (d + 2 * e + f + 2) / 4;
                int efg = (e + 2 * f + g + 2) / 4;
                int fgh = (f + 2 * g + h + 2) / 4;
                row(yy, xx, ab, bc, cd, de);
                row(yy + 1, xx, abc, bcd, cde, def);
                row(yy + 2, xx, bc, cd, de, efg);
                row(yy + 3, xx, bcd, cde, def, fgh);
                break;
            }
            case PRED_HD: {
                int s = at(yy + 3, xx - 1);
                int r = at(yy + 2, xx - 1);
                int q = at(yy + 1, xx - 1);
                int p = at(yy, xx - 1);
                int a = at(yy - 1, xx - 1);
                int b = at(yy - 1, xx);
                int c = at(yy - 1, xx + 1);
                int d = at(yy - 1, xx + 2);
                int sr = (s + r + 1) / 2;
                int rq = (r + q + 1) / 2;
                int qp = (q + p + 1) / 2;
                int pa = (p + a + 1) / 2;
                int srq = (s + 2 * r + q + 2) / 4;
                int rqp = (r + 2 * q + p + 2) / 4;
                int qpa = (q + 2 * p + a + 2) / 4;
                int pab = (p + 2 * a + b + 2) / 4;
                int abc = (a + 2 * b + c + 2) / 4;
                int bcd = (b + 2 * c + d + 2) / 4;
                row(yy, xx, pa, pab, abc, bcd);
                row(yy + 1, xx, qp, qpa, pa, pab);
                row(yy + 2, xx, rq, rqp, qp, qpa);
                row(yy + 3, xx, sr, srq, rq, rqp);
                break;
            }
            default: {
                int s = at(yy + 3, xx - 1);
                int r = at(yy + 2, xx - 1);
                int q = at(yy + 1, xx - 1);
                int p = at(yy, xx - 1);
                int pq = (p + q + 1) / 2;
                int qr = (q + r + 1) / 2;
                int rs = (r + s + 1) / 2;
                int pqr = (p + 2 * q + r + 2) / 4;
                int qrs = (q + 2 * r + s + 2) / 4;
                int rss = (r + 2 * s + s + 2) / 4;
                row(yy, xx, pq, pqr, qr, qrs);
                row(yy + 1, xx, qr, qrs, rs, rss);
                row(yy + 2, xx, rs, rss, s, s);
                row(yy + 3, xx, s, s, s, s);
                break;
            }
        }
    }

    private void row(int yy, int xx, int a, int b, int c, int d) {
        int base = yy * S + xx;
        ybr[base] = a;
        ybr[base + 1] = b;
        ybr[base + 2] = c;
        ybr[base + 3] = d;
    }

    private static int clip(int x, int min, int max) {
        return x < min ? min : x > max ? max : x;
    }

    private void inverseDCT4(int yy, int xx, int coeffBase) {
        final int c1 = 85627;
        final int c2 = 35468;
        int[] m = new int[16];
        for (int i = 0; i < 4; i++) {
            int a = coeff[coeffBase] + coeff[coeffBase + 8];
            int b = coeff[coeffBase] - coeff[coeffBase + 8];
            int c = ((coeff[coeffBase + 4] * c2) >> 16) - ((coeff[coeffBase + 12] * c1) >> 16);
            int d = ((coeff[coeffBase + 4] * c1) >> 16) + ((coeff[coeffBase + 12] * c2) >> 16);
            m[i * 4] = a + d;
            m[i * 4 + 1] = b + c;
            m[i * 4 + 2] = b - c;
            m[i * 4 + 3] = a - d;
            coeffBase++;
        }
        for (int j = 0; j < 4; j++) {
            int dc = m[j] + 4;
            int a = dc + m[8 + j];
            int b = dc - m[8 + j];
            int c = ((m[4 + j] * c2) >> 16) - ((m[12 + j] * c1) >> 16);
            int d = ((m[4 + j] * c1) >> 16) + ((m[12 + j] * c2) >> 16);
            int base = (yy + j) * S + xx;
            ybr[base] = clip(ybr[base] + ((a + d) >> 3), 0, 255);
            ybr[base + 1] = clip(ybr[base + 1] + ((b + c) >> 3), 0, 255);
            ybr[base + 2] = clip(ybr[base + 2] + ((b - c) >> 3), 0, 255);
            ybr[base + 3] = clip(ybr[base + 3] + ((a - d) >> 3), 0, 255);
        }
    }

    private void inverseDCT4DCOnly(int yy, int xx, int coeffBase) {
        int dc = (coeff[coeffBase] + 4) >> 3;
        for (int j = 0; j < 4; j++) {
            for (int i = 0; i < 4; i++) {
                int index = (yy + j) * S + xx + i;
                ybr[index] = clip(ybr[index] + dc, 0, 255);
            }
        }
    }

    private void inverseDCT8(int yy, int xx, int coeffBase) {
        inverseDCT4(yy, xx, coeffBase);
        inverseDCT4(yy, xx + 4, coeffBase + 16);
        inverseDCT4(yy + 4, xx, coeffBase + 32);
        inverseDCT4(yy + 4, xx + 4, coeffBase + 48);
    }

    private void inverseDCT8DCOnly(int yy, int xx, int coeffBase) {
        inverseDCT4DCOnly(yy, xx, coeffBase);
        inverseDCT4DCOnly(yy, xx + 4, coeffBase + 16);
        inverseDCT4DCOnly(yy + 4, xx, coeffBase + 32);
        inverseDCT4DCOnly(yy + 4, xx + 4, coeffBase + 48);
    }

    private void inverseWHT16() {
        int[] m = new int[16];
        for (int i = 0; i < 4; i++) {
            int a0 = coeff[384 + i] + coeff[384 + 12 + i];
            int a1 = coeff[384 + 4 + i] + coeff[384 + 8 + i];
            int a2 = coeff[384 + 4 + i] - coeff[384 + 8 + i];
            int a3 = coeff[384 + i] - coeff[384 + 12 + i];
            m[i] = a0 + a1;
            m[8 + i] = a0 - a1;
            m[4 + i] = a3 + a2;
            m[12 + i] = a3 - a2;
        }
        int out = 0;
        for (int i = 0; i < 4; i++) {
            int dc = m[i * 4] + 3;
            int a0 = dc + m[3 + i * 4];
            int a1 = m[1 + i * 4] + m[2 + i * 4];
            int a2 = m[1 + i * 4] - m[2 + i * 4];
            int a3 = dc - m[3 + i * 4];
            coeff[out] = (short) ((a0 + a1) >> 3);
            coeff[out + 16] = (short) ((a3 + a2) >> 3);
            coeff[out + 32] = (short) ((a0 - a1) >> 3);
            coeff[out + 48] = (short) ((a3 - a2) >> 3);
            out += 64;
        }
    }

    private static int clamp15(int x) {
        return x < -16 ? -16 : x > 15 ? 15 : x;
    }

    private static int clamp127(int x) {
        return x < -128 ? -128 : x > 127 ? 127 : x;
    }

    private static byte clamp255(int x) {
        return (byte) (x < 0 ? 0 : x > 255 ? 255 : x);
    }

    private static void filter2(byte[] pix, int level, int index, int iStep, int jStep) {
        for (int n = 16; n > 0; n--, index += iStep) {
            int p1 = pix[index - 2 * jStep] & 0xff;
            int p0 = pix[index - jStep] & 0xff;
            int q0 = pix[index] & 0xff;
            int q1 = pix[index + jStep] & 0xff;
            if ((Math.abs(p0 - q0) << 1) + (Math.abs(p1 - q1) >> 1) > level) {
                continue;
            }
            int a = 3 * (q0 - p0) + clamp127(p1 - q1);
            int a1 = clamp15((a + 4) >> 3);
            int a2 = clamp15((a + 3) >> 3);
            pix[index - jStep] = clamp255(p0 + a2);
            pix[index] = clamp255(q0 - a1);
        }
    }

    private static void filter246(byte[] pix, int n, int level, int ilevel, int hlevel, int index, int iStep,
            int jStep, boolean fourNotSix) {
        for (; n > 0; n--, index += iStep) {
            int p3 = pix[index - 4 * jStep] & 0xff;
            int p2 = pix[index - 3 * jStep] & 0xff;
            int p1 = pix[index - 2 * jStep] & 0xff;
            int p0 = pix[index - jStep] & 0xff;
            int q0 = pix[index] & 0xff;
            int q1 = pix[index + jStep] & 0xff;
            int q2 = pix[index + 2 * jStep] & 0xff;
            int q3 = pix[index + 3 * jStep] & 0xff;
            if ((Math.abs(p0 - q0) << 1) + (Math.abs(p1 - q1) >> 1) > level) {
                continue;
            }
            if (Math.abs(p3 - p2) > ilevel || Math.abs(p2 - p1) > ilevel || Math.abs(p1 - p0) > ilevel
                    || Math.abs(q1 - q0) > ilevel || Math.abs(q2 - q1) > ilevel || Math.abs(q3 - q2) > ilevel) {
                continue;
            }
            if (Math.abs(p1 - p0) > hlevel || Math.abs(q1 - q0) > hlevel) {
                int a = 3 * (q0 - p0) + clamp127(p1 - q1);
                int a1 = clamp15((a + 4) >> 3);
                int a2 = clamp15((a + 3) >> 3);
                pix[index - jStep] = clamp255(p0 + a2);
                pix[index] = clamp255(q0 - a1);
            } else if (fourNotSix) {
                int a = 3 * (q0 - p0);
                int a1 = clamp15((a + 4) >> 3);
                int a2 = clamp15((a + 3) >> 3);
                int a3 = (a1 + 1) >> 1;
                pix[index - 2 * jStep] = clamp255(p1 + a3);
                pix[index - jStep] = clamp255(p0 + a2);
                pix[index] = clamp255(q0 - a1);
                pix[index + jStep] = clamp255(q1 - a3);
            } else {
                int a = clamp127(3 * (q0 - p0) + clamp127(p1 - q1));
                int a1 = (27 * a + 63) >> 7;
                int a2 = (18 * a + 63) >> 7;
                int a3 = (9 * a + 63) >> 7;
                pix[index - 3 * jStep] = clamp255(p2 + a3);
                pix[index - 2 * jStep] = clamp255(p1 + a2);
                pix[index - jStep] = clamp255(p0 + a1);
                pix[index] = clamp255(q0 - a1);
                pix[index + jStep] = clamp255(q1 - a2);
                pix[index + 2 * jStep] = clamp255(q2 - a3);
            }
        }
    }

    private void simpleFilter() {
        for (int mby = 0; mby < mbh; mby++) {
            for (int mbx = 0; mbx < mbw; mbx++) {
                FilterParam f = perMB[mbw * mby + mbx];
                if (f.level == 0) {
                    continue;
                }
                int l = f.level;
                int yIndex = (mby * yStride + mbx) * 16;
                if (mbx > 0) {
                    filter2(y, l + 4, yIndex, yStride, 1);
                }
                if (f.inner) {
                    filter2(y, l, yIndex + 4, yStride, 1);
                    filter2(y, l, yIndex + 8, yStride, 1);
                    filter2(y, l, yIndex + 12, yStride, 1);
                }
                if (mby > 0) {
                    filter2(y, l + 4, yIndex, 1, yStride);
                }
                if (f.inner) {
                    filter2(y, l, yIndex + yStride * 4, 1, yStride);
                    filter2(y, l, yIndex + yStride * 8, 1, yStride);
                    filter2(y, l, yIndex + yStride * 12, 1, yStride);
                }
            }
        }
    }

    private void normalFilter() {
        for (int mby = 0; mby < mbh; mby++) {
            for (int mbx = 0; mbx < mbw; mbx++) {
                FilterParam f = perMB[mbw * mby + mbx];
                if (f.level == 0) {
                    continue;
                }
                int l = f.level;
                int il = f.ilevel;
                int hl = f.hlevel;
                int yIndex = (mby * yStride + mbx) * 16;
                int cIndex = (mby * cStride + mbx) * 8;
                if (mbx > 0) {
                    filter246(y, 16, l + 4, il, hl, yIndex, yStride, 1, false);
                    filter246(cb, 8, l + 4, il, hl, cIndex, cStride, 1, false);
                    filter246(cr, 8, l + 4, il, hl, cIndex, cStride, 1, false);
                }
                if (f.inner) {
                    filter246(y, 16, l, il, hl, yIndex + 4, yStride, 1, true);
                    filter246(y, 16, l, il, hl, yIndex + 8, yStride, 1, true);
                    filter246(y, 16, l, il, hl, yIndex + 12, yStride, 1, true);
                    filter246(cb, 8, l, il, hl, cIndex + 4, cStride, 1, true);
                    filter246(cr, 8, l, il, hl, cIndex + 4, cStride, 1, true);
                }
                if (mby > 0) {
                    filter246(y, 16, l + 4, il, hl, yIndex, 1, yStride, false);
                    filter246(cb, 8, l + 4, il, hl, cIndex, 1, cStride, false);
                    filter246(cr, 8, l + 4, il, hl, cIndex, 1, cStride, false);
                }
                if (f.inner) {
                    filter246(y, 16, l, il, hl, yIndex + yStride * 4, 1, yStride, true);
                    filter246(y, 16, l, il, hl, yIndex + yStride * 8, 1, yStride, true);
                    filter246(y, 16, l, il, hl, yIndex + yStride * 12, 1, yStride, true);
                    filter246(cb, 8, l, il, hl, cIndex + cStride * 4, 1, cStride, true);
                    filter246(cr, 8, l, il, hl, cIndex + cStride * 4, 1, cStride, true);
                }
            }
        }
    }

    int[] toArgb(byte[] alpha, int alphaStride) {
        int[] out = new int[width * height];
        for (int yy = 0; yy < height; yy++) {
            for (int xx = 0; xx < width; xx++) {
                int luma = (y[yy * yStride + xx] & 0xff) * 0x10101;
                int cIndex = (yy >> 1) * cStride + (xx >> 1);
                int cb1 = (cb[cIndex] & 0xff) - 128;
                int cr1 = (cr[cIndex] & 0xff) - 128;
                int r = component(luma + 91881 * cr1);
                int g = component(luma - 22554 * cb1 - 46802 * cr1);
                int b = component(luma + 116130 * cb1);
                int a = alpha == null ? 255 : alpha[yy * alphaStride + xx] & 0xff;
                out[yy * width + xx] = a << 24 | r << 16 | g << 8 | b;
            }
        }
        return out;
    }

    private static int component(int value) {
        if ((value & 0xff000000) == 0) {
            return (value >> 16) & 0xff;
        }
        return (~(value >> 31)) & 0xff;
    }
}
