package sn.santesn.api.common;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Générateur PDF minimal (une page A4, police Helvetica) utilisé pour les factures et ordonnances.
 * Aucune dépendance externe ; encodage WinAnsi pour que les accents s'affichent.
 */
public final class SimplePdf {

    private SimplePdf() {}

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    public static byte[] build(String title, List<String> lines) {
        int left = 50;
        int y = 790;
        int step = 16;
        List<String> all = new ArrayList<>();
        all.add(title);
        all.addAll(lines);

        StringBuilder content = new StringBuilder("BT\n/F1 12 Tf\n");
        for (int i = 0; i < all.size(); i++) {
            int fontSize = i == 0 ? 16 : 11;
            content.append("/F1 ").append(fontSize).append(" Tf\n");
            content.append("1 0 0 1 ").append(left).append(' ').append(y).append(" Tm (")
                    .append(escape(all.get(i) == null ? "" : all.get(i))).append(") Tj\n");
            y -= step + (i == 0 ? 6 : 0);
        }
        content.append("ET");
        byte[] stream = content.toString().getBytes(StandardCharsets.ISO_8859_1);

        List<byte[]> objects = new ArrayList<>();
        objects.add(latin1("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"));
        objects.add(latin1("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n"));
        objects.add(latin1("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n"));
        objects.add(latin1("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n"));
        ByteArrayOutputStream obj5 = new ByteArrayOutputStream();
        obj5.writeBytes(latin1("5 0 obj\n<< /Length " + stream.length + " >>\nstream\n"));
        obj5.writeBytes(stream);
        obj5.writeBytes(latin1("\nendstream\nendobj\n"));
        objects.add(obj5.toByteArray());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(latin1("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (byte[] o : objects) {
            offsets.add(out.size());
            out.writeBytes(o);
        }
        int xrefPos = out.size();
        StringBuilder xref = new StringBuilder("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int off : offsets) xref.append(String.format("%010d 00000 n \n", off));
        xref.append("trailer\n<< /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xrefPos).append("\n%%EOF");
        out.writeBytes(latin1(xref.toString()));
        return out.toByteArray();
    }

    private static byte[] latin1(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }
}
