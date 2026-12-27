package com.studenttimemanage.reward.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

/** 奖励商品数据访问。family_id 为隔离边界。 */
@Repository
public class GoodsRepository {

    private final JdbcTemplate jdbcTemplate;

    public GoodsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertGoods(GoodsRow row) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO reward_goods (family_id, name, goods_desc, icon_url, cost_points, stock_type, "
                            + "stock_total, stock_remaining, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    PreparedStatement.RETURN_GENERATED_KEYS);
            ps.setLong(1, row.familyId());
            ps.setString(2, row.name());
            ps.setString(3, row.goodsDesc());
            ps.setString(4, row.iconUrl());
            ps.setInt(5, row.costPoints());
            ps.setInt(6, row.stockType());
            ps.setObject(7, row.stockTotal());
            ps.setObject(8, row.stockRemaining());
            ps.setInt(9, row.status());
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public Optional<GoodsRow> findGoods(long id, long familyId) {
        return jdbcTemplate.query(
                "SELECT * FROM reward_goods WHERE id = ? AND family_id = ? AND is_deleted = 0",
                (rs, n) -> map(rs), id, familyId).stream().findFirst();
    }

    public List<GoodsRow> listGoods(long familyId, boolean onlyOnShelf) {
        String sql = "SELECT * FROM reward_goods WHERE family_id = ? AND is_deleted = 0";
        if (onlyOnShelf) {
            sql += " AND status = 0";
        }
        return jdbcTemplate.query(sql + " ORDER BY id DESC", (rs, n) -> map(rs), familyId);
    }

    public void updateGoods(GoodsRow row) {
        jdbcTemplate.update(
                "UPDATE reward_goods SET name = ?, goods_desc = ?, icon_url = ?, cost_points = ?, stock_type = ?, "
                        + "stock_total = ?, stock_remaining = ?, status = ? WHERE id = ? AND family_id = ?",
                row.name(), row.goodsDesc(), row.iconUrl(), row.costPoints(), row.stockType(),
                row.stockTotal(), row.stockRemaining(), row.status(), row.id(), row.familyId());
    }

    public void updateStatus(long id, long familyId, int status) {
        jdbcTemplate.update("UPDATE reward_goods SET status = ? WHERE id = ? AND family_id = ?", status, id, familyId);
    }

    public void deductStock(long id, int remaining) {
        jdbcTemplate.update("UPDATE reward_goods SET stock_remaining = ? WHERE id = ?", remaining, id);
    }

    public void restoreStock(long id, int remaining) {
        jdbcTemplate.update("UPDATE reward_goods SET stock_remaining = ? WHERE id = ?", remaining, id);
    }

    private GoodsRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new GoodsRow(rs.getLong("id"), rs.getLong("family_id"), rs.getString("name"),
                rs.getString("goods_desc"), rs.getString("icon_url"), rs.getInt("cost_points"), rs.getInt("stock_type"),
                (Integer) rs.getObject("stock_total"), (Integer) rs.getObject("stock_remaining"), rs.getInt("status"));
    }

    public record GoodsRow(Long id, Long familyId, String name, String goodsDesc, String iconUrl, int costPoints,
                           int stockType, Integer stockTotal, Integer stockRemaining, int status) {
    }
}
