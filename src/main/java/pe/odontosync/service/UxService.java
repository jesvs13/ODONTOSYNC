package pe.odontosync.service;

import java.sql.SQLException;
import java.time.LocalDate;
import pe.odontosync.Role;
import pe.odontosync.User;
import pe.odontosync.dao.JdbcUxDAO;
import pe.odontosync.model.UxSnapshot;

public final class UxService {
    private final JdbcUxDAO dao = new JdbcUxDAO();
    public UxSnapshot load(User user, LocalDate from, LocalDate to) throws SQLException {
        requireUser(user);
        if (user.role()!=Role.ADMINISTRADOR) throw new IllegalArgumentException("Solo Administración puede consultar estos indicadores.");
        if (from==null || to==null || from.isAfter(to) || from.getYear()<1000 || to.getYear()>9998)
            throw new IllegalArgumentException("Debes indicar un rango de fechas válido.");
        return dao.load(user.clinicId(),from,to);
    }
    public void save(User user, UxSnapshot.Rating rating) throws SQLException {
        requireUser(user); dao.save(user.clinicId(),user.id(),rating);
    }
    private void requireUser(User user) {
        if(user==null || user.id()<=0 || user.clinicId()<=0 || user.role()==null || user.mustChangePassword())
            throw new IllegalArgumentException("Sesión no válida.");
    }
}
