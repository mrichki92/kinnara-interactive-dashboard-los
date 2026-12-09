package com.kinnara.kecak.plugin;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.joget.apps.app.service.AppUtil;
import org.joget.commons.util.LogUtil;
import org.joget.plugin.base.PluginManager;
import org.joget.workflow.model.service.WorkflowUserManager;
import org.json.JSONArray;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;

public class InteractiveDashboardMenuTest {

    private InteractiveDashboardMenu menu;
    private ApplicationContext mockAppContext;
    private PluginManager mockPluginManager;
    private WorkflowUserManager mockWorkflowUserManager;
    private DataSource mockDataSource;
    private Connection mockConnection;

    @Before
    public void setUp() throws Exception {
        menu = new InteractiveDashboardMenu();
        mockAppContext = mock(ApplicationContext.class);
        mockPluginManager = mock(PluginManager.class);
        mockWorkflowUserManager = mock(WorkflowUserManager.class);
        mockDataSource = mock(DataSource.class);
        mockConnection = mock(Connection.class);

        when(mockAppContext.getBean("pluginManager")).thenReturn(mockPluginManager);
        when(mockAppContext.getBean("workflowUserManager")).thenReturn(mockWorkflowUserManager);
        when(mockAppContext.getBean("setupDataSource")).thenReturn(mockDataSource);
        when(mockDataSource.getConnection()).thenReturn(mockConnection);
    }

    @Test
    public void testPluginMetadata() {
        assertEquals("Kinnara Interactive Dashboard", menu.getName());
        assertEquals("2.0.0", menu.getVersion());
        assertEquals("Kinnara Custom", menu.getCategory());
        assertEquals("Kinnara Interactive Dashboard", menu.getLabel());
        assertEquals("com.kinnara.kecak.plugin.InteractiveDashboardMenu", menu.getClassName());
        assertTrue(menu.isHomePageSupported());
        assertNull(menu.getDecoratedMenu());
    }

