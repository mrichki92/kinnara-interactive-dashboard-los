package com.kinnara.kecak.plugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.joget.apps.app.service.AppUtil;
import org.joget.apps.userview.model.UserviewMenu;
import org.joget.commons.util.LogUtil;
import org.joget.plugin.base.PluginManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class InteractiveDashboardMenu extends UserviewMenu {

    @Override
    public String getName() {
        return "Kinnara Interactive Dashboard";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getDescription() {
        return "Dashboard interaktif lengkap dengan KPI, Chart, dan Recent Transactions";
    }

    @Override
    public String getLabel() {
        return "Kinnara Interactive Dashboard";
    }

    @Override
    public String getClassName() {
        return getClass().getName();
    }

    @Override
    public String getPropertyOptions() {
        return AppUtil.readPluginResource(getClass().getName(), "/properties/dashboardMenu.json", null, true, null);
    }

    @Override
    public String getCategory() {
        return "Kinnara Custom";
    }

    @Override
    public String getIcon() {
        return "/plugin/org.joget.apps.userview.lib.HtmlPage/images/grid_icon.gif";
    }

    @Override
    public boolean isHomePageSupported() {
        return true;
    }

    @Override
    public String getDecoratedMenu() {
        return null;
    }

    @Override
    public String getRenderPage() {
        PluginManager pluginManager = (PluginManager) AppUtil.getApplicationContext().getBean("pluginManager");
        Map<String, Object> dataModel = new HashMap<>();

        String tableName = getPropertyString("tableName");
        String colNominal = getPropertyString("colNominal");
        String colKategori = getPropertyString("colKategori");
        String colStatus = getPropertyString("colStatus");

        JSONArray monthlyData = new JSONArray();
        JSONArray personData = new JSONArray();
        JSONArray recentData = new JSONArray();
        int pendingCount = 0;

        DataSource ds = (DataSource) AppUtil.getApplicationContext().getBean("setupDataSource");
        try (Connection con = ds.getConnection()) {
            
            // 1. KPI: Total Jumlah Pengajuan (aman tanpa bergantung nama kolom status)
            String sqlCount = "SELECT COUNT(*) as jml FROM " + tableName;
            try (PreparedStatement ps = con.prepareStatement(sqlCount); ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    pendingCount = rs.getInt("jml");
                }
            }

            // 2. Chart Bulanan
            String sqlMonth = "SELECT DATE_FORMAT(dateCreated, '%b') as bulan, SUM(CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2))) as total "
                            + "FROM " + tableName + " WHERE dateCreated IS NOT NULL "
                            + "GROUP BY MONTH(dateCreated), DATE_FORMAT(dateCreated, '%b') ORDER BY MONTH(dateCreated)";
            try (PreparedStatement ps = con.prepareStatement(sqlMonth); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JSONObject obj = new JSONObject();
                    obj.put("bulan", rs.getString("bulan"));
                    obj.put("total", rs.getDouble("total"));
                    monthlyData.put(obj);
                }
            }

            // 3. Donut Chart per Person (Top 6)
            String sqlPerson = "SELECT COALESCE(NULLIF(createdByName, ''), createdBy) as nama, SUM(CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2))) as total "
                             + "FROM " + tableName + " GROUP BY nama ORDER BY total DESC LIMIT 6";
            try (PreparedStatement ps = con.prepareStatement(sqlPerson); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JSONObject obj = new JSONObject();
                    obj.put("nama", rs.getString("nama"));
                    obj.put("total", rs.getDouble("total"));
                    personData.put(obj);
                }
            }

            // 4. Recent Transactions (10 terbaru - kolom kategori & status opsional)
            String selectKategori = (colKategori != null && !colKategori.trim().isEmpty()) ? colKategori : "'Reimbursement'";
            String selectStatus   = (colStatus != null && !colStatus.trim().isEmpty()) ? "COALESCE(NULLIF(" + colStatus + ", ''), 'Submitted')" : "'Submitted'";

            String sqlRecent = "SELECT dateCreated, COALESCE(NULLIF(createdByName, ''), createdBy) as nama, " + selectKategori + " as kategori, "
                             + "CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2)) as nominal, " + selectStatus + " as status "
                             + "FROM " + tableName + " ORDER BY dateCreated DESC LIMIT 10";
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy");
            try (PreparedStatement ps = con.prepareStatement(sqlRecent); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    JSONObject obj = new JSONObject();
                    obj.put("tanggal", rs.getTimestamp("dateCreated") != null ? sdf.format(rs.getTimestamp("dateCreated")) : "-");
                    obj.put("nama", rs.getString("nama"));
                    obj.put("kategori", rs.getString("kategori") != null ? rs.getString("kategori") : "-");
                    obj.put("nominal", rs.getDouble("nominal"));
                    obj.put("status", rs.getString("status"));
                    recentData.put(obj);
                }
            }

        } catch (Exception e) {
            LogUtil.error(getClassName(), e, "Error memuat data Kinnara Interactive Dashboard");
        }

        dataModel.put("pendingCount", pendingCount);
        dataModel.put("monthlyJson", monthlyData.toString());
        dataModel.put("personJson", personData.toString());
        dataModel.put("recentJson", recentData.toString());

        return pluginManager.getPluginFreeMarkerTemplate(dataModel, getClass().getName(), "/templates/dashboard.ftl", null);
    }
}