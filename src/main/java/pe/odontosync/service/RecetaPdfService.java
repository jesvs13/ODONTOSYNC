package pe.odontosync.service;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.PathIterator;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import pe.odontosync.model.ClinicaResumen;
import pe.odontosync.model.RecetaMedicamento;
import pe.odontosync.model.RecetaResumen;

/** PDF institucional paginado. No modifica ni interpreta la prescripción. */
public final class RecetaPdfService {
    private static final Charset WIN_ANSI = Charset.forName("windows-1252");
    private static final String BODY = "0.12 0.18 0.23 rg\n";
    private static final String ACCENT = "0.08 0.43 0.55 rg\n";
    private static final int LEFT = 55;
    private static final int BOTTOM = 88;
    private static final FontRenderContext FONT_CONTEXT = new FontRenderContext(null, true, true);

    // Métricas de los tipos estándar PDF Helvetica y Helvetica-Bold en WinAnsi (32–255).
    private static final int[] REGULAR_WIDTHS = {
        278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278,
        556, 556, 556, 556, 556, 556, 556, 556, 556, 556, 278, 278, 584, 584, 584, 556,
        1015, 667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667, 556, 833, 722, 778,
        667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278, 278, 278, 469, 556,
        333, 556, 556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556,
        556, 556, 333, 500, 278, 556, 500, 722, 500, 500, 500, 334, 260, 334, 584, 350,
        556, 350, 222, 556, 333, 1000, 556, 556, 333, 1000, 667, 333, 1000, 350, 611, 350,
        350, 222, 222, 333, 333, 350, 556, 1000, 333, 1000, 500, 333, 944, 350, 500, 667,
        278, 333, 556, 556, 556, 556, 260, 556, 333, 737, 370, 556, 584, 333, 737, 333,
        400, 584, 333, 333, 333, 556, 537, 278, 333, 333, 365, 556, 834, 834, 834, 611,
        667, 667, 667, 667, 667, 667, 1000, 722, 667, 667, 667, 667, 278, 278, 278, 278,
        722, 722, 778, 778, 778, 778, 778, 584, 778, 722, 722, 722, 722, 667, 667, 611,
        556, 556, 556, 556, 556, 556, 889, 500, 556, 556, 556, 556, 278, 278, 278, 278,
        556, 556, 556, 556, 556, 556, 556, 584, 611, 556, 556, 556, 556, 500, 556, 500
    };
    private static final int[] BOLD_WIDTHS = {
        278, 333, 474, 556, 556, 889, 722, 238, 333, 333, 389, 584, 278, 333, 278, 278,
        556, 556, 556, 556, 556, 556, 556, 556, 556, 556, 333, 333, 584, 584, 584, 611,
        975, 722, 722, 722, 722, 667, 611, 778, 722, 278, 556, 722, 611, 833, 722, 778,
        667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 333, 278, 333, 584, 556,
        333, 556, 611, 556, 611, 556, 333, 611, 611, 278, 278, 556, 278, 889, 611, 611,
        611, 611, 389, 556, 333, 611, 556, 778, 556, 556, 500, 389, 280, 389, 584, 350,
        556, 350, 278, 556, 500, 1000, 556, 556, 333, 1000, 667, 333, 1000, 350, 611, 350,
        350, 278, 278, 500, 500, 350, 556, 1000, 333, 1000, 556, 333, 944, 350, 500, 667,
        278, 333, 556, 556, 556, 556, 280, 556, 333, 737, 370, 556, 584, 333, 737, 333,
        400, 584, 333, 333, 333, 611, 556, 278, 333, 333, 365, 556, 834, 834, 834, 611,
        722, 722, 722, 722, 722, 722, 1000, 722, 667, 667, 667, 667, 278, 278, 278, 278,
        722, 722, 778, 778, 778, 778, 778, 584, 778, 722, 722, 722, 722, 667, 667, 611,
        556, 556, 556, 556, 556, 556, 889, 556, 556, 556, 556, 556, 278, 278, 278, 278,
        611, 611, 611, 611, 611, 611, 611, 584, 611, 611, 611, 611, 611, 556, 611, 556
    };

    public byte[] generate(RecetaResumen receta, ClinicaResumen clinica) {
        if (receta == null) throw new IllegalArgumentException("La receta es obligatoria.");
        if (clinica == null) throw new IllegalArgumentException("La clínica es obligatoria.");
        Layout layout = new Layout(receta, clinica);
        layout.page();
        layout.section("PACIENTE Y PROFESIONAL EMISOR");
        layout.field("Paciente", receta.paciente());
        layout.field("Odontólogo", receta.odontologoEmisor());
        layout.field("Colegiatura", receta.colegiaturaEmisor());
        if (receta.estructurada()) {
            int order = 0;
            for (RecetaMedicamento m : receta.detalle()) {
                layout.section("MEDICAMENTO " + (++order));
                layout.field("Nombre", m.nombre());
                layout.field("Concentración", m.concentracion());
                layout.field("Presentación", m.presentacion());
                layout.field("Dosis", m.dosis());
                layout.field("Vía de administración", m.viaAdministracion());
                layout.field("Frecuencia", m.frecuencia());
                layout.field("Duración", m.duracion());
                layout.field("Cantidad total", m.cantidadTotal());
                if (!blank(m.indicaciones())) layout.field("Indicaciones específicas", m.indicaciones());
            }
            layout.section("INDICACIONES GENERALES");
            layout.finalParagraph(orDash(receta.indicaciones()));
        } else {
            // El texto histórico se muestra sin convertirlo a una posología inventada.
            layout.section("MEDICAMENTOS");
            layout.paragraph(orDash(receta.medicamentos()));
            layout.section("INDICACIONES");
            layout.finalParagraph(orDash(receta.indicaciones()));
        }
        layout.signature();
        return buildPdf(layout.finish());
    }

