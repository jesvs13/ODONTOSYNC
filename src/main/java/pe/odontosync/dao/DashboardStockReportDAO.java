package pe.odontosync.dao;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pe.odontosync.config.DatabaseConnection;
import pe.odontosync.model.DashboardReport.Stock;

/** Complete low-stock list, without the 200-row limit of the management screen. */
public final class DashboardStockReportDAO {
    public List<Stock> lowStock(long clinicId) throws SQLException {
        String sql = """
            SELECT nombre, unidad_medida, stock_actual, stock_minimo
            FROM insumos WHERE id_clinica=? AND estado='ACTIVO' AND stock_actual<=stock_minimo
            ORDER BY stock_actual=0 DESC, nombre, id_insumo
            """;
        List<Stock> result = new ArrayList<>();
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(8); statement.setLong(1, clinicId);
            try (var rs = statement.executeQuery()) {
                while (rs.next()) result.add(new Stock(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getBigDecimal(4)));
            }
        }
        return List.copyOf(result);
    }
}