    private Map<String, Object> createBaseProperties(String mode) {
        Map<String, Object> props = new HashMap<>();
        props.put("dashboardMode", mode);
        props.put("tableName", "app_fd_loan_application");
        props.put("branchTableName", "app_fd_master_branch");
        props.put("colNominal", "c_plafonFieldID");
        props.put("colTenor", "c_tenorFieldID");
        props.put("colBranch", "c_branch_id");
        props.put("colStatus", "c_approvalDecision");
        return props;
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testGetRenderPage_ModeUser_SuksesMemuatPinjamanDanSisa() throws Exception {
        when(mockWorkflowUserManager.getCurrentUsername()).thenReturn("budi_nasabah");

        PreparedStatement psUser = mock(PreparedStatement.class);
        ResultSet rsUser = mock(ResultSet.class);

        when(mockConnection.prepareStatement(anyString())).thenReturn(psUser);
        when(psUser.executeQuery()).thenReturn(rsUser);

        when(rsUser.next()).thenReturn(true, true, false);
        when(rsUser.getString("id")).thenReturn("APP-001", "APP-001", "APP-002", "APP-002");
        when(rsUser.getTimestamp("tgl_approve")).thenReturn(
                Timestamp.valueOf("2026-08-10 10:00:00"),
                Timestamp.valueOf("2026-10-15 14:30:00"));
        when(rsUser.getDouble("plafon")).thenReturn(24000000.0, 12000000.0);
        when(rsUser.getInt("tenor")).thenReturn(12, 6);
        when(rsUser.getInt("bulan_berjalan")).thenReturn(3, 1);
        when(rsUser.getDouble("sisa_pinjaman")).thenReturn(18000000.0, 10000000.0);

        final Map<String, Object> capturedModel = new HashMap<>();
        doAnswer(invocation -> {
            capturedModel.putAll((Map<String, Object>) invocation.getArgument(0));
            return "<html>User Dashboard OK</html>";
        }).when(mockPluginManager).getPluginFreeMarkerTemplate(
                anyMap(), anyString(), eq("/templates/dashboard.ftl"), isNull());

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            menu.setProperties(createBaseProperties("USER"));
            String html = menu.getRenderPage();

            assertEquals("<html>User Dashboard OK</html>", html);
            verify(psUser).setString(1, "budi_nasabah");

            assertEquals("USER", capturedModel.get("mode"));
            assertEquals("budi_nasabah", capturedModel.get("currentUser"));
            assertEquals(36000000.0, (Double) capturedModel.get("kpiTotalPinjaman"), 0.01);
            assertEquals(28000000.0, (Double) capturedModel.get("kpiSisaPinjaman"), 0.01);
            assertEquals(18, capturedModel.get("kpiTotalTenor"));
            assertEquals(2, capturedModel.get("kpiJumlahAplikasi"));

            JSONArray tableJson = new JSONArray(capturedModel.get("tableJson").toString());
            assertEquals(2, tableJson.length());
            assertEquals("APP-001", tableJson.getJSONObject(0).getString("id"));
            assertEquals(18000000.0, tableJson.getJSONObject(0).getDouble("sisa_pinjaman"), 0.01);

            JSONArray chartJson = new JSONArray(capturedModel.get("chartJson").toString());
            assertEquals(2, chartJson.length());
            assertEquals("Kontrak #APP-00", chartJson.getJSONObject(0).getString("label"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testGetRenderPage_ModeBranchManager_SuksesMemuatDataCabang() throws Exception {
        when(mockWorkflowUserManager.getCurrentUsername()).thenReturn("bm_jakarta");

        PreparedStatement psBM = mock(PreparedStatement.class);
        ResultSet rsBM = mock(ResultSet.class);

        when(mockConnection.prepareStatement(anyString())).thenReturn(psBM);
        when(psBM.executeQuery()).thenReturn(rsBM);

        when(rsBM.next()).thenReturn(true, true, false);
        when(rsBM.getString("bulan")).thenReturn("Okt 2026", "Nov 2026");
        when(rsBM.getString("nama_cabang")).thenReturn("Cabang Jakarta Selatan", "Cabang Jakarta Selatan");
        when(rsBM.getInt("jml_aplikasi")).thenReturn(5, 8);
        when(rsBM.getDouble("total")).thenReturn(150000000.0, 240000000.0);

        final Map<String, Object> capturedModel = new HashMap<>();
        doAnswer(invocation -> {
            capturedModel.putAll((Map<String, Object>) invocation.getArgument(0));
            return "<html>BM Dashboard OK</html>";
        }).when(mockPluginManager).getPluginFreeMarkerTemplate(
                anyMap(), anyString(), eq("/templates/dashboard.ftl"), isNull());

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            menu.setProperties(createBaseProperties("BRANCH_MANAGER"));
            String html = menu.getRenderPage();

            assertEquals("<html>BM Dashboard OK</html>", html);
            verify(psBM).setString(1, "bm_jakarta");

            assertEquals("BRANCH_MANAGER", capturedModel.get("mode"));
            assertEquals(390000000.0, (Double) capturedModel.get("kpiTotalPinjaman"), 0.01);
            assertEquals(13, capturedModel.get("kpiJumlahAplikasi"));

            JSONArray chartJson = new JSONArray(capturedModel.get("chartJson").toString());
            assertEquals(2, chartJson.length());
            assertEquals("Cabang Jakarta Selatan", chartJson.getJSONObject(0).getString("cabang"));
            assertEquals(240000000.0, chartJson.getJSONObject(1).getDouble("total"), 0.01);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testGetRenderPage_ModeAdmin_SuksesMemuatSemuaCabangPerBulan() throws Exception {
        when(mockWorkflowUserManager.getCurrentUsername()).thenReturn("admin");

        PreparedStatement psAdmin = mock(PreparedStatement.class);
        ResultSet rsAdmin = mock(ResultSet.class);

        when(mockConnection.prepareStatement(anyString())).thenReturn(psAdmin);
        when(psAdmin.executeQuery()).thenReturn(rsAdmin);

        when(rsAdmin.next()).thenReturn(true, true, false);
        when(rsAdmin.getString("bulan")).thenReturn("Nov 2026", "Nov 2026");
        when(rsAdmin.getString("nama_cabang")).thenReturn("Cabang Jakarta", "Cabang Bandung");
        when(rsAdmin.getInt("jml_aplikasi")).thenReturn(10, 6);
        when(rsAdmin.getDouble("total")).thenReturn(500000000.0, 300000000.0);

        final Map<String, Object> capturedModel = new HashMap<>();
        doAnswer(invocation -> {
            capturedModel.putAll((Map<String, Object>) invocation.getArgument(0));
            return "<html>Admin Dashboard OK</html>";
        }).when(mockPluginManager).getPluginFreeMarkerTemplate(
                anyMap(), anyString(), eq("/templates/dashboard.ftl"), isNull());

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            menu.setProperties(createBaseProperties("ADMIN"));
            String html = menu.getRenderPage();

            assertEquals("<html>Admin Dashboard OK</html>", html);
            assertEquals("ADMIN", capturedModel.get("mode"));
            assertEquals(800000000.0, (Double) capturedModel.get("kpiTotalPinjaman"), 0.01);
            assertEquals(16, capturedModel.get("kpiJumlahAplikasi"));

            JSONArray tableJson = new JSONArray(capturedModel.get("tableJson").toString());
            assertEquals(2, tableJson.length());
            assertEquals("Cabang Bandung", tableJson.getJSONObject(1).getString("cabang"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testGetRenderPage_ModeKosong_FallbackKeModeUser() throws Exception {
        when(mockWorkflowUserManager.getCurrentUsername()).thenReturn("user_default");

        PreparedStatement psDefault = mock(PreparedStatement.class);
        ResultSet rsEmpty = mock(ResultSet.class);

        when(mockConnection.prepareStatement(anyString())).thenReturn(psDefault);
        when(psDefault.executeQuery()).thenReturn(rsEmpty);
        when(rsEmpty.next()).thenReturn(false);

        final Map<String, Object> capturedModel = new HashMap<>();
        doAnswer(invocation -> {
            capturedModel.putAll((Map<String, Object>) invocation.getArgument(0));
            return "<html>Default Mode OK</html>";
        }).when(mockPluginManager).getPluginFreeMarkerTemplate(anyMap(), anyString(), anyString(), isNull());

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class)) {
            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            Map<String, Object> props = createBaseProperties("");
            menu.setProperties(props);

            menu.getRenderPage();
            assertEquals("USER", capturedModel.get("mode"));
            verify(psDefault).setString(1, "user_default");
        }
    }

    @Test
    public void testGetRenderPage_SaatDatabaseError_TidakCrashDanLogError() throws Exception {
        when(mockWorkflowUserManager.getCurrentUsername()).thenReturn("admin");
        when(mockDataSource.getConnection()).thenThrow(new SQLException("Koneksi DB terputus"));
        when(mockPluginManager.getPluginFreeMarkerTemplate(anyMap(), anyString(), anyString(), isNull()))
                .thenReturn("<html>Empty Safe Render</html>");

        try (MockedStatic<AppUtil> mockedAppUtil = mockStatic(AppUtil.class);
             MockedStatic<LogUtil> mockedLogUtil = mockStatic(LogUtil.class)) {

            mockedAppUtil.when(AppUtil::getApplicationContext).thenReturn(mockAppContext);

            menu.setProperties(createBaseProperties("ADMIN"));
            String result = menu.getRenderPage();

            assertEquals("<html>Empty Safe Render</html>", result);
            mockedLogUtil.verify(() -> LogUtil.error(
                    eq(menu.getClassName()), any(SQLException.class), contains("Error memuat data Kinnara LOS Dashboard")));
        }
    }
}