    private static final class Layout {
        private final RecetaResumen recipe;
        private final ClinicaResumen clinic;
        private final List<StringBuilder> pages = new ArrayList<>();
        private StringBuilder out;
        private int y;
        private String activeSection = "";

        Layout(RecetaResumen recipe, ClinicaResumen clinic) {
            this.recipe = recipe;
            this.clinic = clinic;
        }

        void page() {
            out = new StringBuilder();
            pages.add(out);
            // Repetir identificación institucional y de la receta en cada página.
            out.append("0.97 0.99 1 rg\n40 754 515 54 re f\n");
            out.append(ACCENT);
            text(out, true, 13, LEFT, 790, "RECETA MÉDICA");
            out.append(BODY);
            text(out, false, 10, LEFT, 771, "Receta N.° " + recipe.idReceta());
            text(out, false, 10, 320, 771, "Fecha: " + safe(recipe.fecha()));
            y = 737;
            for (String line : wrap(orDash(clinic.nombre()), 13, true, 485)) {
                text(out, true, 13, LEFT, y, line); y -= 16;
            }
            for (String line : wrap(clinicLine(clinic), 9, false, 485)) {
                text(out, false, 9, LEFT, y, line); y -= 13;
            }
            // Los datos de la clínica en el esquema tienen longitudes acotadas.
            if (y < 230) throw new IllegalStateException("Datos institucionales demasiado extensos para el encabezado.");
            out.append("0.70 0.82 0.87 RG\n1 w\n40 ").append(y).append(" m 555 ").append(y).append(" l S\n");
            y -= 23;
            if (!activeSection.isEmpty()) heading(activeSection + " (continuación)");
        }

        void ensure(int height) {
            if (y - height < BOTTOM) page();
        }

        void section(String title) {
            activeSection = "";
            ensure(62);
            activeSection = title;
            heading(title);
        }

        void heading(String title) {
            out.append("0.94 0.97 0.98 rg\n55 ").append(y - 7).append(" 485 22 re f\n");
            out.append(ACCENT);
            text(out, true, 10, LEFT + 9, y, title);
            y -= 27;
        }

        void field(String label, String value) {
            // Mantener la etiqueta junto al dato y usar líneas compactas.
            ensure(30);
            paragraph(label + ": " + orDash(value));
        }

        void paragraph(String value) {
            paragraph(value, false);
        }

        void finalParagraph(String value) {
            paragraph(value, true);
        }

        private void paragraph(String value, boolean last) {
            List<String> lines = wrap(value, 10, false, 470);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                // Reservar espacio para la firma junto a la última indicación.
                ensure(last && i == lines.size() - 1 ? 54 : 14);
                out.append(BODY);
                text(out, false, 10, LEFT + 9, y, line);
                y -= 14;
            }
            y -= 4;
        }

        void signature() {
            activeSection = "";
            ensure(36);
            y -= 20;
            out.append("0.35 0.42 0.46 RG\n0.8 w\n190 ").append(y).append(" m 405 ").append(y).append(" l S\n");
            out.append(BODY);
            text(out, false, 9, 246, y - 15, "Firma y sello del profesional");
        }

