package uz.klinika.common;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

/**
 * QR-kodlar: ZXing (faqat core) matritsani hisoblaydi. AWT/ImageIO ishlatilmaydi,
 * shuning uchun yengil Alpine konteynerda ham muammosiz ishlaydi.
 */
public final class QrCodes {

    private QrCodes() {
    }

    /** 1 modul = 1 nuqta, chetida 4 modul bo'sh joy. */
    public static BitMatrix matrix(String text) {
        try {
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0);
        } catch (WriterException e) {
            throw new IllegalStateException("QR-kod yaratilmadi", e);
        }
    }

    /** Brauzerda <img src="data:image/svg+xml;..."> sifatida ko'rsatiladigan SVG. */
    public static String svg(String text) {
        BitMatrix m = matrix(text);
        StringBuilder path = new StringBuilder();
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                if (m.get(x, y)) path.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + m.getWidth() + " " + m.getHeight()
                + "\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"#fff\"/>"
                + "<path fill=\"#000\" d=\"" + path + "\"/></svg>";
    }

    /** PDF uchun: 1 bit = 1 piksel, qatorlar baytgacha to'ldiriladi; DeviceGray'da 1 = oq, 0 = qora. */
    public static byte[] grayBits(BitMatrix m) {
        int w = m.getWidth();
        int h = m.getHeight();
        int rowBytes = (w + 7) / 8;
        byte[] data = new byte[rowBytes * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!m.get(x, y)) {
                    data[y * rowBytes + x / 8] |= (byte) (0x80 >> (x % 8));
                }
            }
        }
        return data;
    }
}
