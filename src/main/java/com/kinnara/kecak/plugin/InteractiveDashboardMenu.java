package com.kinnara.kecak.plugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.joget.apps.app.service.AppUtil;
import org.joget.apps.userview.model.UserviewMenu;
import org.joget.commons.util.LogUtil;
import org.joget.plugin.base.PluginManager;
import org.joget.workflow.model.service.WorkflowUserManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class InteractiveDashboardMenu extends UserviewMenu {

    @Override
    public String getName() {
        return "Kinnara Interactive Dashboard";
    }

    @Override
    public String getVersion() {
        return "2.0.0";
    }

    @Override
    public String getDescription() {
        return "Dashboard LOS Kinnara Finance (User, Branch Manager, Admin)";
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

    private Set<String> getAvailableColumns(ResultSet rs) throws Exception {
        Set<String> cols = new HashSet<>();
        ResultSetMetaData meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            cols.add(meta.getColumnLabel(i).toLowerCase());
        }
        return cols;
    }

    private String getFirstNonEmpty(ResultSet rs, Set<String> availableCols, String... candidates) throws Exception {
        for (String col : candidates) {
            if (availableCols.contains(col.toLowerCase())) {
                String val = rs.getString(col);
                if (val != null && !val.trim().isEmpty()) {
                    return val.trim();
                }
            }
        }
        return "-";
    }

    @Override
    public String getRenderPage() {
        PluginManager pluginManager = (PluginManager) AppUtil.getApplicationContext().getBean("pluginManager");
        WorkflowUserManager wum = (WorkflowUserManager) AppUtil.getApplicationContext().getBean("workflowUserManager");
        String currentUsername = wum.getCurrentUsername();

        Map<String, Object> dataModel = new HashMap<>();

        String mode = getPropertyString("dashboardMode");
        if (mode == null || mode.isEmpty()) mode = "USER";

        String tableName = getPropertyString("tableName");
        String branchTable = getPropertyString("branchTableName");
        String colNominal = getPropertyString("colNominal");
        String colTenor = getPropertyString("colTenor");
        String colBranch = getPropertyString("colBranch");
        String colStatus = getPropertyString("colStatus");

        // KPI Variables
        double kpiTotalPinjaman = 0;
        double kpiSisaPinjaman = 0;
        int kpiTotalTenor = 0;
        int kpiJumlahAplikasi = 0;
        int kpiTotalSemuaAplikasi = 0; // [DIKEMBALIKAN] Total keseluruhan aplikasi (semua status)

        JSONArray chartData = new JSONArray();
        JSONArray tableData = new JSONArray();

        String[] noAplikasiCandidates = {
            "c_no_aplikasi", "c_noaplikasi", "c_nomor_aplikasi", "c_application_no",
            "c_no_kontrak", "c_nokontrak", "c_kode_aplikasi", "id"
        };
        String[] namaPemohonCandidates = {
            "c_nama_pemohon", "c_namapemohon", "c_nama_nasabah", "c_namanasabah",
            "c_nama_lengkap", "c_namalengkap", "c_nama_debitur", "c_nama", "c_full_name", "createdBy"
        };

        DataSource ds = (DataSource) AppUtil.getApplicationContext().getBean("setupDataSource");
        try (Connection con = ds.getConnection()) {

            // =========================================================================
            // MODE 1: CURRENT USER (Hanya Status APPROVED)
            // =========================================================================
            if ("USER".equalsIgnoreCase(mode)) {
                String sqlUser = "SELECT *, " +
                    "CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2)) AS plafon, " +
                    "CAST(NULLIF(" + colTenor + ", '') AS UNSIGNED) AS tenor_calc, " +
                    "LEAST(TIMESTAMPDIFF(MONTH, dateModified, CURDATE()), CAST(NULLIF(" + colTenor + ", '') AS UNSIGNED)) AS bulan_berjalan, " +
                    "GREATEST(CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2)) - (" +
                    "  LEAST(TIMESTAMPDIFF(MONTH, dateModified, CURDATE()), CAST(NULLIF(" + colTenor + ", '') AS UNSIGNED)) * " +
                    "  (CAST(NULLIF(" + colNominal + ", '') AS DECIMAL(15,2)) / NULLIF(CAST(NULLIF(" + colTenor + ", '') AS UNSIGNED), 0))" +
                    "), 0) AS sisa_pinjaman " +
                    "FROM " + tableName + " " +
                    "WHERE UPPER(TRIM(" + colStatus + ")) = 'APPROVED' AND createdBy = ? " +
                    "ORDER BY dateCreated DESC";

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy");
                try (PreparedStatement ps = con.prepareStatement(sqlUser)) {
                    ps.setString(1, currentUsername);
                    try (ResultSet rs = ps.executeQuery()) {
                        Set<String> cols = getAvailableColumns(rs);
                        while (rs.next()) {
                            double plafon = rs.getDouble("plafon");
                            int tenor = rs.getInt("tenor_calc");
                            int bulanBerjalan = rs.getInt("bulan_berjalan");
                            double sisa = rs.getDouble("sisa_pinjaman");

                            kpiTotalPinjaman += plafon;
                            kpiSisaPinjaman += sisa;
                            kpiTotalTenor += tenor;
                            kpiJumlahAplikasi++;

                            String noAppStr = getFirstNonEmpty(rs, cols, noAplikasiCandidates);

                            JSONObject row = new JSONObject();
                            row.put("no_aplikasi", noAppStr);
                            row.put("tanggal", rs.getTimestamp("dateModified") != null ? sdf.format(rs.getTimestamp("dateModified")) : "-");
                            row.put("plafon", plafon);
                            row.put("tenor", tenor);
                            row.put("bulan_berjalan", bulanBerjalan);
                            row.put("sisa_pinjaman", sisa);
                            tableData.put(row);

                            JSONObject chartItem = new JSONObject();
                            chartItem.put("label", "Kontrak #" + noAppStr.substring(0, Math.min(10, noAppStr.length())));
                            chartItem.put("total", plafon);
                            chartItem.put("sisa", sisa);
                            chartData.put(chartItem);
                        }
                    }
                }
            }

            // =========================================================================
            // MODE 2: BRANCH MANAGER (Data Utama APPROVED + Total Semua Aplikasi Cabang)
            // =========================================================================
            else if ("BRANCH_MANAGER".equalsIgnoreCase(mode)) {
                // 1. Query Agregasi untuk Chart & KPI Approved
                String sqlBMChart = "SELECT " +
                    "DATE_FORMAT(l.dateModified, '%Y-%m') AS periode, " +
                    "DATE_FORMAT(l.dateModified, '%b %Y') AS bulan, " +
                    "b.c_branch_name AS nama_cabang, " +
                    "COUNT(l.id) AS jml_aplikasi, " +
                    "SUM(CAST(NULLIF(l." + colNominal + ", '') AS DECIMAL(15,2))) AS total " +
                    "FROM " + tableName + " l " +
                    "JOIN " + branchTable + " b ON (l." + colBranch + " = b.id OR l." + colBranch + " = b.c_branch_name) " +
                    "WHERE UPPER(TRIM(l." + colStatus + ")) = 'APPROVED' AND b.c_branch_manager = ? " +
                    "GROUP BY DATE_FORMAT(l.dateModified, '%Y-%m'), DATE_FORMAT(l.dateModified, '%b %Y'), b.c_branch_name " +
                    "ORDER BY periode ASC";

                try (PreparedStatement ps = con.prepareStatement(sqlBMChart)) {
                    ps.setString(1, currentUsername);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            double total = rs.getDouble("total");
                            int jml = rs.getInt("jml_aplikasi");

                            kpiTotalPinjaman += total;
                            kpiJumlahAplikasi += jml;

                            JSONObject obj = new JSONObject();
                            obj.put("bulan", rs.getString("bulan"));
                            obj.put("cabang", rs.getString("nama_cabang"));
                            obj.put("total", total);
                            chartData.put(obj);
                        }
                    }
                }

                // 2. [DIKEMBALIKAN] Hitung total keseluruhan aplikasi di cabang milik BM (semua status)
                String sqlBMAllCount = "SELECT COUNT(l.id) AS total_semua " +
                    "FROM " + tableName + " l " +
                    "JOIN " + branchTable + " b ON (l." + colBranch + " = b.id OR l." + colBranch + " = b.c_branch_name) " +
                    "WHERE b.c_branch_manager = ?";
                try (PreparedStatement ps = con.prepareStatement(sqlBMAllCount)) {
                    ps.setString(1, currentUsername);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            kpiTotalSemuaAplikasi = rs.getInt("total_semua");
                        }
                    }
                }

                // 3. Query Rincian Data (Hanya status APPROVED)
                String sqlBMTable = "SELECT l.*, " +
                    "b.c_branch_name AS nama_cabang, " +
                    "CAST(NULLIF(l." + colTenor + ", '') AS UNSIGNED) AS tenor_calc, " +
                    "CAST(NULLIF(l." + colNominal + ", '') AS DECIMAL(15,2)) AS plafon_calc " +
                    "FROM " + tableName + " l " +
                    "JOIN " + branchTable + " b ON (l." + colBranch + " = b.id OR l." + colBranch + " = b.c_branch_name) " +
                    "WHERE UPPER(TRIM(l." + colStatus + ")) = 'APPROVED' AND b.c_branch_manager = ? " +
                    "ORDER BY l.dateModified DESC";

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy");
                try (PreparedStatement ps = con.prepareStatement(sqlBMTable)) {
                    ps.setString(1, currentUsername);
                    try (ResultSet rs = ps.executeQuery()) {
                        Set<String> cols = getAvailableColumns(rs);
                        while (rs.next()) {
                            JSONObject row = new JSONObject();
                            row.put("no_aplikasi", getFirstNonEmpty(rs, cols, noAplikasiCandidates));
                            row.put("tanggal", rs.getTimestamp("dateModified") != null ? sdf.format(rs.getTimestamp("dateModified")) : "-");
                            row.put("cabang", rs.getString("nama_cabang") != null ? rs.getString("nama_cabang") : "-");
                            row.put("nama_pemohon", getFirstNonEmpty(rs, cols, namaPemohonCandidates));
                            row.put("tenor", rs.getInt("tenor_calc"));
                            row.put("plafon", rs.getDouble("plafon_calc"));
                            tableData.put(row);
                        }
                    }
                }
            }

            // =========================================================================
            // MODE 3: ADMIN HO (Data Utama APPROVED + Total Semua Aplikasi Semua Cabang)
            // =========================================================================
            else if ("ADMIN".equalsIgnoreCase(mode)) {
                // 1. Query Agregasi untuk Chart & KPI Approved
                String sqlAdminChart = "SELECT " +
                    "DATE_FORMAT(l.dateModified, '%Y-%m') AS periode, " +
                    "DATE_FORMAT(l.dateModified, '%b %Y') AS bulan, " +
                    "COALESCE(b.c_branch_name, l." + colBranch + ", 'Tanpa Cabang') AS nama_cabang, " +
                    "COUNT(l.id) AS jml_aplikasi, " +
                    "SUM(CAST(NULLIF(l." + colNominal + ", '') AS DECIMAL(15,2))) AS total " +
                    "FROM " + tableName + " l " +
                    "LEFT JOIN " + branchTable + " b ON (l." + colBranch + " = b.id OR l." + colBranch + " = b.c_branch_name) " +
                    "WHERE UPPER(TRIM(l." + colStatus + ")) = 'APPROVED' " +
                    "GROUP BY DATE_FORMAT(l.dateModified, '%Y-%m'), DATE_FORMAT(l.dateModified, '%b %Y'), nama_cabang " +
                    "ORDER BY periode ASC, total DESC";

                try (PreparedStatement ps = con.prepareStatement(sqlAdminChart); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        double total = rs.getDouble("total");
                        int jml = rs.getInt("jml_aplikasi");

                        kpiTotalPinjaman += total;
                        kpiJumlahAplikasi += jml;

                        JSONObject obj = new JSONObject();
                        obj.put("bulan", rs.getString("bulan"));
                        obj.put("cabang", rs.getString("nama_cabang"));
                        obj.put("total", total);
                        chartData.put(obj);
                    }
                }

                // 2. [DIKEMBALIKAN] Hitung total keseluruhan aplikasi di semua cabang (semua status)
                String sqlAdminAllCount = "SELECT COUNT(id) AS total_semua FROM " + tableName;
                try (PreparedStatement ps = con.prepareStatement(sqlAdminAllCount); ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        kpiTotalSemuaAplikasi = rs.getInt("total_semua");
                    }
                }

                // 3. Query Rincian Data (Hanya status APPROVED)
                String sqlAdminTable = "SELECT l.*, " +
                    "COALESCE(b.c_branch_name, l." + colBranch + ", 'Tanpa Cabang') AS nama_cabang, " +
                    "CAST(NULLIF(l." + colTenor + ", '') AS UNSIGNED) AS tenor_calc, " +
                    "CAST(NULLIF(l." + colNominal + ", '') AS DECIMAL(15,2)) AS plafon_calc " +
                    "FROM " + tableName + " l " +
                    "LEFT JOIN " + branchTable + " b ON (l." + colBranch + " = b.id OR l." + colBranch + " = b.c_branch_name) " +
                    "WHERE UPPER(TRIM(l." + colStatus + ")) = 'APPROVED' " +
                    "ORDER BY l.dateModified DESC";

                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy");
                try (PreparedStatement ps = con.prepareStatement(sqlAdminTable); ResultSet rs = ps.executeQuery()) {
                    Set<String> cols = getAvailableColumns(rs);
                    while (rs.next()) {
                        JSONObject row = new JSONObject();
                        row.put("no_aplikasi", getFirstNonEmpty(rs, cols, noAplikasiCandidates));
                        row.put("tanggal", rs.getTimestamp("dateModified") != null ? sdf.format(rs.getTimestamp("dateModified")) : "-");
                        row.put("cabang", rs.getString("nama_cabang") != null ? rs.getString("nama_cabang") : "-");
                        row.put("nama_pemohon", getFirstNonEmpty(rs, cols, namaPemohonCandidates));
                        row.put("tenor", rs.getInt("tenor_calc"));
                        row.put("plafon", rs.getDouble("plafon_calc"));
                        tableData.put(row);
                    }
                }
            }

        } catch (Exception e) {
            LogUtil.error(getClassName(), e, "Error memuat data Kinnara LOS Dashboard");
        }

        dataModel.put("mode", mode);
        dataModel.put("currentUser", currentUsername);
        dataModel.put("kpiTotalPinjaman", kpiTotalPinjaman);
        dataModel.put("kpiSisaPinjaman", kpiSisaPinjaman);
        dataModel.put("kpiTotalTenor", kpiTotalTenor);
        dataModel.put("kpiJumlahAplikasi", kpiJumlahAplikasi);
        dataModel.put("kpiTotalSemuaAplikasi", kpiTotalSemuaAplikasi); // [DIKEMBALIKAN]
        dataModel.put("chartJson", chartData.toString());
        dataModel.put("tableJson", tableData.toString());

        return pluginManager.getPluginFreeMarkerTemplate(dataModel, getClass().getName(), "/templates/dashboard.ftl", null);
    }
}