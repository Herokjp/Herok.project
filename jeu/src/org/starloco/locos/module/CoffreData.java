package org.starloco.locos.module;

import com.zaxxer.hikari.HikariDataSource;
import org.starloco.locos.client.Player;
import org.starloco.locos.database.data.FunctionDAO;
import org.starloco.locos.object.GameObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;

/**
 * Table module_coffre (meme base que world_players et world_objects) : un depot ou un retrait est UNE transaction,
 * le coffre et le sac changent ensemble ou pas du tout.
 */
public final class CoffreData extends FunctionDAO<CoffrePartage> {

    public CoffreData(HikariDataSource dataSource) {
        super(dataSource, "module_coffre");
    }

    /** Coffre lu en base, ou null si la table manque ou ne peut pas etre lue (jamais un coffre vide « au cas ou »). */
    @Override
    public CoffrePartage load(int id) {
        try {
            return getData("SELECT `kamas`, `objets` FROM " + getTableName() + " WHERE `id` = " + id, result ->
                    result.next() ? new CoffrePartage(id, result.getLong("kamas"), result.getString("objets")) : null);
        } catch (SQLException e) {
            sendError(e);
            return null;
        }
    }

    /**
     * @param quantities nouvelles quantites des piles touchees
     * @param merged     pile videe dans une autre (sa ligne disparait), ou null
     */
    boolean commit(int id, long chestKamas, String chestObjects, Player player, long kamas, String objects,
                   Map<GameObject, Integer> quantities, GameObject merged) {
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement p = connection.prepareStatement("UPDATE " + getTableName() + " SET `kamas` = ?, `objets` = ? WHERE `id` = ?")) {
                    p.setLong(1, chestKamas);
                    p.setString(2, chestObjects);
                    p.setInt(3, id);
                    one(p);
                }
                try (PreparedStatement p = connection.prepareStatement("UPDATE `world_players` SET `kamas` = ?, `objets` = ? WHERE `id` = ?")) {
                    p.setLong(1, kamas);
                    p.setString(2, objects);
                    p.setInt(3, player.getId());
                    one(p);
                }
                try (PreparedStatement p = connection.prepareStatement("UPDATE `world_objects` SET `quantity` = ? WHERE `id` = ?")) {
                    for (Map.Entry<GameObject, Integer> line : quantities.entrySet()) {
                        p.setInt(1, line.getValue());
                        p.setInt(2, line.getKey().getGuid());
                        one(p);
                    }
                }
                if (merged != null) try (PreparedStatement p = connection.prepareStatement("DELETE FROM `world_objects` WHERE `id` = ?")) {
                    p.setInt(1, merged.getGuid());
                    one(p);
                }
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException | RuntimeException e) {
            sendError(e);
            return false;
        }
    }

    private static void one(PreparedStatement p) throws SQLException {
        if (p.executeUpdate() != 1) throw new SQLException("coffre partage : ligne absente");
    }

    @Override
    public void loadFully() {
    }

    @Override
    public boolean insert(CoffrePartage entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void delete(CoffrePartage entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void update(CoffrePartage entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Class<?> getReferencedClass() {
        return CoffreData.class;
    }
}
