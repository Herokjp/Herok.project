package org.starloco.locos.module;

import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.kernel.Main;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Tables propres aux modules, dans la base du jeu. Elles sont creees si elles manquent (memes ordres que les
 * scripts SQL livres) ; aucune table existante n'est touchee. Si une table n'est pas utilisable, les methodes
 * renvoient null ou false et le module ne fait rien.
 */
final class Base {
    private Base() {
    }

    static boolean create(String sql) {
        try (Connection connection = DatabaseManager.gameConnection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
            return true;
        } catch (SQLException | RuntimeException e) {
            Main.logger.error("Module : table indisponible", e);
            return false;
        }
    }

    /** Lignes lues, chacune en colonnes texte ; null si la lecture echoue. */
    static List<String[]> read(String sql, Object... values) {
        try (Connection connection = DatabaseManager.gameConnection(); PreparedStatement statement = prepare(connection, sql, values);
             ResultSet result = statement.executeQuery()) {
            List<String[]> rows = new ArrayList<>();
            int columns = result.getMetaData().getColumnCount();
            while (result.next()) {
                String[] row = new String[columns];
                for (int i = 0; i < columns; i++) row[i] = result.getString(i + 1);
                rows.add(row);
            }
            return rows;
        } catch (SQLException | RuntimeException e) {
            Main.logger.error("Module : lecture impossible", e);
            return null;
        }
    }

    static boolean write(String sql, Object... values) {
        try (Connection connection = DatabaseManager.gameConnection(); PreparedStatement statement = prepare(connection, sql, values)) {
            statement.executeUpdate();
            return true;
        } catch (SQLException | RuntimeException e) {
            Main.logger.error("Module : ecriture impossible", e);
            return false;
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
        return statement;
    }
}
