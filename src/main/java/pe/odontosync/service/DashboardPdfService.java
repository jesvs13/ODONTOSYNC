package pe.odontosync.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import pe.odontosync.model.DashboardReport;
import pe.odontosync.model.DashboardReport.Table;

/** Paginates a report, with repeated institutional headings and vector bar charts. */
public final class DashboardPdfService {
    public byte[] generate(DashboardReport report) {
        Layout layout = new Layout(report);
        layout.page();
        for (Table table : report.tables()) layout.table(table);
        return RecetaPdfService.buildPdf(layout.pages);
    }
    private static final class Layout {
        private final DashboardReport report;
        private final List<String> pages = new ArrayList<>();
        private StringBuilder out;
        private int y;
        Layout(DashboardReport report) { this.report=report; }
        void page() {
            out = new StringBuilder();
            out.append("0.05 0.24 0.38 rg\n40 770 515 42 re f\n1 1 1 rg\n");
            text(true, 17, 53, 786, report.title());
            y=748;
            for (String line : RecetaPdfService.wrap(report.clinic(), 13, true, 495)) {
                ink(); text(true,13,50,y,line); y-=16;
            }
            for (String line : RecetaPdfService.wrap("RUC: " + report.ruc() + "  |  Generado: " + report.generated(), 9, false, 495)) {
                ink(); text(false,9,50,y,line); y-=13;
            }
            for (String line : RecetaPdfService.wrap("Período: " + report.period() + "  |  Odontólogo: " + report.dentist(), 9, false, 495)) {
                ink(); text(false,9,50,y,line); y-=13;
            }
            y-=13;
            out.append("0.75 0.83 0.88 RG\n50 48 m 545 48 l S\n");
            ink(); text(false,9,50,33,"Reporte de gestión · OdontoSync");
            text(false,9,488,33,"Página " + (pages.size()+1));
            // Keep a reference to the mutable current page until its contents are finalized.
            if (current != null) pages.set(pages.size()-1,current.toString());
            current=out; pages.add("");
        }
        private StringBuilder current;
        void table(Table table) {
            if (y < 145) page();
            heading(table,false);
            double max = table.chart() ? table.rows().stream().mapToDouble(r -> ((Number)r.get(1)).doubleValue()).max().orElse(0) : 0;
            if (table.rows().isEmpty()) { ink(); text(false,10,58,y,"Sin registros"); y-=25; }
            int index=0;
            for (var row : table.rows()) {
                List<List<String>> wrapped = new ArrayList<>();
                int[] widths=widths(table); int lines=1;
                for(int c=0;c<row.size();c++) {
                    Object value=row.get(c);
                    List<String> parts=RecetaPdfService.wrap(format(value,table,c,row),10,false,widths[c]-14);
                    wrapped.add(parts); lines=Math.max(lines,parts.size());
                }
                int height=Math.max(25,lines*13+10);
                if (y-height<63) { page(); heading(table,true); }
                if (index++%2==0) out.append("0.96 0.98 0.99 rg\n50 ").append(y-height+5).append(" 495 ").append(height).append(" re f\n");
                if(table.chart() && max>0) {
                    double fraction=Math.max(0,((Number)row.get(1)).doubleValue()/max);
                    out.append("0.78 0.90 0.94 rg\n300 ").append(y-15).append(' ').append(String.format(Locale.ROOT,"%.2f",125*fraction)).append(" 6 re f\n");
                }
                ink();
                for(int c=0;c<wrapped.size();c++) {
                    int yy=y-10;
                    for(String line:wrapped.get(c)) {text(false,10,columnX(table,c),yy,line); yy-=13;}
                }
                y-=height;
            }
            y-=15;
            pages.set(pages.size()-1,out.toString());
        }
        int[] widths(Table table) { return table.headers().size()==4 ? new int[]{235,90,85,85}:table.chart()?new int[]{230,105}:new int[]{310,185}; }
        int columnX(Table table,int col) {
            if (table.chart()) return col==0?58:440;
            int x=58; for(int i=0;i<col;i++) x+=widths(table)[i]; return x;
        }
        void heading(Table table, boolean continuation) {
            ink(); text(true,12,50,y,table.name()+(continuation?" (continuación)":"")); y-=22;
            out.append("0.88 0.93 0.96 rg\n50 ").append(y-7).append(" 495 21 re f\n");
            ink();
            for(int i=0;i<table.headers().size();i++){text(true,10,columnX(table,i),y,table.headers().get(i));}
            y-=17;
        }
        String format(Object v,Table table,int col,List<Object> row) {
            if(v instanceof Number) {
                boolean money=table.headers().get(col).contains("S/") || (table.name().startsWith("Indicadores") && row.get(0).toString().contains("S/"));
                if(money) return "S/ " + String.format(Locale.US,"%,.2f",((Number)v).doubleValue());
                return v instanceof BigDecimal d ? d.toPlainString():v.toString();
            }
            return String.valueOf(v);
        }
        void ink(){out.append("0.10 0.20 0.29 rg\n");}
        void text(boolean bold,int size,int x,int yy,String value){RecetaPdfService.text(out,bold,size,x,yy,value);}
    }
}