        List<String> finish() {
            List<String> content = new ArrayList<>();
            for (int i = 0; i < pages.size(); i++) {
                StringBuilder p = pages.get(i);
                p.append("0.82 0.88 0.91 RG\n0.8 w\n40 70 m 555 70 l S\n");
                p.append("0.35 0.42 0.46 rg\n");
                text(p, false, 8, LEFT, 54, "Receta médica generada electrónicamente.");
                text(p, false, 8, 455, 54, "Página " + (i + 1) + " de " + pages.size());
                content.add(p.toString());
            }
            return content;
        }
    }

    private static String clinicLine(ClinicaResumen clinic) {
        List<String> parts = new ArrayList<>();
        if (!blank(clinic.ruc())) parts.add("RUC " + clinic.ruc().trim());
        if (!blank(clinic.direccion())) parts.add(clinic.direccion().trim());
        if (!blank(clinic.telefono())) parts.add("Tel. " + clinic.telefono().trim());
        return String.join("  ·  ", parts);
    }

    private static List<String> wrap(String value, int size, boolean bold, int width) {
        List<String> result = new ArrayList<>();
        // Cortar por puntos de código evita partir caracteres suplementarios.
        for (String raw : safe(value).replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ').split("\n", -1)) {
            String line = raw;
            while (measure(line, size, bold) > width) {
                int low = 1, high = line.codePointCount(0, line.length());
                while (low < high) {
                    int middle = (low + high + 1) / 2;
                    if (measure(line.substring(0, line.offsetByCodePoints(0, middle)), size, bold) <= width) low = middle;
                    else high = middle - 1;
                }
                int boundary = line.offsetByCodePoints(0, low);
                int space = line.lastIndexOf(' ', boundary);
                int cut = space > 0 ? space : boundary;
                result.add(line.substring(0, cut));
                line = line.substring(cut);
                if (space > 0 && line.startsWith(" ")) line = line.substring(1);
            }
            result.add(line);
        }
        return result;
    }

    private static double measure(String line, int size, boolean bold) {
        if (WIN_ANSI.newEncoder().canEncode(line)) {
            int[] widths = bold ? BOLD_WIDTHS : REGULAR_WIDTHS;
            long total = 0;
            for (byte b : line.getBytes(WIN_ANSI)) {
                int code = Byte.toUnsignedInt(b);
                total += code >= 32 ? widths[code - 32] : 1000;
            }
            return total * size / 1000.0;
        }
        Font font = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
        return font.getStringBounds(line, FONT_CONTEXT).getWidth();
    }

    private static void text(StringBuilder out, boolean bold, int size, int x, int y, String value) {
        String v = safe(value).replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
        if (v.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalStateException("La receta contiene un carácter de control que no se puede imprimir.");
        }
        if (WIN_ANSI.newEncoder().canEncode(v)) {
            out.append("BT\n/").append(bold ? "F2" : "F1").append(' ').append(size).append(" Tf\n")
                .append(x).append(' ').append(y).append(" Td\n(")
                .append(v.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)"))
                .append(") Tj\nET\n");
            return;
        }
        // WinAnsi no cubre todos los símbolos clínicos (por ejemplo μ, ≤, ≥).
        // Dibujar los glifos disponibles en Java y conservar el texto Unicode para extracción.
        Font font = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
        if (font.canDisplayUpTo(v) != -1) {
            throw new IllegalStateException("El servidor no dispone de una fuente para un carácter de la receta.");
        }
        out.append("/Span << /ActualText <FEFF").append(HexFormat.of().formatHex(v.getBytes(StandardCharsets.UTF_16BE)))
            .append("> >> BDC\nq\nBT /F1 ").append(size).append(" Tf 3 Tr ")
            .append(x).append(' ').append(y).append(" Td (X) Tj ET\nQ\nq\n1 0 0 -1 ")
            .append(x).append(' ').append(y).append(" cm\n");
        PathIterator path = font.layoutGlyphVector(FONT_CONTEXT, v.toCharArray(), 0, v.length(), Font.LAYOUT_LEFT_TO_RIGHT)
            .getOutline().getPathIterator(null, 0.15);
        double[] coords = new double[6];
        while (!path.isDone()) {
            int type = path.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
                out.append(String.format(Locale.ROOT, "%.3f %.3f %s\n", coords[0], coords[1], type == PathIterator.SEG_MOVETO ? "m" : "l"));
            } else if (type == PathIterator.SEG_CLOSE) out.append("h\n");
            path.next();
        }
        out.append("f\nQ\nEMC\n");
    }

    private static byte[] buildPdf(List<String> pages) {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        write(pdf, "%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n");
        object(pdf, offsets, 1, "<< /Type /Catalog /Pages 2 0 R >>");
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(5 + i * 2).append(" 0 R ");
        object(pdf, offsets, 2, "<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>");
        object(pdf, offsets, 3, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
        object(pdf, offsets, 4, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");
        for (int i = 0; i < pages.size(); i++) {
            int page = 5 + i * 2;
            object(pdf, offsets, page, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents " + (page + 1) + " 0 R >>");
            byte[] content = pages.get(i).getBytes(WIN_ANSI);
            offsets.add(pdf.size());
            write(pdf, (page + 1) + " 0 obj\n<< /Length " + content.length + " >>\nstream\n");
            pdf.writeBytes(content);
            write(pdf, "\nendstream\nendobj\n");
        }
        int xref = pdf.size();
        int size = offsets.size() + 1;
        write(pdf, "xref\n0 " + size + "\n0000000000 65535 f \n");
        for (int offset : offsets) write(pdf, String.format(Locale.ROOT, "%010d 00000 n \n", offset));
        write(pdf, "trailer\n<< /Size " + size + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return pdf.toByteArray();
    }

    private static void object(ByteArrayOutputStream pdf, List<Integer> offsets, int id, String body) {
        offsets.add(pdf.size());
        write(pdf, id + " 0 obj\n" + body + "\nendobj\n");
    }

    private static void write(ByteArrayOutputStream pdf, String value) {
        pdf.writeBytes(value.getBytes(StandardCharsets.ISO_8859_1));
    }
    private static boolean blank(String v) { return v == null || v.isBlank(); }
    private static String safe(String v) { return v == null ? "" : v; }
    private static String orDash(String v) { return blank(v) ? "-" : v; }
}
