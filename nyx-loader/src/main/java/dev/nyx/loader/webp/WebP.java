package dev.nyx.loader.webp;

import java.awt.image.BufferedImage;
import java.io.IOException;

public final class WebP {

    private WebP() {
    }

    public static boolean isWebP(byte[] data) {
        return data != null && data.length >= 16 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
    }

    public static BufferedImage decode(byte[] data) throws IOException {
        if (!isWebP(data)) {
            throw new IOException("webp: invalid format");
        }
        int riffSize = le32(data, 4);
        int end = (int) Math.min((long) data.length, 8L + (riffSize & 0xffffffffL));
        BufferedImage image = decodeChunks(data, 12, end, 0, 0, false);
        if (image == null) {
            throw new IOException("webp: no image data");
        }
        return image;
    }

    private static int le32(byte[] data, int offset) {
        return (data[offset] & 0xff) | (data[offset + 1] & 0xff) << 8 | (data[offset + 2] & 0xff) << 16
                | (data[offset + 3] & 0xff) << 24;
    }

    private static int le24(byte[] data, int offset) {
        return (data[offset] & 0xff) | (data[offset + 1] & 0xff) << 8 | (data[offset + 2] & 0xff) << 16;
    }

    private static BufferedImage decodeChunks(byte[] data, int pos, int end, int width, int height, boolean wantAlpha)
            throws IOException {
        byte[] alpha = null;
        while (pos + 8 <= end) {
            String id = new String(data, pos, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            long length = le32(data, pos + 4) & 0xffffffffL;
            int start = pos + 8;
            if (start + length > end) {
                throw new IOException("webp: truncated chunk " + id);
            }
            int size = (int) length;
            switch (id) {
                case "VP8X":
                    if (size < 10) {
                        throw new IOException("webp: invalid VP8X chunk");
                    }
                    wantAlpha = (data[start] & 0x10) != 0;
                    width = le24(data, start + 4) + 1;
                    height = le24(data, start + 7) + 1;
                    if ((long) width * height > Integer.MAX_VALUE / 4) {
                        throw new IOException("webp: image too large");
                    }
                    break;
                case "ANMF":
                    if (size >= 16) {
                        int frameWidth = le24(data, start + 6) + 1;
                        int frameHeight = le24(data, start + 9) + 1;
                        BufferedImage frame = decodeChunks(data, start + 16, start + size, frameWidth, frameHeight, true);
                        if (frame != null) {
                            return frame;
                        }
                    }
                    break;
                case "ALPH":
                    if (wantAlpha && size > 0 && width > 0 && height > 0) {
                        alpha = readAlpha(data, start, size, width, height);
                    }
                    break;
                case "VP8 ": {
                    Vp8 decoder = new Vp8(data, start, size);
                    decoder.decodeFrameHeader();
                    decoder.decodeFrame();
                    int[] argb = decoder.toArgb(alpha, decoder.width);
                    return image(argb, decoder.width, decoder.height);
                }
                case "VP8L": {
                    int[] dimensions = new int[2];
                    byte[] rgba = Vp8L.decode(data, start, size, dimensions);
                    int count = dimensions[0] * dimensions[1];
                    int[] argb = new int[count];
                    for (int i = 0, p = 0; i < count; i++, p += 4) {
                        argb[i] = (rgba[p + 3] & 0xff) << 24 | (rgba[p] & 0xff) << 16 | (rgba[p + 1] & 0xff) << 8
                                | (rgba[p + 2] & 0xff);
                    }
                    return image(argb, dimensions[0], dimensions[1]);
                }
                default:
                    break;
            }
            pos = start + size + (size & 1);
        }
        return null;
    }

    private static BufferedImage image(int[] argb, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, argb, 0, width);
        return image;
    }

    private static byte[] readAlpha(byte[] data, int start, int size, int width, int height) throws IOException {
        int header = data[start] & 0xff;
        int compression = header & 0x03;
        int filter = (header >> 2) & 0x03;
        byte[] alpha;
        if (compression == 0) {
            if (size - 1 < width * height) {
                throw new IOException("webp: truncated alpha");
            }
            alpha = new byte[width * height];
            System.arraycopy(data, start + 1, alpha, 0, alpha.length);
        } else if (compression == 1) {
            int w1 = width - 1;
            int h1 = height - 1;
            if (w1 > 0x3fff || h1 > 0x3fff) {
                throw new IOException("webp: invalid alpha size");
            }
            byte[] stream = new byte[5 + size - 1];
            stream[0] = 0x2f;
            stream[1] = (byte) w1;
            stream[2] = (byte) ((w1 >> 8) | (h1 << 6));
            stream[3] = (byte) (h1 >> 2);
            stream[4] = (byte) (h1 >> 10);
            System.arraycopy(data, start + 1, stream, 5, size - 1);
            int[] dimensions = new int[2];
            byte[] rgba = Vp8L.decode(stream, 0, stream.length, dimensions);
            alpha = new byte[width * height];
            for (int i = 0; i < alpha.length; i++) {
                alpha[i] = rgba[4 * i + 1];
            }
        } else {
            throw new IOException("webp: invalid alpha compression");
        }
        unfilterAlpha(alpha, width, filter);
        return alpha;
    }

    private static void unfilterAlpha(byte[] alpha, int stride, int filter) {
        if (alpha.length == 0 || stride == 0 || filter == 0) {
            return;
        }
        for (int i = 1; i < stride; i++) {
            alpha[i] += alpha[i - 1];
        }
        if (filter == 1) {
            for (int i = stride; i < alpha.length; i += stride) {
                alpha[i] += alpha[i - stride];
                for (int j = 1; j < stride; j++) {
                    alpha[i + j] += alpha[i + j - 1];
                }
            }
        } else if (filter == 2) {
            for (int i = stride; i < alpha.length; i++) {
                alpha[i] += alpha[i - stride];
            }
        } else {
            for (int i = stride; i < alpha.length; i += stride) {
                alpha[i] += alpha[i - stride];
                for (int j = 1; j < stride; j++) {
                    int c = alpha[i + j - stride - 1] & 0xff;
                    int b = alpha[i + j - stride] & 0xff;
                    int a = alpha[i + j - 1] & 0xff;
                    int x = a + b - c;
                    alpha[i + j] += (byte) (x < 0 ? 0 : x > 255 ? 255 : x);
                }
            }
        }
    }
}
