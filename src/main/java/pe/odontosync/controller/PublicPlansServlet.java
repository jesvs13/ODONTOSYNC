package pe.odontosync.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.security.AppLog;

/** Public commercial catalog. No session, credentials, customer or clinical data. */
@WebServlet("/api/public/planes")
public final class PublicPlansServlet extends HttpServlet {
    record Plan(long id, String name, BigDecimal price, int dentistLimit, String description,int adminLimit,int receptionistLimit,int features) {
        Plan(long id,String name,BigDecimal price,int dentistLimit,String description){this(id,name,price,dentistLimit,description,1,1,31);}
    }

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        // Deliberately public information; no Access-Control-Allow-Credentials.
        res.setHeader("Access-Control-Allow-Origin", "*");
        res.setHeader("Cache-Control", "no-store");
        try {
            res.getWriter().write(json(load()));
        } catch (SQLException ex) {
            AppLog.error("No se pudo consultar el catálogo público", ex);
            res.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            res.getWriter().write("{\"error\":\"catalogo_no_disponible\"}");
        }
    }

    private List<Plan> load() throws SQLException {
        try (var cn = DatabaseConnection.getConnection()) {
            cn.setReadOnly(true);
            try (var ps = cn.prepareStatement("""
                    SELECT id,nombre,precio,limite_odontologos,descripcion,limite_administradores,limite_recepcionistas,prestaciones
                    FROM saas_planes WHERE activo=1 ORDER BY precio,id
                    """)) {
                ps.setQueryTimeout(5);
                try (var rs = ps.executeQuery()) {
                    List<Plan> plans = new ArrayList<>();
                    while (rs.next()) plans.add(new Plan(rs.getLong(1),rs.getString(2),
                        rs.getBigDecimal(3),rs.getInt(4),rs.getString(5),rs.getInt(6),rs.getInt(7),rs.getInt(8)));
                    return plans;
                }
            }
        }
    }

    static String json(List<Plan> plans) {
        StringBuilder out = new StringBuilder("{\"version\":1,\"currency\":\"PEN\",\"plans\":[");
        for (Plan p : plans) {
            if (out.charAt(out.length()-1) != '[') out.append(',');
            out.append("{\"id\":").append(p.id())
                .append(",\"name\":").append(quote(p.name()))
                .append(",\"price\":").append(p.price().toPlainString())
                .append(",\"dentistLimit\":").append(p.dentistLimit())
                .append(",\"adminLimit\":").append(p.adminLimit())
                .append(",\"receptionistLimit\":").append(p.receptionistLimit())
                .append(",\"features\":").append(p.features())
                .append(",\"description\":").append(quote(p.description())).append('}');
        }
        return out.append("]}").toString();
    }

    static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i=0;i<value.length();i++) {
            char c=value.charAt(i);
            if(c=='"' || c=='\\') out.append('\\').append(c);
            else if(c<32 || c=='<' || c=='>' || c=='&' || c=='\u2028' || c=='\u2029')
                out.append(String.format(Locale.ROOT,"\\u%04x",(int)c));
            else out.append(c);
        }
        return out.append('"').toString();
    }
}
